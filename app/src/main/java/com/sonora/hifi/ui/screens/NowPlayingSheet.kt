package com.sonora.hifi.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.hifi.data.*
import com.sonora.hifi.ui.SonoraUiState
import com.sonora.hifi.ui.SonoraViewModel
import com.sonora.hifi.ui.components.AnimatedSpectrumCanvas
import com.sonora.hifi.ui.components.CoverArtwork
import com.sonora.hifi.ui.components.SpecBadge
import com.sonora.hifi.ui.components.coverResToDrawable
import com.sonora.hifi.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun NowPlayingOverlay(
    state: SonoraUiState,
    vm: SonoraViewModel
) {
    val track = state.currentTrack ?: return
    var showLyricsEditor by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        // Blurred ambient cover backdrop
        Image(
            painter = painterResource(id = coverResToDrawable(track.coverRes)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur(70.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xD80B0B0D), Color(0xCC0D0D10), Color(0xFA0B0B0D))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { vm.openNowPlaying(false) }) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Đóng", tint = Alabaster, modifier = Modifier.size(30.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("SONORA MASTER", fontSize = 10.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.6.sp, color = Champagne)
                    Text(track.sourceLabel, fontSize = 11.sp, color = Pewter)
                }
                IconButton(onClick = { vm.toggleVinylMode() }) {
                    Icon(
                        Icons.Rounded.Album,
                        contentDescription = "Chế độ đĩa than",
                        tint = if (state.vinylMode) Champagne else Pewter
                    )
                }
            }

            // Sub-navigation pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x14F2EFE9), RoundedCornerShape(10.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf("Phát nhạc", "Lời nhạc", "EQ & DSP", "Thông số").forEachIndexed { idx, label ->
                    val selected = state.npSubTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) ObsidianCardHigh else Color.Transparent)
                            .clickable { vm.setNpSubTab(idx) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal, color = if (selected) Alabaster else Pewter)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Switchable main content
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state.npSubTab) {
                    0 -> PlayerArtworkPanel(track, state)
                    1 -> LyricsPanel(state, vm) { showLyricsEditor = true }
                    2 -> EqualizerPanel(state, vm)
                    3 -> TrackInfoPanel(track)
                }
            }

            // Bottom transport controls (always accessible)
            val dur = state.durationMs.coerceAtLeast(1L)
            val sliderVal = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)

            Slider(
                value = sliderVal,
                onValueChange = { frac -> vm.seekTo((frac * dur).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = Alabaster,
                    activeTrackColor = Champagne,
                    inactiveTrackColor = Color(0x28F2EFE9)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTimeMs(state.positionMs), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Pewter)
                Text(formatTimeMs(state.durationMs), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Pewter)
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { vm.toggleShuffle() }) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = "Trộn bài", tint = if (state.shuffle) Champagne else Pewter)
                }
                IconButton(onClick = { vm.playPrev() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Bài trước", tint = Alabaster, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Alabaster)
                        .clickable { vm.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Phát / Tạm dừng",
                        tint = ObsidianVoid,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = { vm.playNext() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Bài tiếp", tint = Alabaster, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { vm.cycleRepeat() }) {
                    Icon(
                        imageVector = if (state.repeat == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Lặp lại",
                        tint = if (state.repeat != RepeatModeState.OFF) Champagne else Pewter
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Secondary tool row
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showSpeedDialog = true }) {
                    Text("${state.playbackSpeed}×", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Pewter)
                }
                IconButton(onClick = { vm.toggleFavorite(track.id) }) {
                    Icon(
                        if (track.favorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Yêu thích",
                        tint = if (track.favorite) Champagne else Pewter
                    )
                }
                TextButton(onClick = { showSleepDialog = true }) {
                    Icon(Icons.Rounded.Bedtime, contentDescription = "Hẹn giờ", tint = if (state.sleepRemainingMin > 0) Champagne else Pewter, modifier = Modifier.size(18.dp))
                    if (state.sleepRemainingMin > 0) {
                        Spacer(Modifier.width(4.dp))
                        Text("${state.sleepRemainingMin}m", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Champagne)
                    }
                }
            }
        }
    }

    if (showLyricsEditor) {
        LyricsEditorDialog(
            initial = state.lyricsMap[track.id].orEmpty(),
            onDismiss = { showLyricsEditor = false },
            onSave = {
                vm.saveLyrics(track.id, it)
                showLyricsEditor = false
            }
        )
    }
    if (showSleepDialog) {
        SleepTimerDialog(
            activeMin = state.sleepRemainingMin,
            onDismiss = { showSleepDialog = false },
            onSelect = {
                vm.setSleepTimer(it)
                showSleepDialog = false
            }
        )
    }
    if (showSpeedDialog) {
        SpeedDialog(
            current = state.playbackSpeed,
            onDismiss = { showSpeedDialog = false },
            onSelect = {
                vm.setPlaybackSpeed(it)
                showSpeedDialog = false
            }
        )
    }
}

@Composable
private fun PlayerArtworkPanel(track: Track, state: SonoraUiState) {
    val inf = rememberInfiniteTransition(label = "vinyl")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)),
        label = "angle"
    )
    val rotation = if (state.vinylMode && state.isPlaying) spin else 0f

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier.size(258.dp),
            contentAlignment = Alignment.Center
        ) {
            if (state.vinylMode) {
                Box(
                    modifier = Modifier
                        .size(246.dp)
                        .rotate(rotation)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Champagne, Color(0xFF1E1A16), Color(0xFF0E0E10), Color(0xFF1B1B1F))
                            )
                        )
                        .border(2.dp, HairlineStrong, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    CoverArtwork(track.coverRes, track.coverUri, size = 128.dp, corner = 64.dp)
                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(ObsidianVoid))
                }
            } else {
                CoverArtwork(track.coverRes, track.coverUri, size = 250.dp, corner = 16.dp)
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text(track.title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text("${track.artist} — ${track.album}", fontSize = 14.sp, color = Pewter, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (track.lossless) SpecBadge("LOSSLESS", true)
                SpecBadge(track.specBadge(), track.lossless)
                if (track.bitrate > 0) SpecBadge("${track.bitrate} kbps", false)
            }
        }

        AnimatedSpectrumCanvas(
            isPlaying = state.isPlaying,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(top = 6.dp)
        )
    }
}

