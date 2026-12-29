package com.sonora.hifi.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sonora.hifi.R
import com.sonora.hifi.data.SourceType
import com.sonora.hifi.data.Track
import com.sonora.hifi.data.formatTimeMs
import com.sonora.hifi.ui.theme.*
import kotlin.math.sin

fun coverResToDrawable(name: String): Int = when (name) {
    "cover_midnight_tube" -> R.drawable.cover_midnight_tube
    "cover_rain_window" -> R.drawable.cover_rain_window
    "cover_dusk_horizon" -> R.drawable.cover_dusk_horizon
    else -> R.drawable.cover_master_tape
}

@Composable
fun CoverArtwork(
    coverRes: String,
    coverUri: String = "",
    size: Dp,
    corner: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(corner)
    if (coverUri.isNotBlank()) {
        AsyncImage(
            model = coverUri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(ObsidianCardHigh)
        )
    } else {
        Image(
            painter = painterResource(id = coverResToDrawable(coverRes)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(ObsidianCardHigh)
        )
    }
}

@Composable
fun SpecBadge(text: String, lossless: Boolean = false) {
    val bg = if (lossless) Champagne.copy(alpha = 0.13f) else Color(0x14F2EFE9)
    val fg = if (lossless) Champagne else Pewter
    val border = if (lossless) Champagne.copy(alpha = 0.30f) else Hairline
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(4.dp))
            .border(BorderStroke(0.75.dp, border), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = 9.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun SourceLabelDot(sourceType: SourceType, label: String) {
    val dot = when (sourceType) {
        SourceType.DEMO -> Champagne
        SourceType.GDRIVE -> DriveGreen
        SourceType.TELEGRAM -> TelegramBlue
        SourceType.LOCAL -> Color(0xFFC59F75)
        SourceType.URL -> Pewter
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dot)
        )
        Text(text = label, fontSize = 11.sp, color = Ash, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun TrackRowItem(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
    onMore: () -> Unit
) {
    val rowBg = if (isCurrent) Champagne.copy(alpha = 0.08f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            CoverArtwork(track.coverRes, track.coverUri, size = 48.dp, corner = 7.dp)
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0x990B0B0D)),
                    contentAlignment = Alignment.Center
                ) {
                    MiniEqBars(active = isPlaying)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (isCurrent) Champagne else Alabaster,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = track.artist,
                    fontSize = 12.sp,
                    color = Pewter,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text("·", color = Ash, fontSize = 11.sp)
                Text(
                    text = formatTimeMs(track.durationMs),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Ash
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpecBadge(track.specBadge(), track.lossless)
                SourceLabelDot(track.sourceType, track.sourceLabel)
            }
        }
        IconButton(onClick = onFavorite, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = if (track.favorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = "Yêu thích",
                tint = if (track.favorite) Champagne else Ash,
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(onClick = onMore, modifier = Modifier.size(34.dp)) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "Tùy chọn",
                tint = Ash,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
fun MiniEqBars(active: Boolean) {
    val inf = rememberInfiniteTransition(label = "eq")
    val p1 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val p2 by inf.animateFloat(1f, 0.3f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "b2")
    val p3 by inf.animateFloat(0.4f, 0.95f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "b3")
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(14.dp)) {
        listOf(if (active) p1 else 0.35f, if (active) p2 else 0.55f, if (active) p3 else 0.3f).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Champagne)
            )
        }
    }
}

@Composable
fun MiniPlayerDock(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    onOpenFull: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        color = Color(0xF5131317),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, HairlineStrong),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clickable(onClick = onOpenFull)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArtwork(track.coverRes, track.coverUri, size = 44.dp, corner = 7.dp)
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = track.title,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Alabaster,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        SpecBadge(track.specBadge(), track.lossless)
                    }
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = track.artist,
                        fontSize = 11.5.sp,
                        color = Pewter,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onPlayPause, modifier = Modifier.size(40.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Alabaster),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Phát / Tạm dừng",
                            tint = ObsidianVoid,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Bài tiếp",
                        tint = Alabaster,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            // Hairline amber progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color(0x18F2EFE9))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(Champagne)
                )
            }
        }
    }
}

@Composable
fun AnimatedSpectrumCanvas(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "spec")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )

    Canvas(modifier = modifier) {
        val bars = 36
        val gap = 4.dp.toPx()
        val barW = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(2f)
        val mid = bars / 2f

        for (i in 0 until bars) {
            val bell = 1f - ((i - mid) / mid) * ((i - mid) / mid) * 0.65f
            val wave = if (isPlaying) {
                0.28f + 0.52f * kotlin.math.abs(sin(phase * 1.6f + i * 0.42f)) *
                    (0.6f + 0.4f * kotlin.math.abs(sin(phase * 0.7f + i * 0.19f)))
            } else {
                0.08f + 0.05f * kotlin.math.abs(sin(i * 0.6f))
            }
            val bh = (size.height * wave * bell).coerceAtLeast(3.dp.toPx())
            val x = i * (barW + gap)
            val y = size.height - bh
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(ChampagneHover, Champagne.copy(alpha = 0.5f), Champagne.copy(alpha = 0.15f)),
                    startY = y,
                    endY = size.height
                ),
                topLeft = Offset(x, y),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            // Peak cap
            drawRect(
                color = Alabaster.copy(alpha = if (isPlaying) 0.65f else 0.2f),
                topLeft = Offset(x, (y - 3.dp.toPx()).coerceAtLeast(0f)),
                size = Size(barW, 1.5.dp.toPx())
            )
        }
    }
}
