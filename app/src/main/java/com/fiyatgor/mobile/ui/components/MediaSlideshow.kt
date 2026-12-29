package com.fiyatgor.mobile.ui.components

import android.graphics.Bitmap
import android.net.Uri
import android.view.LayoutInflater
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.fiyatgor.mobile.R
import com.fiyatgor.mobile.data.models.LocalMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private const val BACKDROP_REFRESH_MS = 120L

/**
 * Yerel medya listesini sonsuz döngüde gösterir.
 * [paused] true iken (barkod sonucu ekrandayken) video/slayt durur;
 * false'a dönünce bir sonraki öğeden devam eder (kaldığı kareden değil).
 */
@Composable
fun MediaSlideshow(
    items: List<LocalMediaItem>,
    paused: Boolean,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    var index by remember { mutableIntStateOf(0) }
    // Aynı dosya tekrar seçildiğinde (tek öğelik liste) yeniden oynatmayı zorlar.
    var playToken by remember { mutableIntStateOf(0) }
    var wasPaused by remember { mutableStateOf(paused) }

    fun advance() {
        if (items.isEmpty()) return
        index = (index + 1) % items.size
        playToken++
    }

    // Barkod sonucu bittikten sonra sıradaki öğeye geç.
    LaunchedEffect(paused) {
        if (wasPaused && !paused && items.isNotEmpty()) {
            advance()
        }
        wasPaused = paused
    }

    // Liste boyutu değişirse index'i sınırla.
    LaunchedEffect(items.size) {
        if (index >= items.size) {
            index = 0
            playToken++
        }
    }

    val current = items[index % items.size]

    // Resim/video ekran oranına uymazsa kalan boşluk, içeriğin bulanık kopyasıyla dolar.
    var videoBackdrop by remember { mutableStateOf<Bitmap?>(null) }
    val imageBackdrop by produceState<Bitmap?>(null, current.fileName, current.isVideo) {
        value = if (current.isVideo) {
            null
        } else {
            withContext(Dispatchers.IO) { runCatching { loadBlurredImage(File(current.localPath)) }.getOrNull() }
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        BlurredBackdrop(
            bitmap = if (current.isVideo) videoBackdrop else imageBackdrop,
            modifier = Modifier.fillMaxSize(),
        )
        when {
            current.isVideo -> {
                LocalVideoSlide(
                    file = File(current.localPath),
                    playToken = playToken,
                    paused = paused,
                    onEnded = {
                        if (!paused) advance()
                    },
                    onBackdropFrame = { videoBackdrop = it },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(File(current.localPath))
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                LaunchedEffect(current.fileName, current.durationSeconds, paused, playToken) {
                    if (paused) return@LaunchedEffect
                    delay(current.durationSeconds * 1000L)
                    if (!paused) advance()
                }
            }
        }
    }
}

@Composable
private fun LocalVideoSlide(
    file: File,
    playToken: Int,
    paused: Boolean,
    onEnded: () -> Unit,
    onBackdropFrame: (Bitmap) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var textureView by remember { mutableStateOf<TextureView?>(null) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            player.release()
        }
    }

    LaunchedEffect(file.absolutePath, playToken) {
        player.volume = 0f
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        player.prepare()
        player.seekTo(0)
        if (!paused) player.play() else player.pause()
    }

    LaunchedEffect(paused) {
        if (paused) player.pause() else player.play()
    }

    DisposableEffect(player, file.absolutePath, playToken) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onEnded()
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    // Oynayan videonun küçük bir karesini düzenli alıp bulanık arka planı canlı tutar.
    LaunchedEffect(textureView, paused) {
        val view = textureView ?: return@LaunchedEffect
        while (!paused) {
            if (view.isAvailable && view.width > 0 && view.height > 0) {
                val height = (BACKDROP_WIDTH_PX * view.height / view.width).coerceAtLeast(1)
                view.getBitmap(BACKDROP_WIDTH_PX, height)?.let { frame ->
                    onBackdropFrame(withContext(Dispatchers.Default) { boxBlur(frame) })
                }
            }
            delay(BACKDROP_REFRESH_MS)
        }
    }

    AndroidView(
        factory = { ctx ->
            // XML: surface_type=texture_view — Compose + SurfaceView boş kare sorununu çözer.
            (LayoutInflater.from(ctx).inflate(R.layout.view_player, null, false) as PlayerView).apply {
                this.player = player
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                // Dokunmayı yutma — Compose overlay'ler (ayarlar vb.) çalışabilsin.
                setOnTouchListener { _, _ -> false }
                textureView = videoSurfaceView as? TextureView
                videoSurfaceView?.apply {
                    isClickable = false
                    isFocusable = false
                    setOnTouchListener { _, _ -> false }
                }
            }
        },
        update = { view ->
            if (view.player !== player) {
                view.player = player
            }
            view.useController = false
            view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            view.setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
            view.isClickable = false
            view.isFocusable = false
            view.isFocusableInTouchMode = false
            view.setOnTouchListener { _, _ -> false }
            view.videoSurfaceView?.apply {
                isClickable = false
                isFocusable = false
                setOnTouchListener { _, _ -> false }
            }
        },
        onRelease = { view ->
            view.player = null
        },
        modifier = modifier,
    )
}