@Composable
private fun LyricsPanel(state: SonoraUiState, vm: SonoraViewModel, onEdit: () -> Unit) {
    val lines = state.currentLyrics
    val listState = rememberLazyListState()
    val activeIdx = remember(state.positionMs, lines) {
        if (lines.isEmpty() || lines[0].timeMs == null) -1
        else lines.indexOfLast { (it.timeMs ?: Long.MAX_VALUE) <= state.positionMs + 150L }
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0) listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("LỜI ĐỒNG BỘ · LRC", fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = Ash)
            TextButton(onClick = onEdit) {
                Text("Chỉnh sửa .lrc", fontSize = 12.sp, color = Champagne)
            }
        }
        if (lines.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Chưa có lời bài hát", color = Pewter, fontSize = 15.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onEdit) { Text("Thêm lời .lrc", color = Champagne) }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                itemsIndexed(lines) { idx, line ->
                    val isActive = idx == activeIdx
                    Text(
                        text = line.text,
                        fontFamily = FontFamily.Serif,
                        fontSize = if (isActive) 22.sp else 18.sp,
                        lineHeight = if (isActive) 30.sp else 26.sp,
                        color = if (isActive) Alabaster else if (idx < activeIdx) Pewter.copy(alpha = 0.65f) else Ash,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = line.timeMs != null) { line.timeMs?.let { vm.seekTo(it) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualizerPanel(state: SonoraUiState, vm: SonoraViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Equalizer phần cứng", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Alabaster)
            Switch(
                checked = state.eqEnabled,
                onCheckedChange = { vm.setEqEnabled(it) },
                colors = SwitchDefaults.colors(checkedThumbColor = Champagne, checkedTrackColor = ChampagneSoft)
            )
        }

        // Preset horizontal chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EqPresetCatalog.presets.forEach { preset ->
                val selected = state.eqPreset == preset.key
                FilterChip(
                    selected = selected,
                    onClick = { vm.applyEqPreset(preset.key) },
                    label = { Text(preset.label, fontSize = 11.5.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChampagneSoft,
                        selectedLabelColor = Champagne
                    )
                )
            }
        }

        // Band sliders
        Surface(
            color = ObsidianCard.copy(alpha = 0.85f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.8.dp, Hairline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.eqBands.forEach { band ->
                    val db = band.levelMb / 100f
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${band.centerFreqLabel}Hz", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Pewter, modifier = Modifier.width(54.dp))
                        Slider(
                            value = band.levelMb.toFloat(),
                            onValueChange = { vm.setEqBand(band.index, it.roundToInt()) },
                            valueRange = state.eqMinMb.toFloat()..state.eqMaxMb.toFloat(),
                            enabled = state.eqEnabled,
                            colors = SliderDefaults.colors(thumbColor = Champagne, activeTrackColor = Champagne),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "%+.1f".format(db),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Alabaster,
                            modifier = Modifier.width(42.dp)
                        )
                    }
                }
            }
        }

        // Bass Boost & Loudness
        Surface(
            color = ObsidianCard.copy(alpha = 0.85f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.8.dp, Hairline)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Bass Boost", fontSize = 13.sp, color = Alabaster)
                    Text("${state.bassStrength / 10}%", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = Champagne)
                }
                Slider(
                    value = state.bassStrength.toFloat(),
                    onValueChange = { vm.setBass(it.roundToInt()) },
                    valueRange = 0f..1000f,
                    enabled = state.eqEnabled,
                    colors = SliderDefaults.colors(thumbColor = Alabaster, activeTrackColor = Champagne)
                )
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Loudness Enhancer", fontSize = 13.sp, color = Alabaster)
                    Text("+${String.format("%.1f", state.loudnessMb / 100f)} dB", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = Champagne)
                }
                Slider(
                    value = state.loudnessMb.toFloat(),
                    onValueChange = { vm.setLoudness(it.roundToInt()) },
                    valueRange = 0f..1200f,
                    enabled = state.eqEnabled,
                    colors = SliderDefaults.colors(thumbColor = Alabaster, activeTrackColor = Champagne)
                )
            }
        }
    }
}

