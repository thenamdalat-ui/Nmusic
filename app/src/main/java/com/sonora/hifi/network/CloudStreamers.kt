package com.sonora.hifi.network

import com.google.gson.JsonParser
import com.sonora.hifi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Native on-device streaming resolver for Google Drive (with large-file confirm bypass),
 * Telegram public embed posts, Telegram Bot API Inbox, and direct lossless HTTP URLs.
 */
object CloudStreamers {

    private val cookieStore = HashMap<String, MutableList<Cookie>>()

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .cookieJar(object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                val list = cookieStore.getOrPut(url.host) { mutableListOf() }
                list.removeAll { old -> cookies.any { it.name == old.name } }
                list.addAll(cookies)
            }
            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                return cookieStore[url.host].orEmpty()
            }
        })
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) SonoraHiFi/1.0")
                .build()
            chain.proceed(req)
        }
        .build()

    fun parseGoogleDrive(raw: String): Pair<String, String>? {
        val input = raw.trim()
        Regex("""drive\.google\.com/drive/(?:u/\d+/)?folders/([a-zA-Z0-9_-]{10,})""").find(input)?.let {
            return "folder" to it.groupValues[1]
        }
        Regex("""drive\.google\.com/file/d/([a-zA-Z0-9_-]{10,})""").find(input)?.let {
            return "file" to it.groupValues[1]
        }
        Regex("""(?:drive\.google\.com|drive\.usercontent\.google\.com)\S*[?&]id=([a-zA-Z0-9_-]{10,})""").find(input)?.let {
            return "file" to it.groupValues[1]
        }
        return null
    }

    fun parseTelegram(raw: String): Triple<String, String, String>? {
        val input = raw.trim()
        Regex("""(?:https?://)?(?:t\.me|telegram\.me)/c/(\d+)/(\d+)""", RegexOption.IGNORE_CASE).find(input)?.let {
            return Triple("private_post", "-100${it.groupValues[1]}", it.groupValues[2])
        }
        Regex("""(?:https?://)?(?:t\.me|telegram\.me)/(?:s/)?([a-zA-Z0-9_]{4,})/(\d+)""", RegexOption.IGNORE_CASE).find(input)?.let {
            return Triple("public_post", it.groupValues[1], it.groupValues[2])
        }
        Regex("""(?:https?://)?(?:t\.me|telegram\.me)/(?:s/)?([a-zA-Z0-9_]{4,})/?(?:\?.*)?$""", RegexOption.IGNORE_CASE).find(input)?.let {
            return Triple("channel", it.groupValues[1], "")
        }
        return null
    }

    suspend fun inspectAnyUrl(rawUrl: String, settings: AppSettings): InspectOutcome = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (url.isEmpty()) return@withContext InspectOutcome("error", message = "Vui lòng dán đường dẫn Google Drive, Telegram hoặc URL âm thanh.")

        runCatching {
            parseGoogleDrive(url)?.let { (kind, id) ->
                return@withContext if (kind == "folder") {
                    val items = listGdriveFolder(id, settings.gdriveApiKey)
                    InspectOutcome("gdrive_folder", items = items, message = "Tìm thấy ${items.size} tệp âm thanh trong thư mục Drive.")
                } else {
                    val tr = inspectGdriveFile(id, settings.gdriveApiKey)
                    InspectOutcome("track", item = tr, canAddDirectly = true)
                }
            }

            parseTelegram(url)?.let { (kind, a, b) ->
                return@withContext when (kind) {
                    "public_post" -> inspectTelegramPublicPost(a, b)
                    "private_post" -> InspectOutcome(
                        "message",
                        message = "Đây là liên kết kênh/nhóm Telegram riêng tư. Cách nhanh nhất: forward bài nhạc đó tới Telegram Bot của bạn rồi nhấn \"Đồng bộ từ Bot\"!"
                    )
                    else -> InspectOutcome(
                        "message",
                        message = "Đã nhận diện kênh @$a. Hãy dán link cụ thể tới 1 bài nhạc (vd: https://t.me/$a/123) hoặc forward vào Telegram Bot cá nhân."
                    )
                }
            }

            val tr = inspectDirectUrl(url)
            InspectOutcome("track", item = tr, canAddDirectly = true)
        }.getOrElse { err ->
            InspectOutcome("error", message = err.message ?: "Không thể kiểm tra đường dẫn này.")
        }
    }

    fun buildGdriveDownloadUrl(fileId: String, apiKey: String): String {
        return if (apiKey.isNotBlank()) {
            "https://www.googleapis.com/drive/v3/files/${encode(fileId)}?alt=media&key=${encode(apiKey.trim())}"
        } else {
            "https://drive.usercontent.google.com/download?id=${encode(fileId)}&export=download&confirm=t"
        }
    }

    private fun inspectGdriveFile(fileId: String, apiKey: String): Track {
        var fileName = ""
        var mime = ""
        var size = 0L

        if (apiKey.isNotBlank()) {
            runCatching {
                val metaUrl = "https://www.googleapis.com/drive/v3/files/${encode(fileId)}?fields=id,name,mimeType,size&key=${encode(apiKey.trim())}"
                httpClient.newCall(Request.Builder().url(metaUrl).build()).execute().use { res ->
                    if (res.isSuccessful) {
                        val obj = JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject
                        fileName = obj.get("name")?.asString.orEmpty()
                        mime = obj.get("mimeType")?.asString.orEmpty()
                        size = obj.get("size")?.asLong ?: 0L
                    }
                }
            }
        }

        val streamUrl = buildGdriveDownloadUrl(fileId, apiKey)
        if (fileName.isEmpty()) {
            val req = Request.Builder().url(streamUrl).header("Range", "bytes=0-1").build()
            httpClient.newCall(req).execute().use { res ->
                val ct = res.header("Content-Type").orEmpty().lowercase()
                if (ct.contains("text/html")) {
                    val body = res.body?.string().orEmpty()
                    if (body.contains("ServiceLogin") || body.contains("accounts.google.com")) {
                        throw IllegalStateException("Tệp Google Drive đang để riêng tư. Hãy bật chia sẻ \"Bất kỳ ai có đường liên kết\".")
                    }
                }
                fileName = parseDispositionFilename(res.header("Content-Disposition").orEmpty())
                if (mime.isEmpty() && !ct.contains("octet-stream")) mime = ct
                res.header("Content-Range")?.let { cr ->
                    Regex("""/(\d+)$""").find(cr)?.groupValues?.get(1)?.toLongOrNull()?.let { size = it }
                }
                if (size == 0L) res.header("Content-Length")?.toLongOrNull()?.let { size = it }
            }
        }

        val (fmt, codec, lossless) = detectFormat(fileName, mime)
        return Track(
            title = cleanTitle(fileName.ifEmpty { "Google Drive (${fileId.take(6)})" }),
            artist = "Google Drive Cloud",
            album = "Thư viện Drive",
            sourceType = SourceType.GDRIVE,
            sourceLabel = "Google Drive",
            sourceId = fileId,
            sourceUrl = "https://drive.google.com/file/d/$fileId/view",
            streamUrl = streamUrl,
            fileName = fileName.ifEmpty { "gdrive_$fileId.${fmt.lowercase()}" },
            coverRes = "cover_dusk_horizon",
            format = fmt,
            codec = codec,
            sizeBytes = size,
            lossless = lossless
        )
    }

    private fun listGdriveFolder(folderId: String, apiKey: String): List<Track> {
        if (apiKey.isBlank()) {
            throw IllegalStateException("Để quét cả thư mục Drive, hãy thêm Google Drive API Key miễn phí trong mục Cài đặt. Hoặc dán trực tiếp link từng tệp nhạc!")
        }
        val q = encode("'$folderId' in parents and trashed = false")
        val url = "https://www.googleapis.com/drive/v3/files?q=$q&pageSize=100&fields=files(id,name,mimeType,size)&key=${encode(apiKey.trim())}"
        httpClient.newCall(Request.Builder().url(url).build()).execute().use { res ->
            if (!res.isSuccessful) throw IllegalStateException("Google Drive API lỗi HTTP ${res.code}. Kiểm tra API Key và quyền chia sẻ thư mục.")
            val arr = JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject.getAsJsonArray("files") ?: return emptyList()
            val exts = setOf(".flac", ".wav", ".wave", ".aiff", ".alac", ".m4a", ".mp3", ".aac", ".ogg", ".opus", ".dsf", ".ape")
            return arr.mapNotNull { el ->
                val o = el.asJsonObject
                val id = o.get("id")?.asString ?: return@mapNotNull null
                val name = o.get("name")?.asString ?: return@mapNotNull null
                val mime = o.get("mimeType")?.asString.orEmpty()
                if (!mime.startsWith("audio/") && exts.none { name.lowercase().endsWith(it) }) return@mapNotNull null
                val (fmt, codec, lossless) = detectFormat(name, mime)
                Track(
                    title = cleanTitle(name),
                    artist = "Google Drive Cloud",
                    album = "Thư mục Drive",
                    sourceType = SourceType.GDRIVE,
                    sourceLabel = "Google Drive",
                    sourceId = id,
                    sourceUrl = "https://drive.google.com/file/d/$id/view",
                    streamUrl = buildGdriveDownloadUrl(id, apiKey),
                    fileName = name,
                    coverRes = "cover_dusk_horizon",
                    format = fmt,
                    codec = codec,
                    sizeBytes = o.get("size")?.asLong ?: 0L,
                    lossless = lossless
                )
            }
        }
    }

    private fun inspectTelegramPublicPost(channel: String, postId: String): InspectOutcome {
        val url = "https://t.me/${encode(channel)}/${encode(postId)}?embed=1"
        val html = httpClient.newCall(Request.Builder().url(url).build()).execute().use { it.body?.string().orEmpty() }
        val docTitle = Regex("""tgme_widget_message_document_title[^>]*>([\s\S]*?)</div>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty()
        val extra = Regex("""tgme_widget_message_document_extra[^>]*>([\s\S]*?)</div>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty()
        val audioSrc = Regex("""<audio[^>]+src="([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.replace("&amp;", "&").orEmpty()

        val fn = docTitle.ifEmpty { "${channel}_$postId.flac" }
        val (fmt, codec, lossless) = detectFormat(fn, "")
        val track = Track(
            title = cleanTitle(docTitle.ifEmpty { "Telegram @$channel #$postId" }),
            artist = "@$channel",
            album = "Telegram · $channel",
            sourceType = SourceType.TELEGRAM,
            sourceLabel = "Telegram",
            sourceUrl = "https://t.me/$channel/$postId",
            streamUrl = audioSrc,
            fileName = fn,
            coverRes = "cover_rain_window",
            format = fmt,
            codec = codec,
            lossless = lossless
        )
        val note = if (audioSrc.isNotEmpty()) {
            "Tìm thấy luồng âm thanh công khai ($extra) — nhấn Thêm để nghe ngay!"
        } else {
            "Telegram ẩn link tải trực tiếp cho tệp tài liệu/FLAC này. Hãy forward bài nhạc vào Bot Telegram của bạn rồi nhấn \"Đồng bộ từ Bot\" để stream trực tiếp!"
        }
        return InspectOutcome("telegram_post", item = track, message = note, canAddDirectly = audioSrc.isNotEmpty())
    }

    suspend fun testTelegramBot(token: String, baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/').ifEmpty { "https://api.telegram.org" }
            if (token.isBlank()) throw IllegalArgumentException("Chưa nhập Telegram Bot Token.")
            val url = "$cleanBase/bot${token.trim()}/getMe"
            httpClient.newCall(Request.Builder().url(url).build()).execute().use { res ->
                val obj = JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject
                if (!obj.get("ok").asBoolean) throw IllegalStateException(obj.get("description")?.asString ?: "Bot Token không hợp lệ.")
                obj.getAsJsonObject("result").get("username").asString
            }
        }
    }

    suspend fun syncTelegramBot(settings: AppSettings): Result<List<Track>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = settings.telegramBotToken.trim()
            if (token.isEmpty()) throw IllegalStateException("Chưa cấu hình Telegram Bot Token trong mục Cài đặt.")
            val base = settings.telegramApiBase.trim().trimEnd('/').ifEmpty { "https://api.telegram.org" }
            val url = "$base/bot$token/getUpdates?limit=100"
            httpClient.newCall(Request.Builder().url(url).build()).execute().use { res ->
                val root = JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject
                if (!root.get("ok").asBoolean) throw IllegalStateException(root.get("description")?.asString ?: "Telegram API báo lỗi.")
                val updates = root.getAsJsonArray("result") ?: return@runCatching emptyList()
                val audioExts = setOf(".flac", ".wav", ".wave", ".aiff", ".alac", ".m4a", ".mp3", ".aac", ".ogg", ".opus", ".dsf", ".ape")
                val seen = mutableSetOf<String>()
                val found = mutableListOf<Track>()

                for (el in updates) {
                    val u = el.asJsonObject
                    val msg = (u.getAsJsonObject("message")
                        ?: u.getAsJsonObject("channel_post")
                        ?: u.getAsJsonObject("edited_message")
                        ?: continue)
                    val chatTitle = msg.getAsJsonObject("chat")?.get("title")?.asString ?: "Telegram Cloud"

                    val audio = msg.getAsJsonObject("audio")
                    val doc = msg.getAsJsonObject("document")
                    val media = when {
                        audio != null -> audio
                        doc != null -> {
                            val fn = doc.get("file_name")?.asString.orEmpty().lowercase()
                            val mime = doc.get("mime_type")?.asString.orEmpty().lowercase()
                            if (mime.startsWith("audio/") || audioExts.any { fn.endsWith(it) }) doc else null
                        }
                        else -> null
                    } ?: continue

                    val fileId = media.get("file_id")?.asString ?: continue
                    val uniq = media.get("file_unique_id")?.asString ?: fileId
                    if (!seen.add(uniq)) continue

                    val fn = media.get("file_name")?.asString ?: "telegram_track.flac"
                    val title = media.get("title")?.asString?.takeIf { it.isNotBlank() } ?: cleanTitle(fn)
                    val artist = media.get("performer")?.asString?.takeIf { it.isNotBlank() } ?: chatTitle
                    val durMs = (media.get("duration")?.asLong ?: 0L) * 1000L
                    val size = media.get("file_size")?.asLong ?: 0L
                    val mime = media.get("mime_type")?.asString.orEmpty()
                    val (fmt, codec, lossless) = detectFormat(fn, mime)
                    val overLimit = size > 20L * 1024L * 1024L && base.contains("api.telegram.org")

                    found.add(
                        Track(
                            title = title,
                            artist = artist,
                            album = chatTitle,
                            sourceType = SourceType.TELEGRAM,
                            sourceLabel = "Telegram Bot",
                            sourceId = fileId,
                            sourceUrl = "telegram://file/$fileId",
                            streamUrl = "telegram://file/$fileId",
                            fileName = fn,
                            coverRes = "cover_rain_window",
                            format = fmt,
                            codec = codec,
                            durationMs = durMs,
                            sizeBytes = size,
                            lossless = lossless,
                            overBotLimit = overLimit
                        )
                    )
                }
                found.reversed()
            }
        }
    }

    suspend fun resolveTelegramDownloadUrl(fileId: String, settings: AppSettings): String = withContext(Dispatchers.IO) {
        val token = settings.telegramBotToken.trim()
        if (token.isEmpty()) throw IllegalStateException("Chưa cấu hình Telegram Bot Token.")
        val base = settings.telegramApiBase.trim().trimEnd('/').ifEmpty { "https://api.telegram.org" }
        val url = "$base/bot$token/getFile?file_id=${encode(fileId)}"
        httpClient.newCall(Request.Builder().url(url).build()).execute().use { res ->
            val root = JsonParser.parseString(res.body?.string().orEmpty()).asJsonObject
            if (!root.get("ok").asBoolean) throw IllegalStateException(root.get("description")?.asString ?: "Không lấy được đường dẫn tệp Telegram.")
            val filePath = root.getAsJsonObject("result").get("file_path").asString
            "$base/file/bot$token/$filePath"
        }
    }

    private fun inspectDirectUrl(rawUrl: String): Track {
        val req = Request.Builder().url(rawUrl).header("Range", "bytes=0-1").build()
        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful && res.code != 206) throw IllegalStateException("Máy chủ nguồn trả về lỗi HTTP ${res.code}.")
            val disp = parseDispositionFilename(res.header("Content-Disposition").orEmpty())
            val urlName = runCatching { URLDecoder.decode(rawUrl.substringAfterLast('/').substringBefore('?'), "UTF-8") }.getOrDefault("stream.flac")
            val fn = disp.ifEmpty { urlName }
            val mime = res.header("Content-Type").orEmpty().substringBefore(';').trim()
            var size = 0L
            res.header("Content-Range")?.let { cr ->
                Regex("""/(\d+)$""").find(cr)?.groupValues?.get(1)?.toLongOrNull()?.let { size = it }
            }
            if (size == 0L) res.header("Content-Length")?.toLongOrNull()?.let { size = it }
            val (fmt, codec, lossless) = detectFormat(fn, mime)
            val host = runCatching { java.net.URI(rawUrl).host?.removePrefix("www.") ?: "Online" }.getOrDefault("Online")
            return Track(
                title = cleanTitle(fn),
                artist = host,
                album = "Online Stream",
                sourceType = SourceType.URL,
                sourceLabel = "Link trực tuyến",
                sourceUrl = rawUrl,
                streamUrl = rawUrl,
                fileName = fn,
                coverRes = "cover_master_tape",
                format = fmt,
                codec = codec,
                sizeBytes = size,
                lossless = lossless
            )
        }
    }

    private fun parseDispositionFilename(disp: String): String {
        Regex("""filename\*=UTF-8''([^;]+)""", RegexOption.IGNORE_CASE).find(disp)?.let {
            return runCatching { URLDecoder.decode(it.groupValues[1].trim().trim('"'), "UTF-8") }.getOrDefault(it.groupValues[1])
        }
        Regex("""filename="?([^";]+)"?""", RegexOption.IGNORE_CASE).find(disp)?.let {
            return it.groupValues[1].trim()
        }
        return ""
    }

    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")
}
