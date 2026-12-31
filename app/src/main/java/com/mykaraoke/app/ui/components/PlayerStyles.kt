package com.mykaraoke.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mykaraoke.app.R
import com.mykaraoke.app.data.sources.UnifiedTrack
import com.mykaraoke.app.ui.RepeatMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.sin

enum class PlayerStyle(val key: String, val label: String, val subtitle: String) {
    CLASSIC("classic", "Classic", "Clean myKaraoke Studio"),
    MATERIAL3("material3", "Expressive", "Bold rounded pill controls"),
    APPLE_MUSIC("apple_music", "Glow Stage", "Ambient glow & centered art"),
    SOUNDCLOUD("soundcloud", "Waveform", "Interactive draggable bars");

    companion object {
        fun fromKey(key: String?): PlayerStyle =
            entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

private object LightweightBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(24) {}
    fun get(url: String): Bitmap? = cache.get(url)
    fun put(url: String, bmp: Bitmap) {
        cache.put(url, bmp)
    }
}

@Composable
fun TrackArtworkBox(
    artworkUrl: String,
    isPlaying: Boolean,
    cornerRadius: Dp = 20.dp,
    spinWhenPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(artworkUrl) {
        mutableStateOf(if (artworkUrl.isNotBlank()) LightweightBitmapCache.get(artworkUrl) else null)
    }

    LaunchedEffect(artworkUrl) {
        if (artworkUrl.isBlank() || bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(artworkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    instanceFollowRedirects = true
                }
                conn.inputStream.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
        }
        if (loaded != null) {
            LightweightBitmapCache.put(artworkUrl, loaded)
            bitmap = loaded
        }
    }

    val spinDeg = if (spinWhenPlaying && isPlaying) {
        val inf = rememberInfiniteTransition(label = "art_spin")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = AnimationRepeatMode.Restart
            ),
            label = "spin_deg"
        ).value
    } else 0f

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        MyKaraokeColors.CardElevated,
                        Color(0xFF14242B),
                        Color(0xFF1B142B)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Track artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .rotate(spinDeg)
            )
        } else {
            // Crisp myKaraoke fallback disc with brand logo
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(16.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = "myKaraoke logo",
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .rotate(spinDeg)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "myKaraoke",
                    color = MyKaraokeColors.NeonGreen.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
        }
    }
}

data class NowPlayingCallbacks(
    val onTogglePlayPause: () -> Unit,
    val onSkipNext: () -> Unit,
    val onSkipPrevious: () -> Unit,
    val onSeekTo: (Long) -> Unit,
    val onToggleFavorite: () -> Unit,
    val onToggleShuffle: () -> Unit,
    val onCycleRepeat: () -> Unit,
    val onOpenLyrics: () -> Unit,
    val onOpenMixer: () -> Unit,
    val onOpenQueue: () -> Unit,
    val onCycleStyle: () -> Unit
)

@Composable
fun PremiumNowPlayingStage(
    style: PlayerStyle,
    track: UnifiedTrack?,
    isPlaying: Boolean,
    isResolving: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    vocalCutEnabled: Boolean,
    spatial8dEnabled: Boolean,
    callbacks: NowPlayingCallbacks,
    modifier: Modifier = Modifier
) {
    when (style) {
        PlayerStyle.CLASSIC -> ClassicNowPlayingView(
            track, isPlaying, isResolving, positionMs, durationMs,
            shuffleEnabled, repeatMode, vocalCutEnabled, spatial8dEnabled, callbacks, modifier
        )
        PlayerStyle.MATERIAL3 -> Material3NowPlayingView(
            track, isPlaying, isResolving, positionMs, durationMs,
            shuffleEnabled, repeatMode, vocalCutEnabled, spatial8dEnabled, callbacks, modifier
        )
        PlayerStyle.APPLE_MUSIC -> AppleMusicNowPlayingView(
            track, isPlaying, isResolving, positionMs, durationMs,
            shuffleEnabled, repeatMode, vocalCutEnabled, spatial8dEnabled, callbacks, modifier
        )
        PlayerStyle.SOUNDCLOUD -> SoundCloudNowPlayingView(
            track, isPlaying, isResolving, positionMs, durationMs,
            shuffleEnabled, repeatMode, vocalCutEnabled, spatial8dEnabled, callbacks, modifier
        )
    }
}

