package com.s0ph13.drm.download

import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import com.s0ph13.drm.data.AppSettings
import com.s0ph13.drm.data.DownloadDao
import com.s0ph13.drm.data.DownloadItem
import com.s0ph13.drm.data.Status
import com.s0ph13.drm.data.hasWriteAccess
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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
    private val settings: AppSettings
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<Long, Job>()
    private val limiter = Semaphore(MAX_PARALLEL)
    private val nameLock = Any()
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

    fun recoverInterrupted() {
        scope.launch {
            val interrupted = dao.interruptedIds()
            dao.pauseInterrupted()
            if (settings.autoResume.value) interrupted.forEach { start(it) }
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
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = retryPending()
        })
    }

    suspend fun enqueue(url: String, requestedName: String?): Long {
        val explicitName = requestedName?.takeIf { it.isNotBlank() }
        val name = FileNameSanitizer.sanitize(explicitName ?: guessFileName(url))
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        dir.mkdirs()
        val file = synchronized(nameLock) {
            uniqueFile(dir, name).apply { createNewFile() } // reserve the name
        }
        val id = dao.insert(
            DownloadItem(
                url = url,
                fileName = file.name,
                filePath = file.absolutePath,
                nameLocked = explicitName != null
            )
        )
        start(id)
        return id
    }

    /** Starts a new download or resumes a paused/failed one. */
    @Synchronized
    fun start(id: Long) {
        val previous = jobs[id]
        if (previous?.isActive == true) return
        jobs[id] = scope.launch {
            previous?.join() // let a cancelled run finish releasing the file first
            dao.clearRetryOnReconnect(id)
            dao.updateStatus(id, Status.QUEUED, null)
            DownloadService.start(context)
            limiter.withPermit { download(id) }
        }
    }

    fun pause(id: Long) {
        scope.launch {
            val job = jobs[id]
            dao.pause(id)
            job?.cancelAndJoin()
        }
    }

    /** Cancels if running, deletes the partial/complete file and the record. */
    fun remove(id: Long) {
        scope.launch {
            val item = dao.get(id)
            jobs.remove(id)?.cancelAndJoin()
            item?.let {
                File(it.filePath).delete()
                it.publicUri?.let { uri -> deletePublished(Uri.parse(uri)) }
            }
            dao.delete(id)
        }
    }

    private suspend fun download(id: Long) {
        val item = dao.get(id) ?: return
        val file = File(item.filePath)
        dao.updateStatus(id, Status.DOWNLOADING, null)
        try {
            when (val segmented = maybeSegmentedDownload(id, item, file)) {
                SegmentResult.Completed -> return
                is SegmentResult.Fallback -> {
                    if (!transfer(id, item, segmented.file, resume = false)) {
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
            _speeds.update { it - id }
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
        val probe = Request.Builder()
            .url(url)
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
            val ranges = segmentRanges(total, SEGMENT_CONNECTIONS)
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
                                    url = url,
                                    start = range.first,
                                    end = range.last,
                                    total = total,
                                    part = parts[index],
                                    validator = validator,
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
        url: okhttp3.HttpUrl,
        start: Long,
        end: Long,
        total: Long,
        part: File,
        validator: DownloadItem,
        done: AtomicLong
    ) {
        val request = Request.Builder()
            .url(url)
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
        const val MAX_PARALLEL = 3
        const val BUFFER_SIZE = 64 * 1024
        const val PROGRESS_INTERVAL_MS = 500L
        const val SEGMENT_CONNECTIONS = 4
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
