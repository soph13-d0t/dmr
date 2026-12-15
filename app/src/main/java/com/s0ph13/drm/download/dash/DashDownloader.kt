package com.s0ph13.drm.download.dash

import com.s0ph13.drm.download.CleartextRedirectInterceptor
import com.s0ph13.drm.download.RateLimiter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.ProtocolException

data class DashDownloadResult(
    val videoParts: List<File>,
    val audioParts: List<File>
)

class DashDownloader(
    private val client: OkHttpClient,
    private val rateLimiter: RateLimiter,
    private val headers: Map<String, String>,
    private val maxConcurrent: Int = 6,
    private val itemRateLimiter: RateLimiter? = null,
    private val authByHost: Map<String, String> = emptyMap()
) {
    suspend fun download(
        manifestUrl: HttpUrl,
        partDir: File,
        onBytes: (Long) -> Unit
    ): DashDownloadResult {
        val manifest = fetchManifest(manifestUrl)
        val video = manifest.bestVideo()
            ?: throw ProtocolException("DASH manifest has no video representation")
        val audio = manifest.bestAudio()
        partDir.mkdirs()

        val videoSegments = segmentsFor(video, onBytes)
        if (videoSegments.isEmpty()) throw IOException("DASH video has no segments")
        val videoParts = downloadParts(videoSegments, "video", partDir, onBytes)

        val audioParts = if (audio != null) {
            try {
                val segments = segmentsFor(audio, onBytes)
                if (segments.isEmpty()) emptyList() else {
                    downloadParts(segments, "audio", partDir, onBytes)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
        return DashDownloadResult(videoParts, audioParts)
    }

    private suspend fun fetchManifest(url: HttpUrl): DashManifest {
        val request = request(url)
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw ProtocolException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty DASH manifest response")
            MpdParser.parse(body.string(), url.toString())
        }
    }

    private suspend fun segmentsFor(
        representation: DashRepresentation,
        onBytes: (Long) -> Unit
    ): List<DashSegment> {
        val base = representation.segmentBase
        if (base == null) {
            return listOfNotNull(representation.initialization) + representation.segments
        }
        val media = if (base.indexRange != null) {
            val index = fetchBytes(base.url, base.indexRange, onBytes)
            SidxParser.parse(index, base.indexRange.first)
                .map { DashSegment(base.url, it) }
                .ifEmpty { listOf(DashSegment(base.url)) }
        } else {
            listOf(DashSegment(base.url))
        }
        return listOfNotNull(base.initialization) + media
    }

    private suspend fun downloadParts(
        segments: List<DashSegment>,
        prefix: String,
        partDir: File,
        onBytes: (Long) -> Unit
    ): List<File> {
        val files = segments.mapIndexed { index, _ ->
            File(partDir, "%s_%05d.m4s".format(prefix, index))
        }
        val semaphore = Semaphore(maxConcurrent.coerceAtLeast(1))
        coroutineScope {
            segments.mapIndexed { index, segment ->
                async {
                    semaphore.withPermit {
                        val part = files[index]
                        if (part.exists() && part.length() > 0L) {
                            onBytes(part.length())
                        } else {
                            downloadToFile(segment, part, onBytes)
                        }
                    }
                }
            }.awaitAll()
        }
        return files
    }

    private suspend fun downloadToFile(
        segment: DashSegment,
        destination: File,
        onBytes: (Long) -> Unit
    ) {
        val request = request(segment.url.toHttpUrl(), segment.range)
        val temp = File(destination.absolutePath + ".tmp")
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw ProtocolException("HTTP ${response.code}")
            if (segment.range != null && response.code != 206) {
                throw ProtocolException("Server ignored the DASH byte range")
            }
            val body = response.body ?: throw IOException("Empty DASH segment response")
            FileOutputStream(temp, false).use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        rateLimiter.acquire(read)
                        itemRateLimiter?.acquire(read)
                        output.write(buffer, 0, read)
                        onBytes(read.toLong())
                    }
                }
            }
        }
        if (!temp.renameTo(destination)) {
            temp.copyTo(destination, overwrite = true)
            temp.delete()
        }
    }

    private suspend fun fetchBytes(
        url: String,
        range: LongRange,
        onBytes: (Long) -> Unit
    ): ByteArray {
        val request = request(url.toHttpUrl(), range)
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw ProtocolException("HTTP ${response.code}")
            if (response.code != 206) throw ProtocolException("Server ignored the DASH index range")
            val body = response.body ?: throw IOException("Empty DASH index response")
            body.bytes().also { onBytes(it.size.toLong()) }
        }
    }

    private fun request(url: HttpUrl, range: LongRange? = null): Request =
        Request.Builder()
            .url(url)
            .apply {
                headers.forEach { (name, value) -> header(name, value) }
                if (headers.keys.none { it.equals("Authorization", ignoreCase = true) }) {
                    authByHost[url.host.lowercase()]?.let { header("Authorization", it) }
                }
                header("Accept-Encoding", "identity")
                if (range != null) header("Range", "bytes=${range.first}-${range.last}")
            }
            .tag(
                CleartextRedirectInterceptor.Origin::class.java,
                CleartextRedirectInterceptor.Origin(url.scheme)
            )
            .build()

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
