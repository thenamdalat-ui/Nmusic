package com.sonora.hifi.ui

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.sonora.hifi.SonoraApp
import com.sonora.hifi.data.*
import com.sonora.hifi.network.CloudStreamers
import com.sonora.hifi.player.AudioFxController
import com.sonora.hifi.player.EqBandUi
import com.sonora.hifi.player.SonoraPlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NavTab(val label: String) {
    HOME("Trang chủ"),
    LIBRARY("Thư viện"),
    SOURCES("Trực tuyến"),
    PLAYLISTS("Playlist"),
    SETTINGS("Cài đặt")
}

data class SonoraUiState(
    val activeTab: NavTab = NavTab.HOME,
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val lyricsMap: Map<String, String> = emptyMap(),
    val settings: AppSettings = AppSettings(),

    val currentTrackId: String? = null,
    val queueIds: List<String> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPct: Float = 0f,
    val shuffle: Boolean = false,
    val repeat: RepeatModeState = RepeatModeState.ALL,
    val playbackSpeed: Float = 1f,

    val showNowPlaying: Boolean = false,
    val npSubTab: Int = 0, // 0=Player, 1=Lyrics, 2=EQ, 3=Info
    val vinylMode: Boolean = false,
    val selectedPlaylistId: String? = null,

    val searchQuery: String = "",
    val formatFilter: String = "all",
    val sourceFilter: String = "all",

    val eqEnabled: Boolean = true,
    val eqPreset: String = "flat",
    val eqBands: List<EqBandUi> = emptyList(),
    val eqMinMb: Int = -1500,
    val eqMaxMb: Int = 1500,
    val bassStrength: Int = 0,
    val loudnessMb: Int = 0,

    val sleepRemainingMin: Int = 0,

    val isInspecting: Boolean = false,
    val inspectOutcome: InspectOutcome? = null,
    val isSyncingTg: Boolean = false,
    val tgInbox: List<Track> = emptyList(),
    val statusMessage: String? = null
) {
    val currentTrack: Track?
        get() = tracks.find { it.id == currentTrackId }

    val currentLyrics: List<LyricLine>
        get() = parseLrc(lyricsMap[currentTrackId].orEmpty())
}

