package com.sonora.hifi.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.hifi.data.*
import com.sonora.hifi.ui.NavTab
import com.sonora.hifi.ui.SonoraUiState
import com.sonora.hifi.ui.SonoraViewModel
import com.sonora.hifi.ui.components.CoverArtwork
import com.sonora.hifi.ui.components.SpecBadge
import com.sonora.hifi.ui.components.TrackRowItem
import com.sonora.hifi.ui.theme.*

@Composable
fun HomeScreen(
    state: SonoraUiState,
    vm: SonoraViewModel,
    onPickFiles: () -> Unit,
    onOpenMore: (Track, String?) -> Unit
) {
    val featured = state.currentTrack ?: state.tracks.firstOrNull()
    val losslessCount = state.tracks.count { it.lossless }
    var quickUrl by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, Champagne, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Champagne))
                    }
                    Column {
                        Text("SONORA", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp, color = Alabaster)
                        Text("HI-FI ARCHIVE", fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp, color = Ash)
                    }
                }
                FilledTonalButton(
                    onClick = onPickFiles,
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = ObsidianCardHigh, contentColor = Alabaster),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Thêm tệp", fontSize = 12.sp)
                }
            }
        }

        // Featured Hero Banner
        if (featured != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF231D16), ObsidianCard, ObsidianVoid)
                            )
                        )
                        .border(0.8.dp, Hairline, RoundedCornerShape(18.dp))
                        .clickable { vm.openNowPlaying(true) }
                        .padding(18.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CoverArtwork(featured.coverRes, featured.coverUri, size = 104.dp, corner = 12.dp)
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (state.isPlaying) "ĐANG PHÁT · MASTER" else "BẢN THU TIÊU ĐIỂM",
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.4.sp,
                                    color = Champagne
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(featured.title, style = MaterialTheme.typography.headlineMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(3.dp))
                                Text(featured.artist, fontSize = 13.sp, color = Pewter, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(8.dp))
                                SpecBadge(featured.specBadge(), featured.lossless)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "${featured.specFull()}  ·  $losslessCount bản Lossless",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Ash,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { vm.playTrack(featured, state.tracks) },
                                colors = ButtonDefaults.buttonColors(containerColor = Alabaster, contentColor = ObsidianVoid),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Phát ngay", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            OutlinedButton(
                                onClick = { vm.openNowPlaying(true, subTab = 2) },
                                border = BorderStroke(0.8.dp, HairlineStrong),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = Champagne, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Chỉnh EQ", fontSize = 13.sp, color = Alabaster)
                            }
                        }
                    }
                }
            }
        }

        // Quick Add Online Link Card
        item {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.8.dp, Hairline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = Champagne, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextFieldRow(
                        value = quickUrl,
                        onValueChange = { quickUrl = it },
                        placeholder = "Dán link Drive / Telegram / .flac…",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            if (quickUrl.isNotBlank()) {
                                vm.inspectUrl(quickUrl.trim())
                                vm.setTab(NavTab.SOURCES)
                            } else {
                                vm.setTab(NavTab.SOURCES)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Champagne, contentColor = ObsidianVoid),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Thêm", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Playlist Carousel
        if (state.playlists.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Playlist tuyển chọn", style = MaterialTheme.typography.headlineMedium, fontSize = 20.sp)
                    TextButton(onClick = { vm.setTab(NavTab.PLAYLISTS) }) {
                        Text("Xem tất cả →", color = Champagne, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.playlists, key = { it.id }) { pl ->
                        Surface(
                            color = ObsidianCard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.8.dp, Hairline),
                            modifier = Modifier.width(156.dp).clickable { vm.openPlaylist(pl.id) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                CoverArtwork(pl.coverRes, size = 136.dp, corner = 10.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(pl.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Alabaster, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pl.trackIds.size} bài hát", fontSize = 11.5.sp, color = Ash)
                            }
                        }
                    }
                }
            }
        }

        // Recent tracks header
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Thư viện gần đây", style = MaterialTheme.typography.headlineMedium, fontSize = 20.sp)
                TextButton(onClick = { vm.setTab(NavTab.LIBRARY) }) {
                    Text("Tất cả →", color = Pewter, fontSize = 12.sp)
                }
            }
        }

        items(state.tracks.take(10), key = { it.id }) { track ->
            TrackRowItem(
                track = track,
                isCurrent = track.id == state.currentTrackId,
                isPlaying = state.isPlaying,
                onClick = { vm.playTrack(track, state.tracks) },
                onFavorite = { vm.toggleFavorite(track.id) },
                onMore = { onOpenMore(track, null) }
            )
        }
    }
}