@Composable
private fun ClassicNowPlayingView(
    track: UnifiedTrack?,
    isPlaying: Boolean,
    isResolving: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    vocalCutEnabled: Boolean,
    spatial8dEnabled: Boolean,
    cb: NowPlayingCallbacks,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MyKaraokeColors.CardDark,
            border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StyleBadgeRow(PlayerStyle.CLASSIC, track, vocalCutEnabled, spatial8dEnabled, cb.onCycleStyle)
                Spacer(Modifier.height(14.dp))
                TrackArtworkBox(
                    artworkUrl = track?.artworkUrl.orEmpty(),
                    isPlaying = isPlaying,
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .aspectRatio(1f)
                )
                Spacer(Modifier.height(16.dp))
                TrackTitleArtistRow(track, cb.onToggleFavorite)
                Spacer(Modifier.height(12.dp))
                StandardSeekSlider(positionMs, durationMs, MyKaraokeColors.NeonGreen, cb.onSeekTo)
                Spacer(Modifier.height(10.dp))
                TransportControlsRow(
                    isPlaying = isPlaying,
                    isResolving = isResolving,
                    hasTrack = track != null,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    playBg = MyKaraokeColors.NeonGreen,
                    playTint = MyKaraokeColors.BgDark,
                    playShape = CircleShape,
                    playWidth = 60.dp,
                    cb = cb
                )
                Spacer(Modifier.height(12.dp))
                QuickActionPills(cb)
            }
        }
    }
}

@Composable
private fun Material3NowPlayingView(
    track: UnifiedTrack?,
    isPlaying: Boolean,
    isResolving: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    vocalCutEnabled: Boolean,
    spatial8dEnabled: Boolean,
    cb: NowPlayingCallbacks,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = Color(0xFF171824),
            border = BorderStroke(1.dp, MyKaraokeColors.NeonCyan.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StyleBadgeRow(PlayerStyle.MATERIAL3, track, vocalCutEnabled, spatial8dEnabled, cb.onCycleStyle)
                Spacer(Modifier.height(14.dp))
                TrackArtworkBox(
                    artworkUrl = track?.artworkUrl.orEmpty(),
                    isPlaying = isPlaying,
                    cornerRadius = 32.dp,
                    spinWhenPlaying = false,
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .aspectRatio(1f)
                )
                Spacer(Modifier.height(16.dp))
                TrackTitleArtistRow(track, cb.onToggleFavorite)
                Spacer(Modifier.height(12.dp))
                StandardSeekSlider(positionMs, durationMs, MyKaraokeColors.NeonCyan, cb.onSeekTo)
                Spacer(Modifier.height(12.dp))
                // Expressive wide pill Play/Pause button
                TransportControlsRow(
                    isPlaying = isPlaying,
                    isResolving = isResolving,
                    hasTrack = track != null,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    playBg = MyKaraokeColors.NeonCyan,
                    playTint = MyKaraokeColors.BgDark,
                    playShape = RoundedCornerShape(28.dp),
                    playWidth = 86.dp,
                    cb = cb
                )
                Spacer(Modifier.height(14.dp))
                QuickActionPills(cb, accent = MyKaraokeColors.NeonCyan)
            }
        }
    }
}

@Composable
private fun AppleMusicNowPlayingView(
    track: UnifiedTrack?,
    isPlaying: Boolean,
    isResolving: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    vocalCutEnabled: Boolean,
    spatial8dEnabled: Boolean,
    cb: NowPlayingCallbacks,
    modifier: Modifier
) {
    val glowBrush = Brush.verticalGradient(
        listOf(
            Color(0xFF28173F),
            Color(0xFF142230),
            MyKaraokeColors.BgDark
        )
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(28.dp))
            .background(glowBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StyleBadgeRow(PlayerStyle.APPLE_MUSIC, track, vocalCutEnabled, spatial8dEnabled, cb.onCycleStyle)
        Spacer(Modifier.height(18.dp))
        TrackArtworkBox(
            artworkUrl = track?.artworkUrl.orEmpty(),
            isPlaying = isPlaying,
            cornerRadius = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .aspectRatio(1f)
        )
        Spacer(Modifier.height(20.dp))
        TrackTitleArtistRow(track, cb.onToggleFavorite, centered = true)
        Spacer(Modifier.height(16.dp))
        StandardSeekSlider(positionMs, durationMs, Color.White, cb.onSeekTo)
        Spacer(Modifier.height(12.dp))
        TransportControlsRow(
            isPlaying = isPlaying,
            isResolving = isResolving,
            hasTrack = track != null,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            playBg = Color.White,
            playTint = MyKaraokeColors.BgDark,
            playShape = CircleShape,
            playWidth = 66.dp,
            cb = cb
        )
        Spacer(Modifier.height(16.dp))
        QuickActionPills(cb, accent = MyKaraokeColors.AccentPink)
    }
}

