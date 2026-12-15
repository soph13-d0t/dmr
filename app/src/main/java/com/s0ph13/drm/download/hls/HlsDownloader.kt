package com.s0ph13.drm.download.hls

import com.s0ph13.drm.download.CleartextRedirectInterceptor
import com.s0ph13.drm.download.RateLimiter
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.ProtocolException
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class HlsDownloadResult(val parts: List<File>)

class HlsDownloader(
    private val client: OkHttpClient,
    private val rateLimiter: RateLimiter,
    private val headers: Map<String, String>,
    private val itemRateLimiter: RateLimiter? = null,
    private val authByHost: Map<String, String> = emptyMap()
) {
    suspend fun download(
        playlistUrl: HttpUrl,
        partDir: File,
        onBytes: (Long) -> Unit
    ): HlsDownloadResult {
        var playlist = fetchPlaylist(playlistUrl)
        if (playlist.isMaster) {
            val best = playlist.variants.maxByOrNull { it.bandwidth }
                ?: throw IOException("HLS master playlist has no variants")
            val variantUrl = best.url.toHttpUrlOrNull()
                ?: throw IOException("Invalid HLS variant URL")
            playlist = fetchPlaylist(variantUrl)
        }
        if (playlist.segments.isEmpty()) throw IOException("HLS playlist has no segments")

        partDir.mkdirs()
        val keyCache = mutableMapOf<String, ByteArray>()
        val parts = mutableListOf<File>()

        playlist.segments.firstNotNullOfOrNull { it.initUrl }?.let { initUrl ->
            val initPart = File(partDir, "init.ts")
            if (!initPart.exists() || initPart.length() == 0L) {
                val temp = File(partDir, "init.ts.tmp")
                downloadToFile(
                    initUrl.toHttpUrlOrNull() ?: throw IOException("Invalid init URL"),
                    null,
                    temp,
                    onBytes
                )
                if (!temp.renameTo(initPart)) {
                    temp.copyTo(initPart, overwrite = true)
                    temp.delete()
                }
            } else {
                onBytes(initPart.length())
            }
            parts += initPart
        }

        playlist.segments.forEachIndexed { index, segment ->
            val method = segment.key?.method
            if (method != null && !method.equals("AES-128", ignoreCase = true)) {
                throw ProtocolException("Unsupported HLS encryption: $method")
            }
            val part = File(partDir, "seg_%05d.ts".format(index))
            if (!part.exists() || part.length() == 0L) {
                val temp = File(partDir, part.name + ".tmp")
                val url = segment.url.toHttpUrlOrNull()
                    ?: throw IOException("Invalid HLS segment URL")
                downloadToFile(url, segment.byteRange, temp, onBytes)
                if (segment.key?.method.equals("AES-128", ignoreCase = true)) {
                    temp.writeBytes(decrypt(temp.readBytes(), segment, keyCache))
                }
                if (!temp.renameTo(part)) {
                    temp.copyTo(part, overwrite = true)
                    temp.delete()
                }
            } else {
                onBytes(part.length())
            }
            parts += part
        }

        return HlsDownloadResult(parts)
    }

    private suspend fun fetchPlaylist(url: HttpUrl): HlsPlaylist {
        val request = request(url)
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw ProtocolException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty playlist response")
            M3u8Parser.parse(body.string(), url.toString())
        }
    }

    private suspend fun downloadToFile(
        url: HttpUrl,
        range: LongRange?,
        destination: File,
        onBytes: (Long) -> Unit
    ) {
        val request = request(url, range)
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw ProtocolException("HTTP ${response.code}")
            if (range != null && response.code != 206) {
                throw ProtocolException("Server ignored the HLS byte range")
            }
            val body = response.body ?: throw IOException("Empty segment response")
            FileOutputStream(destination).use { output ->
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
    }

    private suspend fun decrypt(
        data: ByteArray,
        segment: HlsSegment,
        keyCache: MutableMap<String, ByteArray>
    ): ByteArray {
        val key = segment.key ?: return data
        val keyUrl = key.uri ?: throw IOException("HLS AES-128 key has no URI")
        val keyBytes = keyCache[keyUrl] ?: fetchBytes(keyUrl).also { keyCache[keyUrl] = it }
        val iv = key.iv ?: ByteArray(16).also {
            java.nio.ByteBuffer.wrap(it).putLong(8, segment.sequence)
        }
        return Cipher.getInstance("AES/CBC/PKCS5Padding").run {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
            doFinal(data)
        }
    }

    private suspend fun fetchBytes(url: String): ByteArray {
        val request = request(url.toHttpUrlOrNull() ?: throw IOException("Invalid key URL"))
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw ProtocolException("HTTP ${response.code}")
            response.body?.bytes() ?: throw IOException("Empty key response")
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
                if (range != null) {
                    header("Range", "bytes=${range.first}-${range.last}")
                    header("Accept-Encoding", "identity")
                }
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
