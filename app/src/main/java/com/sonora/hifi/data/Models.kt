package com.sonora.hifi.data

import java.util.Locale
import java.util.UUID

enum class SourceType {
    DEMO, LOCAL, GDRIVE, TELEGRAM, URL
}

enum class RepeatModeState {
    OFF, ALL, ONE
}

data class Track(
    val id: String = "trk-" + UUID.randomUUID().toString().take(8),
    val title: String,
    val artist: String = "Nghệ sĩ chưa rõ",
    val album: String = "Đĩa đơn",
    val year: Int = 2026,
    val genre: String = "Lossless",
    val sourceType: SourceType = SourceType.LOCAL,
    val sourceLabel: String = "Cục bộ",
    val sourceId: String = "",
    val sourceUrl: String = "",
    val streamUrl: String = "",
    val fileName: String = "",
    val coverRes: String = "cover_master_tape",
    val coverUri: String = "",
    val format: String = "FLAC",
    val codec: String = "Lossless",
    val sampleRate: Int = 0,
    val bitDepth: Int = 0,
    val channels: Int = 2,
    val bitrate: Int = 0,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val lossless: Boolean = true,
    val favorite: Boolean = false,
    val playCount: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val overBotLimit: Boolean = false
) {
    fun specBadge(): String {
        val fmt = format.uppercase(Locale.US)
        return when {
            bitDepth > 0 && sampleRate > 0 -> {
                val khz = if (sampleRate % 1000 == 0) "${sampleRate / 1000}" else String.format(Locale.US, "%.1f", sampleRate / 1000.0)
                "$fmt $bitDepth/$khz"
            }
            bitrate > 0 -> "$fmt ${bitrate}k"
            else -> fmt
        }
    }

    fun specFull(): String {
        val parts = mutableListOf<String>()
        if (format.isNotBlank()) parts.add(format.uppercase(Locale.US))
        if (bitDepth > 0) parts.add("$bitDepth-bit")
        if (sampleRate > 0) {
            val khz = if (sampleRate % 1000 == 0) "${sampleRate / 1000}" else String.format(Locale.US, "%.1f", sampleRate / 1000.0)
            parts.add("$khz kHz")
        }
        if (bitrate > 0) parts.add("%,d kbps".format(Locale.US, bitrate))
        parts.add(if (channels == 1) "Mono" else if (channels == 2) "Stereo" else "${channels}ch")
        return parts.joinToString(" · ")
    }
}

data class Playlist(
    val id: String = "pl-" + UUID.randomUUID().toString().take(8),
    val name: String,
    val description: String = "",
    val coverRes: String = "cover_rain_window",
    val trackIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class AppSettings(
    val telegramBotToken: String = "",
    val telegramApiBase: String = "https://api.telegram.org",
    val gdriveApiKey: String = ""
)

data class LibraryData(
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val lyrics: Map<String, String> = emptyMap(),
    val settings: AppSettings = AppSettings()
)

data class LyricLine(
    val timeMs: Long?,
    val text: String
)

data class InspectOutcome(
    val kind: String, // "track" | "gdrive_folder" | "telegram_post" | "message" | "error"
    val item: Track? = null,
    val items: List<Track> = emptyList(),
    val message: String = "",
    val canAddDirectly: Boolean = false
)

object EqPresetCatalog {
    data class Preset(val key: String, val label: String, val ratios: List<Float>)

    // 5-band friendly relative curve mapped cleanly onto device hardware EQ bands
    val presets = listOf(
        Preset("flat", "Flat / Tham chiếu", listOf(0f, 0f, 0f, 0f, 0f)),
        Preset("warm_tube", "Warm Tube / Đèn ấm", listOf(0.28f, 0.22f, 0.05f, -0.06f, 0.14f)),
        Preset("vocal", "Vocal / Giọng hát", listOf(-0.18f, 0.1f, 0.36f, 0.24f, -0.08f)),
        Preset("jazz", "Jazz / Acoustic", listOf(0.24f, 0.12f, -0.08f, 0.16f, 0.26f)),
        Preset("classical", "Classical / Giao hưởng", listOf(0.26f, 0.08f, -0.06f, 0.18f, 0.32f)),
        Preset("bass", "Bass Boost / Trầm sâu", listOf(0.55f, 0.34f, 0f, 0.04f, 0.08f)),
        Preset("late_night", "Late Night / Đêm khuya", listOf(0.30f, 0.12f, 0.06f, 0.08f, -0.14f)),
        Preset("electronic", "Electronic / Chi tiết", listOf(0.42f, 0.18f, -0.12f, 0.22f, 0.38f))
    )
}

fun formatTimeMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%d:%02d".format(m, s)
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val units = arrayOf("B", "KB", "MB", "GB")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024.0 && i < units.lastIndex) {
        v /= 1024.0
        i++
    }
    return if (v >= 100 || i == 0) "%.0f %s".format(Locale.US, v, units[i])
    else "%.1f %s".format(Locale.US, v, units[i])
}