@Composable
private fun SoundCloudNowPlayingView(
    track: UnifiedTrack?,
    isPlaying: Boolean,
    isResolving: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    vocalCutEnabled: Boolean,
    spatial8dEnabled: Boolean,
    cb: NowPlayingCallbacks,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF14131A),
            border = BorderStroke(1.dp, MyKaraokeColors.AccentPink.copy(alpha = 0.3f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StyleBadgeRow(PlayerStyle.SOUNDCLOUD, track, vocalCutEnabled, spatial8dEnabled, cb.onCycleStyle)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackArtworkBox(
                        artworkUrl = track?.artworkUrl.orEmpty(),
                        isPlaying = isPlaying,
                        cornerRadius = 14.dp,
                        spinWhenPlaying = false,
                        modifier = Modifier.size(96.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track?.title ?: "Nothing playing",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF281822)
                        ) {
                            Text(
                                text = track?.artist ?: "Pick a song from Home or Search",
                                color = MyKaraokeColors.AccentPink,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    IconButton(onClick = cb.onToggleFavorite, enabled = track != null) {
                        Icon(
                            painter = painterResource(
                                if (track?.isFavorite == true) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
                            ),
                            contentDescription = "Favorite",
                            tint = if (track?.isFavorite == true) MyKaraokeColors.AccentPink else MyKaraokeColors.IcGrey,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Interactive draggable Waveform Seekbar
                InteractiveWaveformSeekbar(
                    seedKey = track?.id ?: "mykaraoke_default",
                    positionMs = positionMs,
                    durationMs = durationMs,
                    onSeekTo = cb.onSeekTo
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDurationMs(positionMs), color = MyKaraokeColors.AccentPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("Drag waveform to seek", color = MyKaraokeColors.ChipTextUnselected, fontSize = 10.sp)
                    Text(formatDurationMs(durationMs), color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
                }

                TransportControlsRow(
                    isPlaying = isPlaying,
                    isResolving = isResolving,
                    hasTrack = track != null,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    playBg = MyKaraokeColors.AccentPink,
                    playTint = Color.White,
                    playShape = RoundedCornerShape(16.dp),
                    playWidth = 68.dp,
                    cb = cb
                )

                QuickActionPills(cb, accent = MyKaraokeColors.AccentPink)
            }
        }
    }
}

@Composable
private fun InteractiveWaveformSeekbar(
    seedKey: String,
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit
) {
    val barCount = 46
    val bars = remember(seedKey) {
        val h = seedKey.hashCode()
        List(barCount) { i ->
            val v = abs(sin((i * 0.43) + (h % 17) * 0.37))
            (0.22f + (v.toFloat() * 0.78f)).coerceIn(0.2f, 1f)
        }
    }
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E0E14))
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    if (durationMs > 0L && size.width > 0) {
                        val frac = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeekTo((frac * durationMs).toLong())
                    }
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (durationMs > 0L && size.width > 0) {
                        val frac = (change.position.x / size.width).coerceIn(0f, 1f)
                        onSeekTo((frac * durationMs).toLong())
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val totalW = size.width
            val totalH = size.height
            val slotW = totalW / barCount
            val barW = (slotW * 0.58f).coerceAtLeast(3f)
            val activeCount = (progress * barCount).toInt()
            val playedBrush = Brush.verticalGradient(
                listOf(MyKaraokeColors.AccentPink, MyKaraokeColors.NeonGreen)
            )
            bars.forEachIndexed { idx, amp ->
                val barH = totalH * amp
                val x = idx * slotW + (slotW - barW) / 2f
                val y = (totalH - barH) / 2f
                if (idx <= activeCount && progress > 0f) {
                    drawRoundRect(
                        brush = playedBrush,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                } else {
                    drawRoundRect(
                        color = Color(0xFF333344),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
            if (progress > 0f) {
                val cursorX = (progress * totalW).coerceIn(0f, totalW)
                drawLine(
                    color = Color.White,
                    start = Offset(cursorX, 0f),
                    end = Offset(cursorX, totalH),
                    strokeWidth = 3f
                )
            }
        }
    }
}

@Composable
private fun StyleBadgeRow(
    style: PlayerStyle,
    track: UnifiedTrack?,
    vocalCutEnabled: Boolean,
    spatial8dEnabled: Boolean,
    onCycleStyle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MyKaraokeColors.NeonGreen.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MyKaraokeColors.NeonGreen.copy(alpha = 0.4f))
            ) {
                Text(
                    text = track?.source?.badge ?: "myKaraoke",
                    color = MyKaraokeColors.NeonGreen,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            if (vocalCutEnabled) {
                Surface(shape = RoundedCornerShape(10.dp), color = MyKaraokeColors.NeonCyan.copy(alpha = 0.16f)) {
                    Text("VOCAL CUT", color = MyKaraokeColors.NeonCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                }
            }
            if (spatial8dEnabled) {
                Surface(shape = RoundedCornerShape(10.dp), color = MyKaraokeColors.AccentPink.copy(alpha = 0.18f)) {
                    Text("8D", color = MyKaraokeColors.AccentPink, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                }
            }
        }
        Surface(
            onClick = onCycleStyle,
            shape = RoundedCornerShape(12.dp),
            color = MyKaraokeColors.ChipUnselected,
            border = BorderStroke(1.dp, MyKaraokeColors.CardBorder)
        ) {
            Text(
                text = "Style: ${style.label} ↻",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun TrackTitleArtistRow(
    track: UnifiedTrack?,
    onToggleFavorite: () -> Unit,
    centered: Boolean = false
) {
    if (centered) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = track?.title ?: "Select a song to play",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = track?.artist ?: "myKaraoke Player",
                color = MyKaraokeColors.ChipTextUnselected,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track?.title ?: "Select a song to play",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track?.artist ?: "myKaraoke Player",
                    color = MyKaraokeColors.ChipTextUnselected,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleFavorite, enabled = track != null) {
                Icon(
                    painter = painterResource(
                        if (track?.isFavorite == true) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
                    ),
                    contentDescription = "Favorite",
                    tint = if (track?.isFavorite == true) MyKaraokeColors.AccentPink else MyKaraokeColors.IcGrey,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun StandardSeekSlider(
    positionMs: Long,
    durationMs: Long,
    accent: Color,
    onSeekTo: (Long) -> Unit
) {
    val maxDur = durationMs.coerceAtLeast(1L).toFloat()
    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L)).toFloat(),
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..maxDur,
            enabled = durationMs > 0L,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF343446)
            ),
            modifier = Modifier.height(24.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatDurationMs(positionMs), color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
            Text(formatDurationMs(durationMs), color = MyKaraokeColors.ChipTextUnselected, fontSize = 11.sp)
        }
    }
}

@Composable
private fun TransportControlsRow(
    isPlaying: Boolean,
    isResolving: Boolean,
    hasTrack: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    playBg: Color,
    playTint: Color,
    playShape: androidx.compose.ui.graphics.Shape,
    playWidth: Dp,
    cb: NowPlayingCallbacks
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = cb.onToggleShuffle) {
            Icon(
                painter = painterResource(R.drawable.ic_shuffle),
                contentDescription = "Shuffle",
                tint = if (shuffleEnabled) MyKaraokeColors.NeonGreen else MyKaraokeColors.IcGrey,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = cb.onSkipPrevious, enabled = hasTrack) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_previous),
                contentDescription = "Previous",
                tint = if (hasTrack) Color.White else MyKaraokeColors.IcGrey,
                modifier = Modifier.size(30.dp)
            )
        }
        Surface(
            onClick = cb.onTogglePlayPause,
            enabled = hasTrack && !isResolving,
            shape = playShape,
            color = if (hasTrack) playBg else MyKaraokeColors.CardBorder,
            modifier = Modifier
                .width(playWidth)
                .height(60.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isResolving) {
                    CircularProgressIndicator(
                        color = playTint,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(
                        painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = playTint,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
        IconButton(onClick = cb.onSkipNext, enabled = hasTrack) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_next),
                contentDescription = "Next",
                tint = if (hasTrack) Color.White else MyKaraokeColors.IcGrey,
                modifier = Modifier.size(30.dp)
            )
        }
        IconButton(onClick = cb.onCycleRepeat) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_repeat),
                    contentDescription = "Repeat",
                    tint = if (repeatMode != RepeatMode.OFF) MyKaraokeColors.NeonGreen else MyKaraokeColors.IcGrey,
                    modifier = Modifier.size(20.dp)
                )
                if (repeatMode == RepeatMode.ONE) {
                    Text("1", color = MyKaraokeColors.NeonGreen, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun QuickActionPills(
    cb: NowPlayingCallbacks,
    accent: Color = MyKaraokeColors.NeonGreen
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            Triple("Lyrics", R.drawable.ic_lyrics, cb.onOpenLyrics),
            Triple("Mixer", R.drawable.ic_mixer, cb.onOpenMixer),
            Triple("Queue", R.drawable.ic_queue_music, cb.onOpenQueue)
        ).forEach { (label, iconRes, action) ->
            Surface(
                onClick = action,
                shape = RoundedCornerShape(14.dp),
                color = MyKaraokeColors.BgDarkSecondary,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
