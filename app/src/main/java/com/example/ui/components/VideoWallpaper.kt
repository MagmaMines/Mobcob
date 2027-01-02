package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.BrowserSettings
import com.example.data.HomepageWallpaper
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.Space
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/**
 * Resolves the drawable resource for built-in curated wallpapers.
 */
fun builtinWallpaperRes(wallpaperId: String): Int? = when (wallpaperId) {
    HomepageWallpaper.AURORA.id -> R.drawable.img_wp_aurora_1798475949210
    HomepageWallpaper.ALPINE.id -> R.drawable.img_wp_alpine_1798475948568
    HomepageWallpaper.OBSIDIAN.id -> R.drawable.img_wp_obsidian_1798475948323
    else -> null
}

/**
 * Builds an angled linear gradient brush from user-selected colors and angle (0..360 degrees).
 */
fun customWallpaperGradientBrush(
    startHex: Long,
    endHex: Long,
    angleDeg: Float,
    alpha: Float = 1f
): Brush {
    val rad = Math.toRadians(angleDeg.toDouble())
    val dx = cos(rad).toFloat()
    val dy = sin(rad).toFloat()
    val start = Color(startHex).copy(alpha = alpha)
    val end = Color(endHex).copy(alpha = alpha)
    return Brush.linearGradient(
        colors = listOf(start, end),
        start = Offset(if (dx >= 0f) 0f else Float.POSITIVE_INFINITY, if (dy >= 0f) 0f else Float.POSITIVE_INFINITY),
        end = Offset(if (dx >= 0f) 1000f * dx.coerceAtLeast(0.25f) else 0f, if (dy >= 0f) 1200f * dy.coerceAtLeast(0.25f) else 0f)
    )
}

/**
 * Renders the live homepage background: curated Ken-Burns wallpaper, custom gradient,
 * user-uploaded cropped image (with reliable cache busting), or muted looping auto-playing
 * cropped video via TextureView + MediaPlayer. Automatically pauses motion in Battery Saver.
 */
@Composable
fun HomepageBackgroundLayer(
    settings: BrowserSettings,
    isPrivate: Boolean,
    modifier: Modifier = Modifier,
    isBatterySaverActive: Boolean = false
) {
    val context = LocalContext.current
    val gentleZoom = if (isBatterySaverActive) {
        1.0f
    } else {
        val infinite = rememberInfiniteTransition(label = "bg_breathe")
        infinite.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.055f,
            animationSpec = infiniteRepeatable(
                animation = tween(16000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bg_zoom"
        ).value
    }

    val customFile = remember(settings.customWallpaperPath) {
        settings.customWallpaperPath
            .takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
    }
    val builtinRes = builtinWallpaperRes(settings.homepageWallpaper)
    val isCustomGradient = settings.homepageWallpaper == HomepageWallpaper.CUSTOM_GRADIENT.id
    val isCustomMediaShowing = (settings.homepageWallpaper == HomepageWallpaper.CUSTOM_VIDEO.id ||
        settings.homepageWallpaper == HomepageWallpaper.CUSTOM_IMAGE.id) && customFile != null

    Box(modifier = modifier.fillMaxSize()) {
        when {
            isPrivate -> {
                MobcobAmbientBackdrop(
                    isPrivate = true,
                    modifier = Modifier.fillMaxSize()
                ) {}
            }

            isCustomGradient -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            customWallpaperGradientBrush(
                                startHex = settings.wallpaperGradientStartHex,
                                endHex = settings.wallpaperGradientEndHex,
                                angleDeg = settings.wallpaperGradientAngle
                            )
                        )
                )
            }

            settings.homepageWallpaper == HomepageWallpaper.CUSTOM_VIDEO.id && customFile != null -> {
                VideoWallpaperView(
                    videoFile = customFile,
                    autoplay = settings.wallpaperVideoAutoplay && !isBatterySaverActive,
                    cropScale = settings.wallpaperCropScale,
                    cropOffsetX = settings.wallpaperCropOffsetX,
                    cropOffsetY = settings.wallpaperCropOffsetY,
                    modifier = Modifier.fillMaxSize()
                )
            }

            settings.homepageWallpaper == HomepageWallpaper.CUSTOM_IMAGE.id && customFile != null -> {
                val request = remember(customFile.absolutePath, customFile.lastModified()) {
                    ImageRequest.Builder(context)
                        .data(customFile)
                        .memoryCacheKey("${customFile.absolutePath}_${customFile.lastModified()}")
                        .diskCacheKey("${customFile.absolutePath}_${customFile.lastModified()}")
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = "Custom homepage wallpaper",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = settings.wallpaperCropScale
                            scaleY = settings.wallpaperCropScale
                            translationX = settings.wallpaperCropOffsetX * size.width * 0.28f
                            translationY = settings.wallpaperCropOffsetY * size.height * 0.28f
                        }
                )
            }

            builtinRes != null -> {
                val preview = if (LocalInspectionMode.current) painterResource(builtinRes) else null
                AsyncImage(
                    model = builtinRes,
                    contentDescription = "Homepage wallpaper",
                    placeholder = preview,
                    error = preview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = gentleZoom
                            scaleY = gentleZoom
                        }
                )
            }

            else -> {
                MobcobAmbientBackdrop(
                    isPrivate = false,
                    modifier = Modifier.fillMaxSize()
                ) {}
            }
        }

        // Optional custom gradient tint blended cleanly over photos, videos, or built-in wallpapers
        if (!isPrivate && settings.wallpaperGradientBlendOnMedia && (builtinRes != null || isCustomMediaShowing)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        customWallpaperGradientBrush(
                            startHex = settings.wallpaperGradientStartHex,
                            endHex = settings.wallpaperGradientEndHex,
                            angleDeg = settings.wallpaperGradientAngle,
                            alpha = 0.26f
                        )
                    )
            )
        }

        // Crisp scrim overlay guarantees foreground text & icons always stay crystal-readable
        if (!isPrivate && (builtinRes != null || isCustomMediaShowing || isCustomGradient)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = settings.wallpaperDimAlpha * 0.65f),
                                Color.Black.copy(alpha = settings.wallpaperDimAlpha),
                                MaterialTheme.colorScheme.background.copy(alpha = (settings.wallpaperDimAlpha + 0.26f).coerceAtMost(0.84f))
                            )
                        )
                    )
            )
        }
    }
}

