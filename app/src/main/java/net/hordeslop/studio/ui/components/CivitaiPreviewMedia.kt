package net.hordeslop.studio.ui.components

import android.content.Context
import android.os.Build
import android.util.Log
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import net.hordeslop.studio.R
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.ui.theme.HordeColors

@Composable
fun CivitaiPreviewBlurOverlay(
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.22f else 0.94f))
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.VisibilityOff,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "NSFW · Tap to reveal",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Lightweight still-thumbnail preview for Civitai search cards and detail strips.
 * For video previews, renders the derived still poster URL with a subtle play badge
 * (and a clean videocam fallback if no poster loads) without streaming video bytes.
 */
@Composable
fun CivitaiPreviewThumbnail(
    preview: CivitaiPreview,
    contentDescription: String,
    contentScale: ContentScale = ContentScale.Crop,
    blurred: Boolean = false,
    blurTestTag: String? = null,
    modifier: Modifier = Modifier,
) {
    var thumbnailFailed by remember(preview.displayThumbnailUrl) { mutableStateOf(false) }

    Box(
        modifier = modifier.background(Color(0xFF0A0F14)),
        contentAlignment = Alignment.Center,
    ) {
        if (!thumbnailFailed) {
            AsyncImage(
                model = preview.displayThumbnailUrl,
                contentDescription = if (blurred) "Blurred NSFW preview" else contentDescription,
                contentScale = contentScale,
                onError = { thumbnailFailed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (blurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(24.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                        } else {
                            Modifier
                        },
                    ),
            )
        }
        if (blurred) {
            CivitaiPreviewBlurOverlay(
                modifier = Modifier.fillMaxSize(),
                testTag = blurTestTag,
            )
        }
        if (preview.isVideo && thumbnailFailed) {
            Icon(
                imageVector = Icons.Outlined.Videocam,
                contentDescription = "Video preview",
                tint = HordeColors.TextMuted,
                modifier = Modifier.size(28.dp),
            )
        }
        if (preview.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .testTag("civitai_video_badge"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayCircleOutline,
                    contentDescription = "Video preview",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Native Media3 playback. PlayerView owns all single-tap controls; Compose never places a click
 * overlay on top of them. Its TextureView supports zoom without scaling the controller chrome.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun CivitaiVideoPreviewPlayer(
    videoUrl: String,
    assetName: String,
    civitaiImageUrl: String,
    onOpenCivitaiUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    fullscreenMode: Boolean = false,
    onControllerVisibilityChanged: ((Boolean) -> Unit)? = null,
    zoomScale: Float = 1f,
    zoomOffset: Offset = Offset.Zero,
    driverFactory: ((CivitaiVideoPlaybackCallback) -> CivitaiVideoPlaybackDriver)? = null,
    onVideoSurfaceSizeChanged: (IntSize) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var playbackState by remember(videoUrl) { mutableStateOf(CivitaiVideoPlaybackState()) }
    val coordinator = remember(videoUrl, driverFactory) {
        CivitaiVideoPlaybackCoordinator { callbacks ->
            driverFactory?.invoke(callbacks) ?: Media3CivitaiVideoPlaybackDriver(context, callbacks)
        }
    }
    val currentVisibilityCallback by rememberUpdatedState(onControllerVisibilityChanged)
    val currentSurfaceSizeCallback by rememberUpdatedState(onVideoSurfaceSizeChanged)

    DisposableEffect(lifecycleOwner, coordinator) {
        coordinator.onStateChanged = { playbackState = it }
        coordinator.setForeground(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> coordinator.setForeground(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> coordinator.setForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        coordinator.setActivePage(true)
        coordinator.load(videoUrl)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            coordinator.onStateChanged = null
            coordinator.release()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("preview_detail_video_player"),
            contentAlignment = Alignment.Center,
        ) {
        if (playbackState.errorMessage != null) {
            CivitaiVideoError(
                message = playbackState.errorMessage ?: "Unable to play this video preview on this device.",
                onRetry = coordinator::retry,
                onOpenCivitai = { onOpenCivitaiUrl(civitaiImageUrl) },
            )
            return@Box
        }

        val media3Driver = coordinator.driver as? Media3CivitaiVideoPlaybackDriver
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("preview_detail_native_video_surface"),
            factory = { ctx ->
                // Media3 1.8.0 exposes surface_type through XML rather than a Java setter.
                (LayoutInflater.from(ctx).inflate(R.layout.civitai_video_player, null, false) as PlayerView).apply {
                    useController = true
                    controllerAutoShow = true
                    controllerShowTimeoutMs = 3000
                    controllerHideOnTouch = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    contentDescription = "Video preview of $assetName"
                    keepScreenOn = true
                    player = media3Driver?.player
                    if (fullscreenMode) {
                        setControllerVisibilityListener(
                            PlayerView.ControllerVisibilityListener { visibility ->
                                currentVisibilityCallback?.invoke(visibility == View.VISIBLE)
                            },
                        )
                    }
                    // Let a zoomed TextureView expand past its unzoomed AspectRatioFrameLayout
                    // while clipping cleanly to the outer PlayerView viewport.
                    (videoSurfaceView?.parent as? ViewGroup)?.clipChildren = false
                    clipChildren = true
                    clipToPadding = false
                    val surfaceView = videoSurfaceView
                    if (surfaceView !is TextureView) {
                        post { media3Driver?.onUnsupportedVideoSurface() }
                    } else {
                        var lastReportedSize = IntSize.Zero
                        val sizeListener = View.OnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                            val nextSize = IntSize(view.width, view.height)
                            if (nextSize.width > 0 && nextSize.height > 0 && nextSize != lastReportedSize) {
                                lastReportedSize = nextSize
                                currentSurfaceSizeCallback(nextSize)
                            }
                        }
                        surfaceView.addOnLayoutChangeListener(sizeListener)
                        setTag(R.id.civitai_preview_player_view, sizeListener)
                        if (surfaceView.width > 0 && surfaceView.height > 0) {
                            lastReportedSize = IntSize(surfaceView.width, surfaceView.height)
                            post { currentSurfaceSizeCallback(lastReportedSize) }
                        }
                    }
                }
            },
            update = { playerView ->
                playerView.player = media3Driver?.player
                playerView.videoSurfaceView?.apply {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = zoomOffset.x
                    translationY = zoomOffset.y
                }
            },
            onRelease = { playerView ->
                // PlayerView must detach its listeners before the coordinator releases its player.
                val sizeListener = playerView.getTag(R.id.civitai_preview_player_view) as? View.OnLayoutChangeListener
                if (sizeListener != null) {
                    playerView.videoSurfaceView?.removeOnLayoutChangeListener(sizeListener)
                    playerView.setTag(R.id.civitai_preview_player_view, null)
                }
                playerView.setControllerVisibilityListener(null as PlayerView.ControllerVisibilityListener?)
                playerView.player = null
            },
        )
        if (playbackState.isLoading || playbackState.status == CivitaiVideoPlaybackStatus.IDLE) {
            CircularProgressIndicator(
                color = HordeColors.TealPrimary,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("preview_video_loading"),
            )
        }
        }
    }
}

@Composable
private fun CivitaiVideoError(
    message: String,
    onRetry: () -> Unit,
    onOpenCivitai: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("preview_video_error"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(1f, fill = false))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Videocam,
                contentDescription = null,
                tint = HordeColors.AmberText,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = message,
                fontSize = 12.sp,
                color = HordeColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("preview_video_retry"),
            ) {
                Text("Retry", fontWeight = FontWeight.Medium)
            }
            OutlinedButton(
                onClick = onOpenCivitai,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("preview_video_open_civitai"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text("  Open on Civitai", fontSize = 12.sp)
            }
        }
        Spacer(modifier = Modifier.weight(1f, fill = false))
    }
}

@OptIn(UnstableApi::class)
private class Media3CivitaiVideoPlaybackDriver(
    context: Context,
    private val callbacks: CivitaiVideoPlaybackCallback,
) : CivitaiVideoPlaybackDriver {
    val player: ExoPlayer = ExoPlayer.Builder(context).build()
    override val isPlaying: Boolean get() = player.isPlaying

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) callbacks.onPrepared()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!suspendingForLifecycle) callbacks.onPlaybackRequested(playWhenReady)
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.w(
                PLAYBACK_LOG_TAG,
                "Civitai video error ${error.errorCode} (${error.errorCodeName}); " +
                    "cause=${error.cause?.javaClass?.simpleName ?: "unknown"}",
            )
            callbacks.onError(error.errorCode, error.errorCodeName)
        }
    }

    private var suspendingForLifecycle = false

    init {
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.addListener(listener)
    }

    fun onUnsupportedVideoSurface() {
        callbacks.onError(ERROR_UNSUPPORTED_SURFACE, "Native video surface could not be created")
    }

    override fun prepare(videoUrl: String) {
        require(videoUrl.isNotBlank()) { "Video URL must not be blank" }
        player.setMediaItem(MediaItem.fromUri(videoUrl))
        player.prepare()
    }

    override fun play() = player.play()

    /** ExoPlayer pauses change playWhenReady too; do not mistake a lifecycle pause for a user pause. */
    override fun pause() {
        suspendingForLifecycle = true
        try {
            player.pause()
        } finally {
            suspendingForLifecycle = false
        }
    }

    override fun release() {
        player.removeListener(listener)
        player.release()
    }

    private companion object {
        const val PLAYBACK_LOG_TAG = "CivitaiVideo"
        const val ERROR_UNSUPPORTED_SURFACE = -10001
    }
}
