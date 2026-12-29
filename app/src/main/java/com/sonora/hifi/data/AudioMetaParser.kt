package com.sonora.hifi.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/**
 * Parses genuine lossless metadata (FLAC STREAMINFO/VORBIS_COMMENT/PICTURE and WAV fmt/data)
 * directly on Android, falling back to MediaMetadataRetriever for MP3/M4A/OGG.
 */
object AudioMetaParser {

    fun parseLocalUri(context: Context, uri: Uri): Pair<Track, String> {
        var displayName = "audio.flac"
        var sizeBytes = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nIdx >= 0) displayName = c.getString(nIdx) ?: displayName
                if (sIdx >= 0 && !c.isNull(sIdx)) sizeBytes = c.getLong(sIdx)
            }
        }
        val mime = context.contentResolver.getType(uri) ?: ""
        val (fmt, codec, isLossless) = detectFormat(displayName, mime)

        var title = cleanTitle(displayName)
        var artist = "Thư viện trên máy"
        var album = "Tệp cục bộ"
        var sampleRate = 0
        var bitDepth = 0
        var channels = 2
        var bitrate = 0
        var durationMs = 0L
        var lyrics = ""
        var coverUri = ""

        val headerBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { readUpTo(it, 2 * 1024 * 1024) }
        }.getOrNull()

        if (headerBytes != null && headerBytes.size >= 44) {
            if (fmt == "FLAC" && headerBytes[0] == 'f'.code.toByte() && headerBytes[1] == 'L'.code.toByte()) {
                val flac = parseFlac(headerBytes, sizeBytes, context)
                flac.title?.let { title = it }
                flac.artist?.let { artist = it }
                flac.album?.let { album = it }
                if (flac.sampleRate > 0) sampleRate = flac.sampleRate
                if (flac.bitDepth > 0) bitDepth = flac.bitDepth
                if (flac.channels > 0) channels = flac.channels
                if (flac.durationMs > 0) durationMs = flac.durationMs
                if (flac.bitrate > 0) bitrate = flac.bitrate
                flac.lyrics?.let { lyrics = it }
                flac.coverUri?.let { coverUri = it }
            } else if (fmt == "WAV") {
                val wav = parseWavHeader(headerBytes, sizeBytes)
                if (wav != null) {
                    sampleRate = wav.sampleRate
                    bitDepth = wav.bitDepth
                    channels = wav.channels
                    bitrate = wav.bitrate
                    durationMs = wav.durationMs
                }
            }
        }

        if (durationMs <= 0L || bitrate <= 0) {
            runCatching {
                val mmr = MediaMetadataRetriever()
                mmr.setDataSource(context, uri)
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { if (it > 0) durationMs = it }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.let { if (bitrate == 0) bitrate = it / 1000 }
                if (sampleRate == 0) mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()?.let { sampleRate = it }
                if (coverUri.isEmpty()) {
                    mmr.embeddedPicture?.let { pic ->
                        coverUri = saveCoverBytes(context, pic)
                    }
                }
                mmr.release()
            }
        }

        val track = Track(
            title = title,
            artist = artist,
            album = album,
            sourceType = SourceType.LOCAL,
            sourceLabel = "Trên máy",
            sourceUrl = uri.toString(),
            streamUrl = uri.toString(),
            fileName = displayName,
            coverRes = if (isLossless) "cover_midnight_tube" else "cover_master_tape",
            coverUri = coverUri,
            format = fmt,
            codec = if (fmt == "WAV" && bitDepth > 0) "PCM $bitDepth-bit" else codec,
            sampleRate = sampleRate,
            bitDepth = bitDepth,
            channels = channels,
            bitrate = bitrate,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            lossless = isLossless
        )
        return track to lyrics
    }

    data class WavInfo(val sampleRate: Int, val bitDepth: Int, val channels: Int, val bitrate: Int, val durationMs: Long)

    fun parseWavStream(input: InputStream, fileSize: Long): WavInfo? {
        val header = readUpTo(input, 64)
        return parseWavHeader(header, fileSize)
    }

    private fun parseWavHeader(bytes: ByteArray, fileSize: Long): WavInfo? {
        if (bytes.size < 44) return null
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || wave != "WAVE") return null
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val channels = bb.getShort(22).toInt() and 0xFFFF
        val sampleRate = bb.getInt(24)
        val byteRate = bb.getInt(28)
        val bitDepth = bb.getShort(34).toInt() and 0xFFFF
        val dataSize = if (fileSize > 44) fileSize - 44 else (bb.getInt(40).toLong() and 0xFFFFFFFFL)
        val durMs = if (byteRate > 0) (dataSize * 1000L) / byteRate else 0L
        val kbps = (byteRate * 8) / 1000
        return WavInfo(sampleRate, bitDepth, channels, kbps, durMs)
    }

    private class FlacParsed {
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var lyrics: String? = null
        var coverUri: String? = null
        var sampleRate = 0
        var bitDepth = 0
        var channels = 2
        var bitrate = 0
        var durationMs = 0L
    }

    private fun parseFlac(bytes: ByteArray, fileSize: Long, context: Context): FlacParsed {
        val out = FlacParsed()
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        var pos = 4
        var isLast = false
        while (!isLast && pos + 4 <= bytes.size) {
            val head = bytes[pos].toInt() and 0xFF
            isLast = (head and 0x80) != 0
            val type = head and 0x7F
            val len = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)
            pos += 4
            if (pos + len > bytes.size) break

            if (type == 0 && len >= 34) {
                val b10 = bytes[pos + 10].toInt() and 0xFF
                val b11 = bytes[pos + 11].toInt() and 0xFF
                val b12 = bytes[pos + 12].toInt() and 0xFF
                val b13 = bytes[pos + 13].toInt() and 0xFF
                out.sampleRate = (b10 shl 12) or (b11 shl 4) or ((b12 ushr 4) and 0x0F)
                out.channels = ((b12 ushr 1) and 0x07) + 1
                out.bitDepth = (((b12 and 0x01) shl 4) or ((b13 ushr 4) and 0x0F)) + 1
                val totalHigh = (b13 and 0x0F).toLong()
                val totalLow = bb.getInt(pos + 14).toLong() and 0xFFFFFFFFL
                val totalSamples = (totalHigh shl 32) or totalLow
                if (out.sampleRate > 0) {
                    out.durationMs = (totalSamples * 1000L) / out.sampleRate
                    if (out.durationMs > 0 && fileSize > 0) {
                        out.bitrate = ((fileSize * 8L * 1000L) / out.durationMs / 1000L).toInt()
                    }
                }
            } else if (type == 4) {
                runCatching {
                    val vbb = ByteBuffer.wrap(bytes, pos, len).order(ByteOrder.LITTLE_ENDIAN)
                    val vendorLen = vbb.int
                    vbb.position(vbb.position() + vendorLen)
                    val count = vbb.int
                    repeat(count.coerceAtMost(128)) {
                        val cLen = vbb.int
                        if (cLen <= 0 || vbb.remaining() < cLen) return@repeat
                        val sBytes = ByteArray(cLen)
                        vbb.get(sBytes)
                        val str = String(sBytes, Charsets.UTF_8)
                        val eq = str.indexOf('=')
                        if (eq > 0) {
                            val k = str.substring(0, eq).uppercase()
                            val v = str.substring(eq + 1).trim()
                            when (k) {
                                "TITLE" -> if (v.isNotEmpty()) out.title = v
                                "ARTIST" -> if (v.isNotEmpty()) out.artist = v
                                "ALBUM" -> if (v.isNotEmpty()) out.album = v
                                "LYRICS" -> if (v.isNotEmpty()) out.lyrics = v
                            }
                        }
                    }
                }
            } else if (type == 6 && out.coverUri == null) {
                runCatching {
                    var p = pos + 4
                    val mimeLen = bb.getInt(p); p += 4 + mimeLen
                    val descLen = bb.getInt(p); p += 4 + descLen + 16
                    val dataLen = bb.getInt(p); p += 4
                    if (dataLen in 1..(1500 * 1024) && p + dataLen <= pos + len) {
                        out.coverUri = saveCoverBytes(context, bytes.copyOfRange(p, p + dataLen))
                    }
                }
            }
            pos += len
        }
        return out
    }

    private fun saveCoverBytes(context: Context, bytes: ByteArray): String {
        val dir = File(context.filesDir, "covers").apply { mkdirs() }
        val file = File(dir, "cov_${UUID.randomUUID().toString().take(8)}.jpg")
        file.writeBytes(bytes)
        return Uri.fromFile(file).toString()
    }

    private fun readUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(maxBytes)
        var offset = 0
        while (offset < maxBytes) {
            val read = input.read(buffer, offset, maxBytes - offset)
            if (read <= 0) break
            offset += read
        }
        return buffer.copyOf(offset)
    }
}