@Composable
fun LibraryScreen(
    state: SonoraUiState,
    vm: SonoraViewModel,
    onPickFiles: () -> Unit,
    onScanDevice: () -> Unit,
    onOpenMore: (Track, String?) -> Unit
) {
    val filtered = remember(state.tracks, state.searchQuery, state.formatFilter, state.sourceFilter) {
        val q = state.searchQuery.trim().lowercase()
        state.tracks.filter { t ->
            val fmtOk = when (state.formatFilter) {
                "all" -> true
                "lossless" -> t.lossless
                "fav" -> t.favorite
                else -> t.format.equals(state.formatFilter, ignoreCase = true)
            }
            val srcOk = when (state.sourceFilter) {
                "all" -> true
                else -> t.sourceType.name.equals(state.sourceFilter, ignoreCase = true)
            }
            val qOk = q.isEmpty() || "${t.title} ${t.artist} ${t.album} ${t.format}".lowercase().contains(q)
            fmtOk && srcOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Thư viện nhạc", style = MaterialTheme.typography.headlineLarge)
                    Text("${filtered.size} / ${state.tracks.size} bản thu", fontSize = 12.5.sp, color = Pewter)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onScanDevice) {
                        Icon(Icons.Rounded.PhoneAndroid, contentDescription = "Quét máy", tint = Champagne)
                    }
                    IconButton(onClick = onPickFiles) {
                        Icon(Icons.Rounded.Add, contentDescription = "Thêm tệp", tint = Alabaster)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { vm.setSearch(it) },
                placeholder = { Text("Tìm bài hát, nghệ sĩ, album…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Ash) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianCard,
                    unfocusedContainerColor = ObsidianCard,
                    focusedBorderColor = Champagne,
                    unfocusedBorderColor = Hairline
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                listOf("all" to "Tất cả", "lossless" to "Lossless", "FLAC" to "FLAC", "WAV" to "WAV", "MP3" to "MP3", "fav" to "Yêu thích").forEach { (k, label) ->
                    FilterChip(
                        selected = state.formatFilter == k,
                        onClick = { vm.setFormatFilter(k) },
                        label = { Text(label, fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ChampagneSoft, selectedLabelColor = Champagne)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                listOf("all" to "Mọi nguồn", "LOCAL" to "Trên máy", "GDRIVE" to "Drive", "TELEGRAM" to "Telegram", "URL" to "URL").forEach { (k, label) ->
                    FilterChip(
                        selected = state.sourceFilter == k,
                        onClick = { vm.setSourceFilter(k) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ObsidianCardHigh, selectedLabelColor = Alabaster)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    Text("Chưa có bài hát phù hợp bộ lọc.", color = Ash)
                }
            }
        } else {
            items(filtered, key = { it.id }) { track ->
                TrackRowItem(
                    track = track,
                    isCurrent = track.id == state.currentTrackId,
                    isPlaying = state.isPlaying,
                    onClick = { vm.playTrack(track, filtered) },
                    onFavorite = { vm.toggleFavorite(track.id) },
                    onMore = { onOpenMore(track, null) }
                )
            }
        }
    }
}

@Composable
fun SourcesScreen(
    state: SonoraUiState,
    vm: SonoraViewModel,
    onPickFiles: () -> Unit,
    onScanDevice: () -> Unit
) {
    var urlInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Drive & Telegram", style = MaterialTheme.typography.headlineLarge)
            Text("Stream lossless trực tiếp trên điện thoại qua OkHttp Range", fontSize = 12.5.sp, color = Pewter)
        }

        // Unified URL Inspector Card
        item {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.8.dp, Hairline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Dán liên kết trực tuyến bất kỳ", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Alabaster)
                    Text("Hỗ trợ link chia sẻ Google Drive (tệp lẻ hoặc thư mục công khai), bài đăng công khai Telegram (t.me/channel/123) hoặc URL trực tiếp .flac / .wav / .mp3.", fontSize = 12.sp, color = Pewter)
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text("https://drive.google.com/file/d/…") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { vm.inspectUrl(urlInput) },
                        enabled = !state.isInspecting && urlInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Champagne, contentColor = ObsidianVoid),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isInspecting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                            Spacer(Modifier.width(8.dp))
                            Text("Đang kiểm tra…")
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kiểm tra đường dẫn")
                        }
                    }

                    // Inspect result
                    state.inspectOutcome?.let { out ->
                        Surface(
                            color = ObsidianVoid,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.8.dp, if (out.kind == "error") StatusErr else HairlineStrong)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (out.item != null) {
                                    Text(out.item.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Alabaster)
                                    Text("${out.item.sourceLabel} · ${out.item.format} · ${formatBytes(out.item.sizeBytes)}", fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, color = Pewter)
                                }
                                if (out.message.isNotBlank()) {
                                    Text(out.message, fontSize = 12.sp, color = if (out.kind == "error") StatusErr else Pewter)
                                }
                                if (out.canAddDirectly && out.item != null) {
                                    Button(
                                        onClick = { vm.addTracksToLibrary(listOf(out.item)) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Alabaster, contentColor = ObsidianVoid)
                                    ) {
                                        Text("Thêm & Phát ngay")
                                    }
                                }
                                if (out.kind == "gdrive_folder" && out.items.isNotEmpty()) {
                                    Button(
                                        onClick = { vm.addTracksToLibrary(out.items) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Alabaster, contentColor = ObsidianVoid)
                                    ) {
                                        Text("Thêm cả ${out.items.size} bài vào thư viện")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Telegram Bot Inbox Card
        item {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.8.dp, Hairline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(TelegramBlue))
                        Text("Hộp thư nhạc Telegram Bot", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Alabaster)
                    }
                    Text(
                        "Tạo bot bằng @BotFather, dán Token vào Cài đặt rồi forward các tệp .flac / .wav / .mp3 vào bot. Bot API chuẩn hỗ trợ stream trực tiếp ≤20 MB (hoặc 2 GB nếu dùng Local Bot API).",
                        fontSize = 12.sp,
                        color = Pewter
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.syncTelegramBot() },
                            enabled = !state.isSyncingTg,
                            colors = ButtonDefaults.buttonColors(containerColor = Champagne, contentColor = ObsidianVoid)
                        ) {
                            Text(if (state.isSyncingTg) "Đang đồng bộ…" else "Đồng bộ từ Bot")
                        }
                        OutlinedButton(onClick = { vm.setTab(NavTab.SETTINGS) }, border = BorderStroke(0.8.dp, HairlineStrong)) {
                            Text("Cấu hình Token", color = Alabaster)
                        }
                    }
                    if (state.tgInbox.isNotEmpty()) {
                        HorizontalDivider(color = Hairline)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Tìm thấy ${state.tgInbox.size} tệp từ Bot", fontSize = 12.5.sp, color = Champagne)
                            TextButton(onClick = { vm.addTracksToLibrary(state.tgInbox) }) { Text("Thêm hết", color = Alabaster) }
                        }
                        state.tgInbox.forEach { itTrack ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(itTrack.title, fontSize = 13.sp, color = Alabaster, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${itTrack.format} · ${formatBytes(itTrack.sizeBytes)}${if (itTrack.overBotLimit) " · >20MB" else ""}",
                                        fontSize = 11.sp,
                                        color = if (itTrack.overBotLimit) StatusWarn else Ash
                                    )
                                }
                                TextButton(onClick = { vm.addTracksToLibrary(listOf(itTrack)) }) {
                                    Text("Thêm", color = Champagne)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Local Storage Import Card
        item {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.8.dp, Hairline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tệp lossless trên điện thoại", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Alabaster)
                    Text("Chọn tệp FLAC, WAV, ALAC, M4A, OGG, MP3 (tự đọc thông số bit-depth, tần số lấy mẫu & ảnh bìa nhúng) hoặc quét toàn bộ kho nhạc máy.", fontSize = 12.sp, color = Pewter)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onPickFiles,
                            colors = ButtonDefaults.buttonColors(containerColor = Alabaster, contentColor = ObsidianVoid)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Chọn tệp")
                        }
                        OutlinedButton(onClick = onScanDevice, border = BorderStroke(0.8.dp, HairlineStrong)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Champagne, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Quét máy", color = Alabaster)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistsScreen(
    state: SonoraUiState,
    vm: SonoraViewModel,
    onOpenMore: (Track, String?) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    val selectedPl = state.playlists.find { it.id == state.selectedPlaylistId }

    if (selectedPl != null) {
        val tracks = selectedPl.trackIds.mapNotNull { id -> state.tracks.find { it.id == id } }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                TextButton(onClick = { vm.openPlaylist(null) }) {
                    Text("← Tất cả playlist", color = Pewter)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverArtwork(selectedPl.coverRes, size = 84.dp, corner = 12.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(selectedPl.name, style = MaterialTheme.typography.headlineMedium)
                        Text(selectedPl.description.ifEmpty { "${tracks.size} bài hát" }, fontSize = 12.5.sp, color = Pewter)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { tracks.firstOrNull()?.let { vm.playTrack(it, tracks) } },
                        enabled = tracks.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = Alabaster, contentColor = ObsidianVoid)
                    ) { Text("Phát tất cả") }
                    OutlinedButton(onClick = { vm.deletePlaylist(selectedPl.id) }, border = BorderStroke(0.8.dp, StatusErr.copy(alpha = 0.5f))) {
                        Text("Xoá playlist", color = StatusErr)
                    }
                }
            }
            items(tracks, key = { it.id }) { track ->
                TrackRowItem(
                    track = track,
                    isCurrent = track.id == state.currentTrackId,
                    isPlaying = state.isPlaying,
                    onClick = { vm.playTrack(track, tracks) },
                    onFavorite = { vm.toggleFavorite(track.id) },
                    onMore = { onOpenMore(track, selectedPl.id) }
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Playlist cá nhân", style = MaterialTheme.typography.headlineLarge)
                        Text("${state.playlists.size} danh sách phát", fontSize = 12.5.sp, color = Pewter)
                    }
                    Button(
                        onClick = { showCreate = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Champagne, contentColor = ObsidianVoid)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tạo mới")
                    }
                }
            }
            items(state.playlists, key = { it.id }) { pl ->
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.8.dp, Hairline),
                    modifier = Modifier.fillMaxWidth().clickable { vm.openPlaylist(pl.id) }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CoverArtwork(pl.coverRes, size = 62.dp, corner = 9.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Alabaster)
                            Text(pl.description.ifEmpty { "${pl.trackIds.size} bài hát" }, fontSize = 12.sp, color = Pewter, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(3.dp))
                            Text("${pl.trackIds.size} bài hát", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Champagne)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Ash)
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = ObsidianCard,
            title = { Text("Tạo playlist mới", color = Alabaster) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên playlist") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Mô tả (tuỳ chọn)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { vm.createPlaylist(name, desc); showCreate = false }, colors = ButtonDefaults.buttonColors(containerColor = Champagne, contentColor = ObsidianVoid)) {
                    Text("Tạo")
                }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Huỷ", color = Pewter) } }
        )
    }
}

