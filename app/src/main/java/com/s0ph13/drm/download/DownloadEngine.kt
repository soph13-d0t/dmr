package com.s0ph13.drm.download

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.s0ph13.drm.data.AppSettings
import com.s0ph13.drm.data.DownloadDao
import com.s0ph13.drm.data.DownloadItem
import com.s0ph13.drm.data.SEGMENT_CONNECTIONS_RANGE
import com.s0ph13.drm.data.SiteCredentialDao
import com.s0ph13.drm.data.Status
import com.s0ph13.drm.data.encodeHeaders
import com.s0ph13.drm.data.hasWriteAccess
import com.s0ph13.drm.data.headers
import com.s0ph13.drm.download.dash.DashDownloader
import com.s0ph13.drm.download.dash.DashMuxer
import com.s0ph13.drm.download.hls.HlsDownloader
import com.s0ph13.drm.download.hls.HlsMuxer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.ProtocolException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Runs downloads with HTTP Range resume, optional parallel range requests, a parallelism
 * limit, and pause/resume/cancel. State lives in Room; the UI and the foreground service
 * just observe the database.
 */
class DownloadEngine(
    private val context: Context,
    private val dao: DownloadDao,
    private val credentialDao: SiteCredentialDao,
    private val settings: AppSettings
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<Long, Job>()
    private val pending = ConcurrentHashMap.newKeySet<Long>()
    private val deferred = ConcurrentHashMap.newKeySet<Long>()
    private val starting = ConcurrentHashMap.newKeySet<Long>()
    private val cancelled = ConcurrentHashMap.newKeySet<Long>()
    private val pumpMutex = Mutex()
    private val nameLock = Any()
    private val rateLimiter = RateLimiter()
    private val itemRateLimiters = ConcurrentHashMap<Long, RateLimiter>()
    private val downloadAuth = ConcurrentHashMap<Long, Map<String, String>>()
    private val scheduler = DownloadScheduler(context)
    private var monitoring = false

    private val _speeds = MutableStateFlow<Map<Long, Long>>(emptyMap())

    /** Live smoothed speed in bytes/second per running download id. Not persisted. */
    val speeds: StateFlow<Map<Long, Long>> = _speeds.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .cookieJar(WebViewCookieJar())
        .addNetworkInterceptor(CleartextRedirectInterceptor())
        .build()

    internal val httpClient: OkHttpClient get() = client

    private val gateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            flushDeferred()
            scope.launch { pump() }
        }
    }

    init {
        scope.launch {
            settings.maxParallelDownloads.collect { pump() }
        }
        scope.launch {
            settings.wifiOnly.collect { enabled ->
                if (!enabled) {
                    flushDeferred()
                    pump()
                }
            }
        }
        scope.launch {
            settings.pauseOnLowBattery.collect {
                flushDeferred()
                pump()
            }
        }
        scope.launch {
            settings.lowBatteryPercent.collect {
                flushDeferred()
                pump()
            }
        }
        scope.launch {
            settings.pauseOnLowStorage.collect {
                flushDeferred()
                pump()
            }
        }
        scope.launch {
            settings.minFreeStorageMb.collect {
                flushDeferred()
                pump()
            }
        }
        scope.launch {
            settings.speedLimitBps.collect { rateLimiter.setRate(it) }
        }
    }

    fun recoverInterrupted() {
        scope.launch {
            normalizeQueuePositions()
            val interrupted = dao.interruptedIds()
            dao.pauseInterrupted()
            if (settings.autoResume.value) interrupted.forEach { start(it) }
            val now = System.currentTimeMillis()
            dao.scheduled().forEach { item ->
                val at = item.scheduledAt
                if (at == null || at <= now) startScheduled(item.id) else scheduler.schedule(item.id, at)
            }
            startNetworkMonitoring()
        }
    }

    /** Retries downloads whose last failure was a network error. */
    fun retryPending() {
        scope.launch { dao.retryable().forEach { start(it.id) } }
    }

    private fun startNetworkMonitoring() {
        if (monitoring) return
        monitoring = true
        val gateFilter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_OKAY)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_DEVICE_STORAGE_OK)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                gateReceiver,
                gateFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                retryPending()
                flushDeferred()
                scope.launch { pump() }
            }

            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities
            ) {
                if (isWifiLike(capabilities)) {
                    retryPending()
                    flushDeferred()
                    scope.launch { pump() }
                }
            }
        })
    }

    private fun isWifiAvailable(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return isWifiLike(capabilities)
    }

    private fun isWifiLike(capabilities: NetworkCapabilities): Boolean =
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)

    private fun canStartNow(file: File? = null): Boolean = gate(file) == Gate.READY

    private enum class Gate(val message: String?) {
        READY(null),
        WIFI("Waiting for Wi-Fi"),
        BATTERY("Waiting for battery"),
        STORAGE("Waiting for storage")
    }

    private fun gate(file: File? = null): Gate = when {
        settings.wifiOnly.value && !isWifiAvailable() -> Gate.WIFI
        settings.pauseOnLowBattery.value && !batteryOk() -> Gate.BATTERY
        settings.pauseOnLowStorage.value && !storageOk(file) -> Gate.STORAGE
        else -> Gate.READY
    }

    private fun batteryOk(): Boolean {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return true
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        if (status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        ) {
            return true
        }
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return true
        return level * 100 / scale >= settings.lowBatteryPercent.value
    }

    private fun storageOk(file: File? = null): Boolean {
        val threshold = settings.minFreeStorageMb.value * 1024L * 1024L
        if (threshold <= 0L) return true
        val directory = file?.parentFile
            ?: context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir
        return runCatching { StatFs(directory.absolutePath).availableBytes >= threshold }
            .getOrDefault(true)
    }

    private fun flushDeferred() {
        if (deferred.isEmpty() || !canStartNow()) return
        val ids = deferred.toList()
        ids.forEach {
            deferred.remove(it)
            start(it)
        }
    }

    suspend fun enqueue(
        url: String,
        requestedName: String?,
        headers: Map<String, String> = emptyMap(),
        scheduledAt: Long? = null,
        contentType: String? = null,
        speedLimitBps: Long? = null,
        segmentConnections: Int? = null
    ): Long {
        val explicitName = requestedName?.takeIf { it.isNotBlank() }
        val name = FileNameSanitizer.sanitize(explicitName ?: guessFileName(url))
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        dir.mkdirs()
        val file = synchronized(nameLock) {
            uniqueFile(dir, name).apply { createNewFile() } // reserve the name
        }
        val scheduled = scheduledAt?.takeIf { it > System.currentTimeMillis() }
        val id = dao.insert(
            DownloadItem(
                url = url,
                fileName = file.name,
                filePath = file.absolutePath,
                nameLocked = explicitName != null,
                headersJson = encodeHeaders(headers),
                contentType = contentType,
                scheduledAt = scheduled,
                status = if (scheduled != null) Status.SCHEDULED else Status.QUEUED,
                queuePosition = dao.nextQueuePosition(),
                speedLimitBps = speedLimitBps?.coerceAtLeast(0L),
                segmentConnections = segmentConnections?.coerceIn(SEGMENT_CONNECTIONS_RANGE)
            )
        )
        if (scheduled != null) scheduler.schedule(id, scheduled) else start(id)
        return id
    }

    suspend fun enqueueBatch(urls: List<String>, headers: Map<String, String> = emptyMap()): Int {
        var added = 0
        urls.mapNotNull { it.trim().toHttpUrlOrNull()?.toString() }
            .distinct()
            .forEach {
                enqueue(it, null, headers)
                added++
            }
        return added
    }

    /** Starts a new download or resumes a paused/failed one. */
    @Synchronized
    fun start(id: Long) {
        val previous = jobs[id]
        val wasCancelled = cancelled.contains(id)
        if ((previous?.isActive == true && !wasCancelled) || pending.contains(id) || starting.contains(id)) {
            return
        }
        cancelled.remove(id)
        val currentGate = gate()
        if (currentGate != Gate.READY) {
            deferred.add(id)
            scope.launch { dao.updateStatus(id, Status.QUEUED, currentGate.message) }
            return
        }
        deferred.remove(id)
        pending.add(id)
        starting.add(id)
        scope.launch {
            try {
                previous?.join()
                dao.clearRetryOnReconnect(id)
                if (cancelled.contains(id)) {
                    pending.remove(id)
                    return@launch
                }
                dao.updateStatus(id, Status.QUEUED, null)
                if (cancelled.contains(id)) {
                    pending.remove(id)
                    dao.updateStatus(id, Status.PAUSED, null)
                    return@launch
                }
            } finally {
                starting.remove(id)
            }
            pump()
        }
    }

    /** Called by [ScheduledDownloadWorker] when a scheduled download is due. */
    fun startScheduled(id: Long) {
        scope.launch {
            val item = dao.get(id) ?: return@launch
            if (item.status != Status.SCHEDULED) return@launch
            dao.clearSchedule(id)
            start(id)
        }
    }

    /** Starts a scheduled download immediately instead of waiting for its alarm. */
    fun startNow(id: Long) {
        scope.launch {
            scheduler.cancel(id)
            dao.clearSchedule(id)
            start(id)
        }
    }

    @Synchronized
    fun pause(id: Long) {
        cancelled.add(id)
        pending.remove(id)
        deferred.remove(id)
        scope.launch {
            val item = dao.get(id)
            if (item?.status == Status.SCHEDULED) scheduler.cancel(id)
            val job = jobs[id]
            if (job != null) {
                dao.pause(id)
                job.cancelAndJoin()
            } else {
                dao.updateStatus(id, Status.PAUSED, null)
            }
            pump()
        }
    }

    /** Cancels if running, deletes the partial/complete file and the record. */
    @Synchronized
    fun remove(id: Long) {
        cancelled.add(id)
        pending.remove(id)
        deferred.remove(id)
        scope.launch {
            val item = dao.get(id)
            scheduler.cancel(id)
            jobs.remove(id)?.cancelAndJoin()
            item?.let {
                File(it.filePath).delete()
                File(it.filePath + ".hls").deleteRecursively()
                File(it.filePath + ".dash").deleteRecursively()
                it.publicUri?.let { uri -> deletePublished(Uri.parse(uri)) }
            }
            dao.delete(id)
            pump()
        }
    }

    suspend fun moveQueue(id: Long, direction: Int): Boolean {
        val queued = dao.queued()
        val index = queued.indexOfFirst { it.id == id }
        val target = index + direction
        if (index < 0 || target !in queued.indices) return false
        val first = queued[index]
        val second = queued[target]
        if (first.queuePosition == second.queuePosition) {
            queued.forEachIndexed { position, item ->
                dao.updateQueuePosition(item.id, position + 1)
            }
            return moveQueue(id, direction)
        }
        dao.updateQueuePosition(first.id, second.queuePosition)
        dao.updateQueuePosition(second.id, first.queuePosition)
        return true
    }

    private suspend fun normalizeQueuePositions() {
        val items = dao.all()
        val positions = items.map { it.queuePosition }
        if (positions.all { it > 0 } && positions.toSet().size == positions.size) return
        items.sortedWith(
            compareBy({ if (it.queuePosition <= 0) 1 else 0 }, { it.queuePosition }, { it.createdAt })
        ).forEachIndexed { index, item ->
            val position = index + 1
            if (item.queuePosition != position) dao.updateQueuePosition(item.id, position)
        }
    }

    private suspend fun pump() {
        pumpMutex.withLock {
            while (jobs.size < settings.maxParallelDownloads.value) {
                val next = dao.queued().firstOrNull {
                    pending.contains(it.id) && !starting.contains(it.id)
                } ?: break
                if (!canStartNow(File(next.filePath))) break
                pending.remove(next.id)
                if (cancelled.contains(next.id) || jobs.containsKey(next.id)) continue
                lateinit var job: Job
                job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
                    try {
                        runCatching { DownloadService.start(context) }
                        download(next.id)
                    } finally {
                        jobs.remove(next.id, job)
                        pump()
                    }
                }
                jobs[next.id] = job
                if (cancelled.contains(next.id)) {
                    job.cancel()
                    jobs.remove(next.id, job)
                    continue
                }
                if (!job.start()) jobs.remove(next.id, job)
            }
        }
    }

    private fun authHeaders(
        id: Long,
        item: DownloadItem,
        url: okhttp3.HttpUrl
    ): Map<String, String> {
        val headers = item.headers()
        if (headers.keys.any { it.equals("Authorization", ignoreCase = true) }) return headers
        val auth = downloadAuth[id]?.get(url.host.lowercase()) ?: return headers
        return headers + ("Authorization" to auth)
    }

    private suspend fun acquire(id: Long, bytes: Int) {
        rateLimiter.acquire(bytes)
        itemRateLimiters[id]?.acquire(bytes)
    }

    private suspend fun download(id: Long) {
        currentCoroutineContext().ensureActive()
        val item = dao.get(id) ?: return
        val file = File(item.filePath)
        downloadAuth[id] = runCatching { credentialDao.findAll() }
            .getOrDefault(emptyList())
            .associate { it.host.lowercase() to it.basicAuthHeader() }
        val itemLimiter = item.speedLimitBps?.let { limit ->
            RateLimiter().apply { setRate(limit) }
        }
        if (itemLimiter != null) itemRateLimiters[id] = itemLimiter
        dao.updateStatus(id, Status.DOWNLOADING, null)
        try {
            if (maybeHlsDownload(id, item, file)) return
            if (maybeDashDownload(id, item, file)) return
            when (val segmented = maybeSegmentedDownload(id, item, file)) {
                SegmentResult.Completed -> return
                is SegmentResult.Fallback -> {
                    if (!transfer(id, item, segmented.file, resume = true)) {
                        segmented.file.delete()
                        segmented.file.createNewFile()
                        transfer(
                            id,
                            item.copy(etag = null, lastModified = null),
                            segmented.file,
                            resume = false
                        )
                    }
                    return
                }
                SegmentResult.NotAttempted -> Unit
            }
            if (!transfer(id, item, file, resume = true)) {
                // Server's copy changed since the partial was written: start over from byte 0.
                file.delete()
                file.createNewFile()
                transfer(id, item.copy(etag = null, lastModified = null), file, resume = false)
            }
        } catch (e: CancellationException) {
            runCatching {
                if (dao.get(id) != null) dao.updateStatus(id, Status.PAUSED, null)
            }
            throw e
        } catch (e: PermanentDownloadException) {
            dao.fail(id, e.message ?: e.javaClass.simpleName, retryOnReconnect = false)
        } catch (e: ProtocolException) {
            dao.fail(id, e.message ?: e.javaClass.simpleName, retryOnReconnect = false)
        } catch (e: IOException) {
            // Network problems are worth retrying once connectivity returns.
            dao.fail(id, e.message ?: e.javaClass.simpleName, retryOnReconnect = true)
        } catch (e: Exception) {
            dao.fail(id, e.message ?: e.javaClass.simpleName, retryOnReconnect = false)
        } finally {
            itemRateLimiters.remove(id)
            downloadAuth.remove(id)
            _speeds.update { it - id }
        }
    }

    /**
     * Downloads an HLS playlist into a local file, then remuxes it to MP4 when the device
     * supports it. Returns false when [item] is not an HLS URL.
     */
    private suspend fun maybeHlsDownload(id: Long, item: DownloadItem, file: File): Boolean {
        val url = item.url.toHttpUrlOrNull() ?: return false
        if (!url.encodedPath.endsWith(".m3u8", ignoreCase = true)) return false
        val parent = file.parentFile ?: return false
        val partDir = File(file.absolutePath + ".hls")
        partDir.mkdirs()

        val done = AtomicLong(0)
        val tracker = SpeedTracker(SystemClock.elapsedRealtime(), 0)
        val progressJob = scope.launch {
            while (isActive) {
                delay(PROGRESS_INTERVAL_MS)
                val bytes = done.get()
                val bps = tracker.sample(SystemClock.elapsedRealtime(), bytes)
                _speeds.update { it + (id to bps) }
                dao.updateProgress(id, bytes, -1)
            }
        }
        try {
            val result = HlsDownloader(
                client,
                rateLimiter,
                item.headers(),
                itemRateLimiters[id],
                downloadAuth[id].orEmpty()
            )
                .download(url, partDir) { delta -> done.addAndGet(delta) }

            val base = item.fileName.substringBeforeLast('.', item.fileName).ifBlank { "video" }
            val tsFile = synchronized(nameLock) {
                uniqueFile(parent, "$base.ts", except = file).apply { createNewFile() }
            }
            FileOutputStream(tsFile, false).use { output ->
                result.parts.forEach { part ->
                    part.inputStream().use { input -> input.copyTo(output, BUFFER_SIZE) }
                }
            }
            if (tsFile.length() == 0L) {
                tsFile.delete()
                throw IOException("HLS output is empty")
            }

            val mp4File = synchronized(nameLock) {
                uniqueFile(parent, "$base.mp4", except = file).apply { createNewFile() }
            }
            val finalFile = if (HlsMuxer.remux(tsFile, mp4File) && mp4File.length() > 0L) {
                tsFile.delete()
                mp4File
            } else {
                mp4File.delete()
                tsFile
            }
            if (finalFile != file) file.delete()
            dao.updateFileName(id, finalFile.name, finalFile.absolutePath)
            val bytes = finalFile.length()
            withContext(NonCancellable) { progressJob.cancelAndJoin() }
            dao.updateProgress(id, bytes, bytes)
            finish(id, finalFile, bytes, finalFile.name)
            partDir.deleteRecursively()
            return true
        } finally {
            progressJob.cancelAndJoin()
        }
    }

    /**
     * Downloads a DASH manifest into fMP4 video/audio parts, muxes them, and keeps the
     * concatenated video as a fallback when the device cannot mux. Returns false when
     * [item] is not a DASH URL.
     */
    private suspend fun maybeDashDownload(id: Long, item: DownloadItem, file: File): Boolean {
        val url = item.url.toHttpUrlOrNull() ?: return false
        if (!isDash(item, url)) return false
        val parent = file.parentFile ?: return false
        val partDir = File(file.absolutePath + ".dash")
        partDir.mkdirs()

        val done = AtomicLong(0)
        val tracker = SpeedTracker(SystemClock.elapsedRealtime(), 0)
        val progressJob = scope.launch {
            while (isActive) {
                delay(PROGRESS_INTERVAL_MS)
                val bytes = done.get()
                val bps = tracker.sample(SystemClock.elapsedRealtime(), bytes)
                _speeds.update { it + (id to bps) }
                dao.updateProgress(id, bytes, -1)
            }
        }
        try {
            val result = DashDownloader(
                client,
                rateLimiter,
                item.headers(),
                (item.segmentConnections ?: settings.segmentConnections.value)
                    .coerceIn(SEGMENT_CONNECTIONS_RANGE),
                itemRateLimiters[id],
                downloadAuth[id].orEmpty()
            ).download(url, partDir) { delta -> done.addAndGet(delta) }
            if (result.videoParts.isEmpty()) throw IOException("DASH output is empty")

            val base = item.fileName.substringBeforeLast('.', item.fileName).ifBlank { "video" }
            val videoFile = synchronized(nameLock) {
                uniqueFile(parent, "$base.mp4", except = file).apply { createNewFile() }
            }
            concatParts(result.videoParts, videoFile)
            if (videoFile.length() == 0L) {
                videoFile.delete()
                throw IOException("DASH video output is empty")
            }

            val audioFile = if (result.audioParts.isNotEmpty()) {
                synchronized(nameLock) {
                    uniqueFile(parent, "$base.m4a", except = file).apply { createNewFile() }
                }.also { concatParts(result.audioParts, it) }
            } else {
                null
            }

            val finalFile = if (audioFile != null && audioFile.length() > 0L) {
                val muxed = synchronized(nameLock) {
                    uniqueFile(parent, "$base-muxed.mp4", except = file).apply { createNewFile() }
                }
                if (DashMuxer.mux(videoFile, audioFile, muxed) && muxed.length() > 0L) {
                    videoFile.delete()
                    audioFile.delete()
                    muxed
                } else {
                    muxed.delete()
                    audioFile.delete()
                    videoFile
                }
            } else {
                audioFile?.delete()
                videoFile
            }

            if (finalFile != file) file.delete()
            dao.updateFileName(id, finalFile.name, finalFile.absolutePath)
            val bytes = finalFile.length()
            withContext(NonCancellable) { progressJob.cancelAndJoin() }
            dao.updateProgress(id, bytes, bytes)
            finish(id, finalFile, bytes, finalFile.name)
            partDir.deleteRecursively()
            return true
        } finally {
            progressJob.cancelAndJoin()
        }
    }

    private fun isDash(item: DownloadItem, url: okhttp3.HttpUrl): Boolean =
        url.encodedPath.endsWith(".mpd", ignoreCase = true) ||
            item.fileName.endsWith(".mpd", ignoreCase = true) ||
            item.contentType?.contains("application/dash+xml", ignoreCase = true) == true

    private fun concatParts(parts: List<File>, output: File) {
        FileOutputStream(output, false).use { out ->
            parts.forEach { part ->
                part.inputStream().use { input -> input.copyTo(out, BUFFER_SIZE) }
            }
        }
    }

    /**
     * Downloads a fresh file through several HTTP range requests. Returns [SegmentResult.NotAttempted]
     * when the server does not support ranges, so the caller can use the normal single-stream path.
     */
    private suspend fun maybeSegmentedDownload(
        id: Long,
        item: DownloadItem,
        file: File
    ): SegmentResult {
        if (!settings.segmentedDownloads.value || !file.exists() || file.length() != 0L) {
            return SegmentResult.NotAttempted
        }
        val url = item.url.toHttpUrlOrNull() ?: return SegmentResult.NotAttempted
        val headers = authHeaders(id, item, url)
        val probe = Request.Builder()
            .url(url)
            .apply { headers.forEach { (name, value) -> header(name, value) } }
            .header("Range", "bytes=0-0")
            .header("Accept-Encoding", "identity")
            .tag(
                CleartextRedirectInterceptor.Origin::class.java,
                CleartextRedirectInterceptor.Origin(url.scheme)
            )
            .build()
        val response = try {
            client.newCall(probe).execute()
        } catch (e: IOException) {
            return SegmentResult.NotAttempted
        }
        response.use {
            if (it.code != 206) return SegmentResult.NotAttempted
            val total = it.header("Content-Range")
                ?.substringAfter('/', "-1")
                ?.toLongOrNull()
                ?: return SegmentResult.NotAttempted
            if (total < MIN_SEGMENT_SIZE) return SegmentResult.NotAttempted

            val (target, displayName) = applyFileName(id, item, file, it)
            if (target.exists() && target.length() > 0) return SegmentResult.Fallback(target)
            val etag = it.header("ETag")
            val lastModified = it.header("Last-Modified")
            dao.updateValidators(id, etag, lastModified)
            val validator = item.copy(etag = etag, lastModified = lastModified)
            it.body?.close()

            val parent = target.parentFile ?: return SegmentResult.NotAttempted
            val connections = (item.segmentConnections ?: settings.segmentConnections.value)
                .coerceIn(SEGMENT_CONNECTIONS_RANGE)
            val ranges = segmentRanges(total, connections)
            val parts = ranges.mapIndexed { index, _ ->
                File(parent, "${target.name}.part$index")
            }
            parts.forEach { it.delete() }

            val done = AtomicLong(0)
            dao.updateProgress(id, 0, total)
            val tracker = SpeedTracker(SystemClock.elapsedRealtime(), 0)
            val progressJob = scope.launch {
                while (isActive) {
                    delay(PROGRESS_INTERVAL_MS)
                    val bytes = done.get()
                    val bps = tracker.sample(SystemClock.elapsedRealtime(), bytes)
                    _speeds.update { it + (id to bps) }
                    dao.updateProgress(id, bytes, total)
                }
            }
            try {
                try {
                    coroutineScope {
                        ranges.mapIndexed { index, range ->
                            async {
                                downloadRange(
                                    id = id,
                                    url = url,
                                    start = range.first,
                                    end = range.last,
                                    total = total,
                                    part = parts[index],
                                    validator = validator,
                                    headers = headers,
                                    done = done
                                )
                            }
                        }.awaitAll()
                    }
                } catch (e: SegmentUnsupportedException) {
                    return SegmentResult.Fallback(target)
                }

                FileOutputStream(target, false).use { out ->
                    parts.forEach { part ->
                        part.inputStream().use { input ->
                            input.copyTo(out, BUFFER_SIZE)
                        }
                    }
                }
                if (target.length() != total) throw IOException("Incomplete download")
                withContext(NonCancellable) { progressJob.cancelAndJoin() }
                dao.updateProgress(id, total, total)
                finish(id, target, total, displayName)
                return SegmentResult.Completed
            } finally {
                progressJob.cancel()
                parts.forEach { it.delete() }
            }
        }
    }

    private suspend fun downloadRange(
        id: Long,
        url: okhttp3.HttpUrl,
        start: Long,
        end: Long,
        total: Long,
        part: File,
        validator: DownloadItem,
        headers: Map<String, String>,
        done: AtomicLong
    ) {
        val request = Request.Builder()
            .url(url)
            .apply { headers.forEach { (name, value) -> header(name, value) } }
            .header("Range", "bytes=$start-$end")
            .header("Accept-Encoding", "identity")
            .apply {
                ifRangeValidator(validator)?.let { header("If-Range", it) }
            }
            .tag(
                CleartextRedirectInterceptor.Origin::class.java,
                CleartextRedirectInterceptor.Origin(url.scheme)
            )
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code != 206) throw SegmentUnsupportedException()
            val contentRange = response.header("Content-Range")
                ?: throw SegmentUnsupportedException()
            if (!contentRange.startsWith("bytes $start-$end/")) {
                throw SegmentUnsupportedException()
            }
            val rangeTotal = contentRange.substringAfter('/', "").toLongOrNull()
            if (rangeTotal != null && rangeTotal != total) {
                throw SegmentUnsupportedException()
            }
            val body = response.body ?: throw IOException("Empty response")
            val expected = end - start + 1
            var written = 0L
            FileOutputStream(part, false).use { out ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        acquire(id, read)
                        out.write(buffer, 0, read)
                        written += read
                        done.addAndGet(read.toLong())
                    }
                }
            }
            if (written != expected) throw IOException("Incomplete segment")
        }
    }

    /** Returns false if the partial file no longer matches the server's copy and must be restarted. */
    private suspend fun transfer(id: Long, item: DownloadItem, file: File, resume: Boolean): Boolean {
        var offset = if (resume && file.exists()) file.length() else 0L
        val initialUrl = item.url.toHttpUrlOrNull()
            ?: throw PermanentDownloadException("Invalid URL")
        val request = Request.Builder()
            .url(initialUrl)
            .apply { authHeaders(id, item, initialUrl).forEach { (name, value) -> header(name, value) } }
            .header("Accept-Encoding", "identity")
            .tag(
                CleartextRedirectInterceptor.Origin::class.java,
                CleartextRedirectInterceptor.Origin(initialUrl.scheme)
            )
            .apply {
                if (offset > 0) {
                    header("Range", "bytes=$offset-")
                    ifRangeValidator(item)?.let { header("If-Range", it) }
                }
            }
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 416) {
                val total = response.header("Content-Range")
                    ?.substringAfter('/')?.toLongOrNull()
                if (total != null && total == offset) {
                    finish(id, file, offset, item.fileName)
                    return true
                }
                file.delete()
                file.createNewFile()
                throw PermanentDownloadException("Partial file no longer matches the server; restarting. Tap Retry.")
            }
            if (!response.isSuccessful) throw PermanentDownloadException("HTTP ${response.code}")

            val append = response.code == 206
            if (append && !validatorsMatch(item, response)) return false
            if (!append) {
                offset = 0 // fresh body (new download, Range ignored, or If-Range failed)
                dao.updateValidators(id, response.header("ETag"), response.header("Last-Modified"))
            }

            val (target, displayName) = applyFileName(id, item, file, response)

            val body = response.body ?: throw PermanentDownloadException("Empty response")
            val length = body.contentLength()
            val total = if (length >= 0) length + offset else -1L
            var done = offset
            dao.updateProgress(id, done, total)

            val startedAt = SystemClock.elapsedRealtime()
            val tracker = SpeedTracker(startedAt, done)
            FileOutputStream(target, append).use { out ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var lastReport = startedAt
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        acquire(id, read)
                        out.write(buffer, 0, read)
                        done += read
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastReport >= PROGRESS_INTERVAL_MS) {
                            val bps = tracker.sample(now, done)
                            _speeds.update { it + (id to bps) }
                            dao.updateProgress(id, done, total)
                            lastReport = now
                        }
                    }
                }
            }
            if (total > 0 && done != total) throw IOException("Incomplete download")
            finish(id, target, done, displayName)
        }
        return true
    }

    /**
     * Picks the final file name unless the user supplied one: the `Content-Disposition`
     * name when present, otherwise the current name with an extension inferred from
     * `Content-Type` if it has none. Returns the file to write to and the name to show/publish.
     */
    private suspend fun applyFileName(
        id: Long,
        item: DownloadItem,
        file: File,
        response: Response
    ): Pair<File, String> {
        if (item.nameLocked) return file to item.fileName
        val serverName = ContentDisposition.fileName(response.header("Content-Disposition"))
        if (serverName != null) return rename(id, item, file, FileNameSanitizer.sanitize(serverName))
        if (file.extension.isNotEmpty()) return file to item.fileName
        val extension = ContentType.extension(response.header("Content-Type")) {
            MimeTypeMap.getSingleton().getExtensionFromMimeType(it)
        } ?: return file to item.fileName
        return rename(id, item, file, FileNameSanitizer.sanitize("${item.fileName}.$extension"))
    }

    private suspend fun rename(
        id: Long,
        item: DownloadItem,
        file: File,
        name: String
    ): Pair<File, String> {
        if (name == item.fileName) return file to item.fileName
        val dir = file.parentFile ?: return file to item.fileName
        val target = synchronized(nameLock) {
            val candidate = uniqueFile(dir, name, except = file)
            candidate.takeIf { file.renameTo(it) }
        } ?: return file to item.fileName
        dao.updateFileName(id, target.name, target.absolutePath)
        return target to target.name
    }

    /** If-Range only accepts a strong ETag or a Last-Modified date, never a weak (W/) ETag. */
    private fun ifRangeValidator(item: DownloadItem): String? =
        item.etag?.takeUnless { it.startsWith("W/") } ?: item.lastModified

    private fun validatorsMatch(item: DownloadItem, response: Response): Boolean {
        val etag = response.header("ETag")
        if (item.etag != null && etag != null) return item.etag == etag
        val lastModified = response.header("Last-Modified")
        if (item.lastModified != null && lastModified != null) return item.lastModified == lastModified
        return true // nothing to compare, e.g. rows created before this change
    }

    /**
     * Marks the download complete and moves the finished file to its final location:
     * the folder the user picked, else (Android 10+) the public Downloads collection.
     * If neither works the file stays in the app-specific folder.
     *
     * The location is read when the download finishes, so changing it affects downloads
     * that are still in progress.
     */
    private suspend fun finish(id: Long, file: File, bytes: Long, displayName: String) {
        val published = publishToSelectedFolder(file, displayName)
            ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) publishToDownloads(file, displayName) else null
        if (published != null) {
            dao.completePublished(id, bytes, published.first, published.second)
            file.delete()
            return
        }
        dao.complete(id, bytes)
    }

    /**
     * Copies [file] into the folder chosen in settings (Storage Access Framework).
     * Returns (uri, final display name), or null if no folder is set, the grant was revoked,
     * or the copy failed.
     */
    private suspend fun publishToSelectedFolder(file: File, displayName: String): Pair<String, String>? {
        val tree = settings.downloadTreeUri.value?.let(Uri::parse) ?: return null
        if (!hasWriteAccess(context, tree)) return null
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(
            tree, DocumentsContract.getTreeDocumentId(tree)
        )
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        var created: Uri? = null
        try {
            val uri = DocumentsContract.createDocument(resolver, parent, mime, displayName)
                ?: return null
            created = uri
            val out = resolver.openOutputStream(uri, "w") ?: throw IOException("Cannot open output stream")
            out.use { copyFile(file, it) }
            // The provider renames on collision ("name (1).ext"), so read back the real name.
            val finalName = resolver.query(
                uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null
            )?.use { if (it.moveToFirst()) it.getString(0) else null } ?: displayName
            return uri.toString() to finalName
        } catch (e: Exception) {
            created?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
            if (e is CancellationException) throw e
            return null
        }
    }

    /** Copies [file] into MediaStore.Downloads. Returns (uri, final display name) or null on failure. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun publishToDownloads(file: File, displayName: String): Pair<String, String>? {
        val resolver = context.contentResolver
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("Cannot open output stream")
            out.use { copyFile(file, it) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
            // MediaStore renames on collision ("name (1).ext"), so read back the real name.
            val finalName = resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: displayName
            return uri.toString() to finalName
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) } // don't leave a pending/partial entry
            if (e is CancellationException) throw e
            return null
        }
    }

    private suspend fun copyFile(file: File, output: OutputStream) {
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read == -1) break
                output.write(buffer, 0, read)
            }
        }
    }

    /** Deletes a published file, whether it lives in MediaStore or in a user-picked SAF folder. */
    private fun deletePublished(uri: Uri) {
        runCatching {
            if (DocumentsContract.isDocumentUri(context, uri)) {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            } else {
                context.contentResolver.delete(uri, null, null)
            }
        }
    }

    private fun guessFileName(url: String): String {
        val last = url.toHttpUrlOrNull()?.pathSegments?.lastOrNull { it.isNotBlank() }
        return last ?: "download_${System.currentTimeMillis()}"
    }

    private fun uniqueFile(dir: File, name: String, except: File? = null): File {
        fun free(file: File) = !file.exists() || file.absolutePath == except?.absolutePath
        var candidate = File(dir, name)
        if (free(candidate)) return candidate
        val base = candidate.nameWithoutExtension
        val ext = candidate.extension.let { if (it.isEmpty()) "" else ".$it" }
        var i = 1
        while (!free(candidate)) {
            candidate = File(dir, "$base ($i)$ext")
            i++
        }
        return candidate
    }

    /** A failure that retrying won't fix, e.g. an HTTP error or a stale partial file. */
    private class PermanentDownloadException(message: String) : IOException(message)

    private class SegmentUnsupportedException : IOException("Server does not support ranges")

    private sealed class SegmentResult {
        object NotAttempted : SegmentResult()
        object Completed : SegmentResult()
        data class Fallback(val file: File) : SegmentResult()
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
        const val PROGRESS_INTERVAL_MS = 500L
        const val MIN_SEGMENT_SIZE = 1_048_576L
    }
}

/** Splits [total] bytes into contiguous, non-overlapping ranges that cover the whole file. */
internal fun segmentRanges(total: Long, connections: Int): List<LongRange> {
    require(total > 0) { "total must be positive" }
    require(connections > 0) { "connections must be positive" }
    return (0 until connections).map { index ->
        val start = total * index / connections
        val end = total * (index + 1) / connections - 1
        start..end
    }
}