@Composable
private fun TrackInfoPanel(track: Track) {
    Surface(
        color = ObsidianCard.copy(alpha = 0.85f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, Hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("THÔNG SỐ KỸ THUẬT & SIGNAL PATH", fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = Champagne)
            val rows = listOf(
                "Định dạng" to "${track.format}${if (track.lossless) " (Lossless)" else ""}",
                "Codec" to track.codec,
                "Độ sâu bit" to if (track.bitDepth > 0) "${track.bitDepth}-bit" else "—",
                "Tần số lấy mẫu" to if (track.sampleRate > 0) "${track.sampleRate / 1000.0} kHz" else "—",
                "Bitrate" to if (track.bitrate > 0) "${track.bitrate} kbps" else "—",
                "Kênh âm thanh" to if (track.channels == 1) "Mono" else "Stereo (2.0)",
                "Dung lượng" to formatBytes(track.sizeBytes),
                "Thời lượng" to formatTimeMs(track.durationMs),
                "Nguồn phát" to track.sourceLabel,
                "Tên tệp" to track.fileName.ifEmpty { "—" }
            )
            rows.forEach { (k, v) ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(k, fontSize = 12.5.sp, color = Ash)
                    Spacer(Modifier.width(12.dp))
                    Text(v, fontSize = 12.5.sp, fontFamily = FontFamily.Monospace, color = Alabaster, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                HorizontalDivider(color = Hairline)
            }
            Text(
                "Media3 ExoPlayer → OkHttp Range Stream → AudioFX DSP → Output",
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = Champagne.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun LyricsEditorDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Chỉnh sửa lời .lrc", color = Alabaster) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("[00:12.00]Dòng lời bài hát…") },
                modifier = Modifier.fillMaxWidth().height(220.dp)
            )
        },
        confirmButton = {
            Button(onClick = { onSave(text) }, colors = ButtonDefaults.buttonColors(containerColor = Champagne, contentColor = ObsidianVoid)) {
                Text("Lưu")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ", color = Pewter) } }
    )
}

@Composable
private fun SleepTimerDialog(activeMin: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Hẹn giờ tắt nhạc", color = Alabaster) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeMin > 0) Text("Còn lại $activeMin phút", color = Champagne, fontSize = 13.sp)
                listOf(10, 15, 30, 45, 60).forEach { m ->
                    OutlinedButton(onClick = { onSelect(m) }, modifier = Modifier.fillMaxWidth()) {
                        Text("$m phút", color = Alabaster)
                    }
                }
                if (activeMin > 0) {
                    TextButton(onClick = { onSelect(0) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Tắt hẹn giờ", color = StatusErr)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng", color = Pewter) } }
    )
}

@Composable
private fun SpeedDialog(current: Float, onDismiss: () -> Unit, onSelect: (Float) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Tốc độ phát", color = Alabaster) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                    TextButton(onClick = { onSelect(sp) }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "${sp}×",
                            fontFamily = FontFamily.Monospace,
                            color = if (current == sp) Champagne else Alabaster,
                            fontWeight = if (current == sp) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng", color = Pewter) } }
    )
}