@OptIn(UnstableApi::class)
class SonoraViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SonoraRepository(app)
    val fx: AudioFxController get() = SonoraApp.audioFx

    private val _state = MutableStateFlow(SonoraUiState())
    val state: StateFlow<SonoraUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var sleepJob: Job? = null

    init {
        val loaded = repo.load()
        _state.update {
            it.copy(
                tracks = loaded.tracks,
                playlists = loaded.playlists,
                lyricsMap = loaded.lyrics,
                settings = loaded.settings,
                currentTrackId = loaded.tracks.firstOrNull()?.id,
                queueIds = loaded.tracks.map { t -> t.id },
                durationMs = loaded.tracks.firstOrNull()?.durationMs ?: 0L,
                eqBands = fx.bands,
                eqMinMb = fx.minMb,
                eqMaxMb = fx.maxMb
            )
        }
        connectMediaService()
        startProgressTicker()
    }

    private fun connectMediaService() {
        val ctx = getApplication<Application>()
        val token = SessionToken(ctx, ComponentName(ctx, SonoraPlaybackService::class.java))
        controllerFuture = MediaController.Builder(ctx, token).buildAsync()
        viewModelScope.launch {
            runCatching {
                val ctrl = controllerFuture!!.await()
                controller = ctrl
                ctrl.addListener(playerListener)
                ctrl.repeatMode = Player.REPEAT_MODE_ALL
                syncEqUi()
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = controller ?: return
            if (playbackState == Player.STATE_READY) {
                val dur = ctrl.duration.takeIf { it > 0 } ?: _state.value.durationMs
                _state.update { it.copy(durationMs = dur) }
            }
            if (playbackState == Player.STATE_ENDED) {
                playNext(auto = true)
            }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            fx.attach(audioSessionId)
            syncEqUi()
        }

        override fun onPlayerError(error: PlaybackException) {
            showToast("Lỗi phát nhạc: ${error.localizedMessage ?: "Không thể giải mã luồng"}")
            _state.update { it.copy(isPlaying = false) }
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                val ctrl = controller
                if (ctrl != null && _state.value.currentTrackId != null) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    val buf = if (dur > 0L) (ctrl.bufferedPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
                    _state.update { it.copy(positionMs = pos, durationMs = dur, bufferedPct = buf) }
                }
                delay(280L)
            }
        }
    }

    private fun persist() {
        val s = _state.value
        viewModelScope.launch(Dispatchers.IO) {
            repo.save(LibraryData(s.tracks, s.playlists, s.lyricsMap, s.settings))
        }
    }

    fun showToast(msg: String) {
        _state.update { it.copy(statusMessage = msg) }
    }

    fun clearToast() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun setTab(tab: NavTab) {
        _state.update { it.copy(activeTab = tab, selectedPlaylistId = null) }
    }

    fun openNowPlaying(open: Boolean, subTab: Int? = null) {
        _state.update { it.copy(showNowPlaying = open, npSubTab = subTab ?: it.npSubTab) }
    }

    fun setNpSubTab(idx: Int) {
        _state.update { it.copy(npSubTab = idx) }
    }

    fun toggleVinylMode() {
        _state.update { it.copy(vinylMode = !it.vinylMode) }
    }

    fun setSearch(q: String) {
        _state.update { it.copy(searchQuery = q) }
    }

    fun setFormatFilter(fmt: String) {
        _state.update { it.copy(formatFilter = fmt) }
    }

    fun setSourceFilter(src: String) {
        _state.update { it.copy(sourceFilter = src) }
    }

    fun openPlaylist(playlistId: String?) {
        _state.update { it.copy(selectedPlaylistId = playlistId, activeTab = NavTab.PLAYLISTS) }
    }

    fun playTrack(track: Track, newQueue: List<Track>? = null) {
        val qIds = newQueue?.map { it.id } ?: _state.value.queueIds.let {
            if (it.contains(track.id)) it else listOf(track.id) + it
        }
        val updatedTracks = _state.value.tracks.map {
            if (it.id == track.id) it.copy(playCount = it.playCount + 1) else it
        }
        _state.update {
            it.copy(
                tracks = updatedTracks,
                currentTrackId = track.id,
                queueIds = qIds,
                positionMs = 0L,
                durationMs = track.durationMs
            )
        }
        persist()

        viewModelScope.launch {
            runCatching {
                val uriStr = when {
                    track.sourceType == SourceType.TELEGRAM && track.sourceId.isNotBlank() && track.streamUrl.startsWith("telegram://") -> {
                        CloudStreamers.resolveTelegramDownloadUrl(track.sourceId, _state.value.settings)
                    }
                    track.sourceType == SourceType.GDRIVE && track.sourceId.isNotBlank() -> {
                        CloudStreamers.buildGdriveDownloadUrl(track.sourceId, _state.value.settings.gdriveApiKey)
                    }
                    else -> track.streamUrl.ifEmpty { track.sourceUrl }
                }
                if (uriStr.isBlank()) throw IllegalStateException("Bài hát chưa có đường dẫn phát hợp lệ.")

                val meta = MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .build()

                val mediaItem = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(Uri.parse(uriStr))
                    .setMediaMetadata(meta)
                    .build()

                val ctrl = controller ?: return@launch
                ctrl.setMediaItem(mediaItem)
                ctrl.setPlaybackSpeed(_state.value.playbackSpeed)
                ctrl.prepare()
                ctrl.play()
                syncEqUi()
            }.onFailure { err ->
                showToast(err.message ?: "Không thể phát bài hát.")
            }
        }
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        val cur = _state.value.currentTrack
        if (ctrl.mediaItemCount == 0 && cur != null) {
            playTrack(cur)
            return
        }
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = ms.coerceAtLeast(0L)) }
    }

    fun playNext(auto: Boolean = false) {
        val s = _state.value
        if (s.queueIds.isEmpty()) return
        if (auto && s.repeat == RepeatModeState.ONE) {
            seekTo(0L)
            controller?.play()
            return
        }
        val curIdx = s.queueIds.indexOf(s.currentTrackId)
        val nextIdx = if (s.shuffle && s.queueIds.size > 1) {
            var r: Int
            do { r = s.queueIds.indices.random() } while (r == curIdx)
            r
        } else {
            val cand = curIdx + 1
            if (cand >= s.queueIds.size) {
                if (s.repeat == RepeatModeState.ALL || !auto) 0 else return
            } else cand
        }
        s.tracks.find { it.id == s.queueIds[nextIdx] }?.let { playTrack(it) }
    }

    fun playPrev() {
        if (_state.value.positionMs > 3500L) {
            seekTo(0L)
            return
        }
        val s = _state.value
        if (s.queueIds.isEmpty()) return
        val curIdx = s.queueIds.indexOf(s.currentTrackId).coerceAtLeast(0)
        val prevIdx = (curIdx - 1 + s.queueIds.size) % s.queueIds.size
        s.tracks.find { it.id == s.queueIds[prevIdx] }?.let { playTrack(it) }
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffle = !it.shuffle) }
    }

    fun cycleRepeat() {
        val next = when (_state.value.repeat) {
            RepeatModeState.OFF -> RepeatModeState.ALL
            RepeatModeState.ALL -> RepeatModeState.ONE
            RepeatModeState.ONE -> RepeatModeState.OFF
        }
        _state.update { it.copy(repeat = next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val s = speed.coerceIn(0.5f, 2.0f)
        controller?.setPlaybackSpeed(s)
        _state.update { it.copy(playbackSpeed = s) }
    }

    fun toggleFavorite(trackId: String) {
        _state.update { s ->
            s.copy(tracks = s.tracks.map { if (it.id == trackId) it.copy(favorite = !it.favorite) else it })
        }
        persist()
    }

    fun deleteTrack(trackId: String) {
        _state.update { s ->
            s.copy(
                tracks = s.tracks.filterNot { it.id == trackId },
                queueIds = s.queueIds.filterNot { it == trackId },
                playlists = s.playlists.map { pl -> pl.copy(trackIds = pl.trackIds.filterNot { it == trackId }) }
            )
        }
        persist()
        showToast("Đã xoá khỏi thư viện.")
    }

    fun saveLyrics(trackId: String, rawLrc: String) {
        _state.update { s -> s.copy(lyricsMap = s.lyricsMap + (trackId to rawLrc)) }
        persist()
        showToast("Đã lưu lời bài hát .lrc.")
    }

    // ─── Playlists ───
    fun createPlaylist(name: String, desc: String) {
        if (name.isBlank()) return
        val pl = Playlist(name = name.trim(), description = desc.trim())
        _state.update { it.copy(playlists = it.playlists + pl) }
        persist()
        showToast("Đã tạo playlist \"${pl.name}\".")
    }

    fun deletePlaylist(playlistId: String) {
        _state.update {
            it.copy(
                playlists = it.playlists.filterNot { p -> p.id == playlistId },
                selectedPlaylistId = if (it.selectedPlaylistId == playlistId) null else it.selectedPlaylistId
            )
        }
        persist()
        showToast("Đã xoá playlist.")
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        _state.update { s ->
            s.copy(
                playlists = s.playlists.map { pl ->
                    if (pl.id == playlistId && !pl.trackIds.contains(trackId)) pl.copy(trackIds = pl.trackIds + trackId)
                    else pl
                }
            )
        }
        persist()
        showToast("Đã thêm vào playlist.")
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        _state.update { s ->
            s.copy(
                playlists = s.playlists.map { pl ->
                    if (pl.id == playlistId) pl.copy(trackIds = pl.trackIds.filterNot { it == trackId })
                    else pl
                }
            )
        }
        persist()
    }

    // ─── Local Files ───
    fun importLocalUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            var first: Track? = null
            val added = mutableListOf<Track>()
            val newLyrics = mutableMapOf<String, String>()
            for (uri in uris) {
                runCatching {
                    ctx.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                runCatching {
                    val (tr, lyr) = AudioMetaParser.parseLocalUri(ctx, uri)
                    added.add(tr)
                    if (lyr.isNotBlank()) newLyrics[tr.id] = lyr
                    if (first == null) first = tr
                }
            }
            if (added.isNotEmpty()) {
                _state.update { s ->
                    s.copy(
                        tracks = added + s.tracks,
                        queueIds = added.map { it.id } + s.queueIds,
                        lyricsMap = s.lyricsMap + newLyrics
                    )
                }
                persist()
                withContext(Dispatchers.Main) {
                    showToast("Đã nhập ${added.size} tệp âm thanh.")
                    first?.let { playTrack(it) }
                }
            } else {
                showToast("Không đọc được tệp âm thanh đã chọn.")
            }
        }
    }

    fun scanDeviceLibrary() {
        viewModelScope.launch(Dispatchers.IO) {
            val scanned = repo.scanDeviceAudio()
            if (scanned.isEmpty()) {
                showToast("Không tìm thấy tệp nhạc trong bộ nhớ máy.")
                return@launch
            }
            val existingUrls = _state.value.tracks.map { it.sourceUrl }.toSet()
            val fresh = scanned.filterNot { existingUrls.contains(it.sourceUrl) }
            if (fresh.isEmpty()) {
                showToast("Thư viện đã đồng bộ toàn bộ ${scanned.size} bài trên máy.")
            } else {
                _state.update { s ->
                    s.copy(tracks = fresh + s.tracks, queueIds = s.queueIds + fresh.map { it.id })
                }
                persist()
                showToast("Đã quét thêm ${fresh.size} bài hát từ điện thoại!")
            }
        }
    }

    // ─── Online Sources: Google Drive / Telegram / URL ───
    fun inspectUrl(rawUrl: String) {
        _state.update { it.copy(isInspecting = true, inspectOutcome = null) }
        viewModelScope.launch {
            val res = CloudStreamers.inspectAnyUrl(rawUrl, _state.value.settings)
            _state.update { it.copy(isInspecting = false, inspectOutcome = res) }
        }
    }

    fun addTracksToLibrary(newTracks: List<Track>, autoPlayFirst: Boolean = true) {
        if (newTracks.isEmpty()) return
        _state.update { s ->
            val existing = s.tracks.map { it.sourceUrl }.toSet()
            val unique = newTracks.filterNot { it.sourceUrl.isNotBlank() && existing.contains(it.sourceUrl) }
            s.copy(
                tracks = unique + s.tracks,
                queueIds = unique.map { it.id } + s.queueIds,
                inspectOutcome = null
            )
        }
        persist()
        showToast("Đã thêm ${newTracks.size} bản nhạc vào thư viện!")
        if (autoPlayFirst) playTrack(newTracks.first())
    }

    fun syncTelegramBot() {
        _state.update { it.copy(isSyncingTg = true) }
        viewModelScope.launch {
            val res = CloudStreamers.syncTelegramBot(_state.value.settings)
            res.onSuccess { list ->
                _state.update { it.copy(isSyncingTg = false, tgInbox = list) }
                if (list.isEmpty()) showToast("Chưa có bài mới. Hãy forward tệp .flac/.mp3 vào Bot rồi thử lại!")
                else showToast("Tìm thấy ${list.size} bài hát từ Telegram Bot!")
            }.onFailure { err ->
                _state.update { it.copy(isSyncingTg = false) }
                showToast(err.message ?: "Lỗi đồng bộ Telegram Bot.")
            }
        }
    }

    fun testTelegramBot(token: String, baseUrl: String) {
        viewModelScope.launch {
            val t = token.ifBlank { _state.value.settings.telegramBotToken }
            val b = baseUrl.ifBlank { _state.value.settings.telegramApiBase }
            val res = CloudStreamers.testTelegramBot(t, b)
            res.onSuccess { user -> showToast("Kết nối thành công tới @$user!") }
                .onFailure { err -> showToast(err.message ?: "Kết nối thất bại.") }
        }
    }

    fun saveSettings(tgToken: String, tgBase: String, gdKey: String) {
        _state.update { s ->
            s.copy(
                settings = AppSettings(
                    telegramBotToken = tgToken.trim(),
                    telegramApiBase = tgBase.trim().ifEmpty { "https://api.telegram.org" },
                    gdriveApiKey = gdKey.trim()
                )
            )
        }
        persist()
        showToast("Đã lưu cấu hình kết nối.")
    }

    // ─── EQ & DSP ───
    private fun syncEqUi() {
        _state.update {
            it.copy(
                eqEnabled = fx.enabled,
                eqPreset = fx.presetKey,
                eqBands = fx.bands,
                eqMinMb = fx.minMb,
                eqMaxMb = fx.maxMb,
                bassStrength = fx.bassStrength,
                loudnessMb = fx.loudnessMb
            )
        }
    }

    fun setEqEnabled(on: Boolean) { fx.setEqEnabled(on); syncEqUi() }
    fun setEqBand(idx: Int, mb: Int) { fx.setBandLevel(idx, mb); syncEqUi() }
    fun applyEqPreset(key: String) { fx.applyPreset(key); syncEqUi() }
    fun setBass(strength: Int) { fx.setBass(strength); syncEqUi() }
    fun setLoudness(mb: Int) { fx.setLoudness(mb); syncEqUi() }

    // ─── Sleep Timer ───
    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepRemainingMin = 0) }
            showToast("Đã tắt hẹn giờ ngủ.")
            return
        }
        _state.update { it.copy(sleepRemainingMin = minutes) }
        showToast("Sẽ tạm dừng phát sau $minutes phút.")
        sleepJob = viewModelScope.launch {
            var left = minutes
            while (left > 0 && isActive) {
                delay(60_000L)
                left--
                _state.update { it.copy(sleepRemainingMin = left) }
            }
            if (left == 0) {
                controller?.pause()
                showToast("Đã tự động tạm dừng theo hẹn giờ.")
            }
        }
    }

    fun hasAudioPermission(): Boolean {
        val ctx = getApplication<Application>()
        val perm = if (android.os.Build.VERSION.SDK_INT >= 33) {
            android.Manifest.permission.READ_MEDIA_AUDIO
        } else {
            android.Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(ctx, perm) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    override fun onCleared() {
        progressJob?.cancel()
        sleepJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