fun parseLrc(raw: String): List<LyricLine> {
    if (raw.isBlank()) return emptyList()
    val timeRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")
    val out = mutableListOf<LyricLine>()
    var hasTime = false
    for (line in raw.lines()) {
        val matches = timeRegex.findAll(line).toList()
        val text = line.replace(timeRegex, "").trim()
        if (matches.isNotEmpty()) {
            hasTime = true
            for (m in matches) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val msPart = if (frac.isEmpty()) 0L else frac.padEnd(3, '0').take(3).toLong()
                if (text.isNotEmpty()) out.add(LyricLine(min * 60_000L + sec * 1000L + msPart, text))
            }
        } else if (line.trim().isNotEmpty() && !line.trim().matches(Regex("""^\[(ar|ti|al|by|offset):.*]""", RegexOption.IGNORE_CASE))) {
            out.add(LyricLine(null, line.trim()))
        }
    }
    return if (hasTime) out.filter { it.timeMs != null }.sortedBy { it.timeMs } else out
}

fun detectFormat(fileName: String, mimeType: String = ""): Triple<String, String, Boolean> {
    val n = fileName.substringBefore('?').lowercase(Locale.US)
    val m = mimeType.lowercase(Locale.US)
    return when {
        n.endsWith(".flac") || m.contains("flac") -> Triple("FLAC", "FLAC Lossless", true)
        n.endsWith(".wav") || n.endsWith(".wave") || m.contains("wav") -> Triple("WAV", "PCM Uncompressed", true)
        n.endsWith(".aiff") || n.endsWith(".aif") || m.contains("aiff") -> Triple("AIFF", "PCM AIFF", true)
        n.endsWith(".alac") || m.contains("alac") -> Triple("ALAC", "Apple Lossless", true)
        n.endsWith(".dsf") || n.endsWith(".dff") -> Triple("DSD", "DSD Lossless", true)
        n.endsWith(".ape") || n.endsWith(".wv") -> Triple(n.substringAfterLast('.').uppercase(Locale.US), "Lossless", true)
        n.endsWith(".m4a") || m.contains("mp4") -> Triple("M4A", "AAC / ALAC", false)
        n.endsWith(".opus") || m.contains("opus") -> Triple("OPUS", "Opus", false)
        n.endsWith(".ogg") || n.endsWith(".oga") || m.contains("ogg") -> Triple("OGG", "Vorbis / FLAC", false)
        n.endsWith(".aac") || m.contains("aac") -> Triple("AAC", "AAC", false)
        else -> Triple("MP3", "MPEG Audio", false)
    }
}

fun cleanTitle(fileName: String): String {
    val base = fileName.substringAfterLast('/').substringBeforeLast('.')
    return base.replace('_', ' ').replace(Regex("\\s{2,}"), " ").trim().ifEmpty { "Bản nhạc không tên" }
}