@Composable
fun SettingsScreen(state: SonoraUiState, vm: SonoraViewModel) {
    var tgToken by remember(state.settings.telegramBotToken) { mutableStateOf(state.settings.telegramBotToken) }
    var tgBase by remember(state.settings.telegramApiBase) { mutableStateOf(state.settings.telegramApiBase) }
    var gdKey by remember(state.settings.gdriveApiKey) { mutableStateOf(state.settings.gdriveApiKey) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Cài đặt & Kết nối", style = MaterialTheme.typography.headlineLarge)
            Text("Token chỉ được lưu cục bộ trong bộ nhớ riêng của ứng dụng", fontSize = 12.5.sp, color = Pewter)
        }
        item {
            Surface(color = ObsidianCard, shape = RoundedCornerShape(16.dp), border = BorderStroke(0.8.dp, Hairline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Telegram Bot API", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Alabaster)
                    OutlinedTextField(
                        value = tgToken,
                        onValueChange = { tgToken = it },
                        label = { Text("Bot Token (@BotFather)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tgBase,
                        onValueChange = { tgBase = it },
                        label = { Text("Base URL (Local Bot API nếu file >20MB)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { vm.testTelegramBot(tgToken, tgBase) }, border = BorderStroke(0.8.dp, HairlineStrong)) {
                        Text("Kiểm tra kết nối Bot", color = Champagne)
                    }
                    HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 4.dp))
                    Text("Google Drive API (Tuỳ chọn)", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Alabaster)
                    Text("Không cần cho link tệp lẻ công khai. Chỉ cần thêm nếu bạn muốn quét tự động cả thư mục Drive.", fontSize = 12.sp, color = Pewter)
                    OutlinedTextField(
                        value = gdKey,
                        onValueChange = { gdKey = it },
                        label = { Text("Google Drive API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { vm.saveSettings(tgToken, tgBase, gdKey) },
                        colors = ButtonDefaults.buttonColors(containerColor = Champagne, contentColor = ObsidianVoid),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Lưu cấu hình", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            Surface(color = ObsidianCard, shape = RoundedCornerShape(16.dp), border = BorderStroke(0.8.dp, Hairline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Sonora Hi-Fi Android v1.0", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Alabaster)
                    Text("Media3 ExoPlayer 1.4.1 · Hardware AudioFX Equalizer · OkHttp Range Streaming", fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, color = Pewter)
                    Text("Hỗ trợ: FLAC, WAV (16/24/32-bit PCM), ALAC, AIFF, M4A, OGG, OPUS, MP3", fontSize = 12.sp, color = Ash)
                }
            }
        }
    }
}

@Composable
private fun BasicTextFieldRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(placeholder, color = Ash, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = Alabaster, fontSize = 13.sp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
