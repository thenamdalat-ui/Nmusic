package com.sonora.hifi.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File

class SonoraRepository(private val context: Context) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val file = File(context.filesDir, "sonora_library_v1.json")

    fun load(): LibraryData {
        if (!file.exists()) {
            val seed = buildSeedData()
            save(seed)
            return seed
        }
        return runCatching {
            gson.fromJson(file.readText(Charsets.UTF_8), LibraryData::class.java) ?: buildSeedData()
        }.getOrElse {
            buildSeedData()
        }
    }

    fun save(data: LibraryData) {
        val tmp = File(context.filesDir, "sonora_library_v1.json.tmp")
        tmp.writeText(gson.toJson(data), Charsets.UTF_8)
        tmp.renameTo(file)
    }

    private fun buildSeedData(): LibraryData {
        val now = System.currentTimeMillis()
        val tracks = mutableListOf<Track>()

        val demoDefs = listOf(
            Triple("demo-midnight-tube", "midnight_tube_warmup.wav", "cover_midnight_tube") to
                Triple("Midnight Tube Warmup", "Trần Minh Trio", "Nocturne Sessions Vol. I"),
            Triple("demo-saigon-rain", "saigon_rain_nocturne.wav", "cover_rain_window") to
                Triple("Mưa Đêm Qua Ô Kính", "Hạ Vy Ensemble", "Phố Cũ & Những Bản Nhạc Chậm")
        )

        demoDefs.forEachIndexed { idx, (keys, meta) ->
            val (id, fileName, coverRes) = keys
            val (title, artist, album) = meta
            val assetPath = "demo/$fileName"
            val size = runCatching { context.assets.openFd(assetPath).length }.getOrDefault(7_690_000L)
            val wav = runCatching {
                context.assets.open(assetPath).use { AudioMetaParser.parseWavStream(it, size) }
            }.getOrNull()

            tracks.add(
                Track(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    year = 2026,
                    genre = if (idx == 0) "Jazz · Rhodes" else "Chamber · Felt Piano",
                    sourceType = SourceType.DEMO,
                    sourceLabel = "Bản mẫu Hi-Res",
                    sourceUrl = "asset:///$assetPath",
                    streamUrl = "asset:///$assetPath",
                    fileName = fileName,
                    coverRes = coverRes,
                    format = "WAV",
                    codec = "PCM ${wav?.bitDepth ?: 24}-bit",
                    sampleRate = wav?.sampleRate ?: if (idx == 0) 48000 else 44100,
                    bitDepth = wav?.bitDepth ?: 24,
                    channels = wav?.channels ?: 2,
                    bitrate = wav?.bitrate ?: 2304,
                    durationMs = wav?.durationMs ?: 28000L,
                    sizeBytes = size,
                    lossless = true,
                    favorite = true,
                    playCount = if (idx == 0) 9 else 5,
                    addedAt = now - (2 - idx) * 600_000L
                )
            )
        }

        val lyrics = mapOf(
            "demo-midnight-tube" to """
                [00:00.00]♪ Nocturne Sessions Vol. I — Master 24-bit / 48 kHz ♪
                [00:02.60]Ánh đèn điện tử vàng ấm lan chậm khắp căn phòng nghe
                [00:06.80]Từng phím Rhodes buông nhẹ trên nền hợp âm Dm9
                [00:11.20]Không gian tĩnh lặng giữa từng nhịp ngân của dây bass
                [00:15.80]Âm trường mở rộng — tách bạch từng chi tiết nhỏ
                [00:20.40]Ghi âm trực tiếp vào băng từ analog không nén
                [00:24.80]♪ Thử bật EQ "Warm Tube" để cảm nhận độ ấm ♪
            """.trimIndent(),
            "demo-saigon-rain" to """
                [00:00.00]♪ Phố Cũ & Những Bản Nhạc Chậm — 24-bit / 44.1 kHz ♪
                [00:02.80]Những vệt nước mưa trượt dài qua khung cửa quán khuya
                [00:07.40]Ánh đèn đường vàng hắt xuống mặt nhựa đường ướt
                [00:12.00]Tiếng đàn felt piano chậm rãi ngân giữa đêm yên
                [00:16.80]Khoảnh khắc dành riêng cho tai nghe mở và tách trà nóng
                [00:21.50]Không còn tạp âm, chỉ còn âm nhạc nguyên bản
                [00:25.20]♪ Dư âm kéo dài ở quãng tám trầm ♪
            """.trimIndent()
        )

        val playlists = listOf(
            Playlist(
                id = "pl-late-night",
                name = "Đêm Muộn & Đèn Điện Tử",
                description = "Những bản thu ấm áp, tốc độ chậm dành cho cuối ngày.",
                coverRes = "cover_midnight_tube",
                trackIds = listOf("demo-midnight-tube", "demo-saigon-rain")
            ),
            Playlist(
                id = "pl-reference",
                name = "Thử Tai Nghe / Reference",
                description = "Tuyển chọn 24-bit không nén để kiểm tra DAC & tai nghe.",
                coverRes = "cover_master_tape",
                trackIds = listOf("demo-midnight-tube", "demo-saigon-rain")
            )
        )

        return LibraryData(tracks = tracks, playlists = playlists, lyrics = lyrics)
    }

    fun scanDeviceAudio(): List<Track> {
        val result = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.YEAR
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sort = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection, selection, null, sort
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val yearCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)

                while (c.moveToNext() && result.size < 250) {
                    val id = c.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val dispName = c.getString(nameCol) ?: "audio"
                    val mime = c.getString(mimeCol) ?: ""
                    val (fmt, codec, lossless) = detectFormat(dispName, mime)
                    val durMs = c.getLong(durCol)
                    val size = c.getLong(sizeCol)
                    val kbps = if (durMs > 0 && size > 0) ((size * 8L) / durMs).toInt() else 0

                    result.add(
                        Track(
                            id = "ms-$id",
                            title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: cleanTitle(dispName),
                            artist = c.getString(artistCol)?.takeIf { it != "<unknown>" } ?: "Nghệ sĩ trên máy",
                            album = c.getString(albumCol)?.takeIf { it != "<unknown>" } ?: "Bộ nhớ điện thoại",
                            year = c.getInt(yearCol).takeIf { it > 1900 } ?: 2026,
                            sourceType = SourceType.LOCAL,
                            sourceLabel = "Trên máy",
                            sourceUrl = contentUri.toString(),
                            streamUrl = contentUri.toString(),
                            fileName = dispName,
                            coverRes = if (lossless) "cover_dusk_horizon" else "cover_master_tape",
                            format = fmt,
                            codec = codec,
                            bitrate = kbps,
                            durationMs = durMs,
                            sizeBytes = size,
                            lossless = lossless
                        )
                    )
                }
            }
        }
        return result
    }
}