/**
 * Hardware-accelerated looping muted video wallpaper using TextureView + MediaPlayer with
 * exact Matrix center-crop, zoom, and pan transform.
 */
@Composable
fun VideoWallpaperView(
    videoFile: File,
    autoplay: Boolean,
    cropScale: Float,
    cropOffsetX: Float,
    cropOffsetY: Float,
    modifier: Modifier = Modifier
) {
    var mediaPlayerRef by remember(videoFile.absolutePath) { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember(videoFile.absolutePath) { mutableStateOf<Surface?>(null) }
    var videoW by remember(videoFile.absolutePath) { mutableStateOf(0) }
    var videoH by remember(videoFile.absolutePath) { mutableStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    val videoRotation = remember(videoFile.absolutePath) {
        runCatching {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(videoFile.absolutePath)
            val rot = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            mmr.release()
            rot
        }.getOrDefault(0)
    }

    fun updateMatrix(tv: TextureView?) {
        val view = tv ?: return
        val vw = view.width.toFloat()
        val vh = view.height.toFloat()
        if (vw <= 0f || vh <= 0f || videoW <= 0 || videoH <= 0) return

        val effectiveW = if (videoRotation == 90 || videoRotation == 270) videoH.toFloat() else videoW.toFloat()
        val effectiveH = if (videoRotation == 90 || videoRotation == 270) videoW.toFloat() else videoH.toFloat()

        val baseScaleX = vw / effectiveW
        val baseScaleY = vh / effectiveH
        val coverScale = maxOf(baseScaleX, baseScaleY) * cropScale.coerceIn(1.0f, 2.6f)

        val drawnW = effectiveW * coverScale
        val drawnH = effectiveH * coverScale
        val maxPanX = ((drawnW - vw) / 2f).coerceAtLeast(0f)
        val maxPanY = ((drawnH - vh) / 2f).coerceAtLeast(0f)

        val tx = (vw - drawnW) / 2f + cropOffsetX.coerceIn(-1f, 1f) * maxPanX
        val ty = (vh - drawnH) / 2f + cropOffsetY.coerceIn(-1f, 1f) * maxPanY

        val matrix = Matrix().apply {
            setScale(coverScale, coverScale)
            postTranslate(tx, ty)
        }
        view.setTransform(matrix)
    }

    fun releasePlayer() {
        runCatching {
            mediaPlayerRef?.stop()
        }
        runCatching {
            mediaPlayerRef?.release()
        }
        mediaPlayerRef = null
        runCatching {
            surfaceRef?.release()
        }
        surfaceRef = null
    }

    fun prepareInto(tv: TextureView, surfaceTexture: SurfaceTexture) {
        releasePlayer()
        runCatching {
            val s = Surface(surfaceTexture)
            surfaceRef = s
            val mp = MediaPlayer().apply {
                setSurface(s)
                setDataSource(videoFile.absolutePath)
                isLooping = true
                setVolume(0f, 0f)
                setOnVideoSizeChangedListener { _, w, h ->
                    videoW = w
                    videoH = h
                    updateMatrix(tv)
                }
                setOnPreparedListener { player ->
                    videoW = player.videoWidth
                    videoH = player.videoHeight
                    updateMatrix(tv)
                    if (autoplay) player.start() else player.seekTo(0)
                }
                setOnErrorListener { _, _, _ ->
                    releasePlayer()
                    true
                }
                prepareAsync()
            }
            mediaPlayerRef = mp
        }
    }

    DisposableEffect(videoFile.absolutePath) {
        val tv = textureViewRef
        val st = tv?.surfaceTexture
        if (tv != null && tv.isAvailable && st != null) {
            prepareInto(tv, st)
        }
        onDispose {
            releasePlayer()
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).also { tv ->
                textureViewRef = tv
                tv.isOpaque = true
                tv.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                        prepareInto(tv, surfaceTexture)
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        updateMatrix(tv)
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        releasePlayer()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        update = { tv ->
            textureViewRef = tv
            updateMatrix(tv)
            runCatching {
                val mp = mediaPlayerRef
                if (mp != null) {
                    if (autoplay && !mp.isPlaying) mp.start()
                    else if (!autoplay && mp.isPlaying) mp.pause()
                }
            }
        },
        modifier = modifier
    )
}

/**
 * Interactive Wallpaper & Video Crop / Zoom / Autoplay studio dialog.
 */
@Composable
fun WallpaperCropDialog(
    settings: BrowserSettings,
    onSave: (scale: Float, offsetX: Float, offsetY: Float, dimAlpha: Float, autoplay: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(settings.wallpaperCropScale) }
    var offsetX by remember { mutableFloatStateOf(settings.wallpaperCropOffsetX) }
    var offsetY by remember { mutableFloatStateOf(settings.wallpaperCropOffsetY) }
    var dimAlpha by remember { mutableFloatStateOf(settings.wallpaperDimAlpha) }
    var autoplay by remember { mutableStateOf(settings.wallpaperVideoAutoplay) }
    val isVideo = settings.homepageWallpaper == HomepageWallpaper.CUSTOM_VIDEO.id

    val previewSettings = settings.copy(
        wallpaperCropScale = scale,
        wallpaperCropOffsetX = offsetX,
        wallpaperCropOffsetY = offsetY,
        wallpaperDimAlpha = dimAlpha,
        wallpaperVideoAutoplay = autoplay
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        IconBadge(Icons.Rounded.Crop, MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Crop & Frame", style = MaterialTheme.typography.titleMedium)
                            Text("Drag preview to pan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    SpringIconButton(onClick = {
                        scale = 1.0f; offsetX = 0f; offsetY = 0f; dimAlpha = 0.28f
                    }) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset framing")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(9f / 12f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                offsetX = (offsetX + dragAmount.x / 220f).coerceIn(-1f, 1f)
                                offsetY = (offsetY + dragAmount.y / 260f).coerceIn(-1f, 1f)
                            }
                        }
                ) {
                    HomepageBackgroundLayer(
                        settings = previewSettings,
                        isPrivate = false,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = "Mobcob Preview",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(Color.Black.copy(alpha = 0.28f), RoundedCornerShape(99.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Zoom & Crop", style = MaterialTheme.typography.labelMedium)
                    Text("${String.format("%.1f", scale)}×", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Slider(value = scale, onValueChange = { scale = it }, valueRange = 1.0f..2.5f)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Readability Scrim", style = MaterialTheme.typography.labelMedium)
                    Text("${(dimAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Slider(value = dimAlpha, onValueChange = { dimAlpha = it }, valueRange = 0.05f..0.75f)

                if (isVideo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Autoplay muted loop", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(checked = autoplay, onCheckedChange = { autoplay = it })
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onSave(scale, offsetX, offsetY, dimAlpha, autoplay) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Apply")
                    }
                }
            }
        }
    }
}
