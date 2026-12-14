package com.example.data.local

import android.content.Context
import com.example.data.innertube.InnerTubeClientManager
import com.example.domain.model.MetroTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * Downloads real audio tracks extracted via InnerTubeX to app-private storage so they
 * play offline seamlessly through Media3 without requiring internet access.
 */
class OfflineDownloadManager(
    private val context: Context,
    private val clientManager: InnerTubeClientManager,
    private val dao: MetroplayDao
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _downloadingIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadingIds: StateFlow<Set<String>> = _downloadingIds.asStateFlow()

    private val downloadsDir: File
        get() = File(context.filesDir, "offline_audio").apply { mkdirs() }

    suspend fun downloadTrack(track: MetroTrack): Result<DownloadedTrackEntity> = withContext(Dispatchers.IO) {
        if (track.isLive) {
            return@withContext Result.failure(IllegalArgumentException("Live broadcasts cannot be downloaded offline."))
        }
        val existing = dao.getDownloadedTrack(track.id)
        if (existing != null && File(existing.filePath).exists()) {
            return@withContext Result.success(existing)
        }

        _downloadingIds.update { it + track.id }
        val partFile = File(downloadsDir, "${track.id}.part")
        val targetFile = File(downloadsDir, "${track.id}.m4a")

        return@withContext try {
            clientManager.ensureVisitorData()
            val stream = clientManager.extractStream(videoId = track.id, isLive = false)
                ?: return@withContext Result.failure(IllegalStateException("No downloadable audio stream available."))

            if (stream.audioUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("This track uses a live/SABR-only stream that cannot be saved offline."))
            }

            val headers = stream.headers
            val totalExpected = stream.contentLengthBytes ?: -1L
            val chunkSize = (stream.rangeChunkSizeBytes ?: (512L * 1024L)).coerceIn(256L * 1024L, 1024L * 1024L)
            val useRanges = (stream.useRangeChunks || stream.requireBoundedRange) && !stream.audioUrl.contains(".m3u8", ignoreCase = true)

            if (partFile.exists()) partFile.delete()
            var written = 0L

            FileOutputStream(partFile).use { out ->
                if (!useRanges) {
                    val req = Request.Builder()
                        .url(stream.audioUrl)
                        .apply { headers.forEach { (k, v) -> header(k, v) } }
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("Audio download failed (HTTP ${resp.code})")
                        }
                        resp.body?.byteStream()?.use { input ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                written += read
                            }
                        }
                    }
                } else {
                    var offset = 0L
                    var knownTotal = totalExpected
                    while (true) {
                        val end = if (knownTotal > 0L) minOf(offset + chunkSize - 1, knownTotal - 1) else offset + chunkSize - 1
                        if (end < offset) break
                        val req = Request.Builder()
                            .url(stream.audioUrl)
                            .apply { headers.forEach { (k, v) -> header(k, v) } }
                            .header("Range", "bytes=$offset-$end")
                            .build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.code == 416) return@use
                            if (!resp.isSuccessful) {
                                throw IllegalStateException("Chunk download failed (HTTP ${resp.code})")
                            }
                            if (knownTotal <= 0L) {
                                resp.header("Content-Range")
                                    ?.substringAfterLast('/')
                                    ?.trim()
                                    ?.toLongOrNull()
                                    ?.let { knownTotal = it }
                            }
                            var chunkRead = 0L
                            resp.body?.byteStream()?.use { input ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    out.write(buf, 0, read)
                                    chunkRead += read
                                    written += read
                                }
                            }
                            if (chunkRead == 0L) {
                                knownTotal = written
                            }
                            offset += chunkRead
                        }
                        if (knownTotal > 0L && offset >= knownTotal) break
                    }
                }
            }

            if (written <= 0L) {
                partFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded audio file was empty."))
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            val entity = DownloadedTrackEntity(
                id = track.id,
                title = track.title,
                artist = track.artist,
                artistId = track.artistId,
                album = track.album,
                albumId = track.albumId,
                durationSec = track.durationSec,
                durationText = track.durationText,
                artworkUrl = track.artworkUrl,
                filePath = targetFile.absolutePath,
                mimeType = stream.mimeType ?: "audio/mp4",
                fileSizeBytes = targetFile.length(),
                downloadedAtMs = System.currentTimeMillis()
            )
            dao.insertDownloadedTrack(entity)
            Result.success(entity)
        } catch (e: Exception) {
            partFile.delete()
            Result.failure(e)
        } finally {
            _downloadingIds.update { it - track.id }
        }
    }

    suspend fun removeDownload(trackId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getDownloadedTrack(trackId)
        if (existing != null) {
            runCatching { File(existing.filePath).delete() }
        }
        runCatching { File(downloadsDir, "$trackId.m4a").delete() }
        dao.deleteDownloadedTrack(trackId)
    }

    suspend fun getLocalAudioFile(trackId: String): File? = withContext(Dispatchers.IO) {
        val existing = dao.getDownloadedTrack(trackId) ?: return@withContext null
        val file = File(existing.filePath)
        if (file.exists() && file.length() > 0L) file else {
            dao.deleteDownloadedTrack(trackId)
            null
        }
    }
}
