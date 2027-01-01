package net.hordeslop.studio.ui.components

import android.net.Uri
import android.os.Build
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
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
 * Lifecycle-bound platform video player used only for the active video page inside
 * the unified Civitai preview viewer. Releases playback immediately when swiped away,
 * paused, or dismissed, and degrades cleanly to Retry / Open on Civitai on errors.
 */
@Composable
fun CivitaiVideoPreviewPlayer(
    videoUrl: String,
    assetName: String,
    civitaiImageUrl: String,
    onOpenCivitaiUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    onSingleTap: (() -> Unit)? = null,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var retryNonce by remember(videoUrl) { mutableIntStateOf(0) }
    var isPrepared by remember(videoUrl, retryNonce) { mutableStateOf(false) }
    var playbackError by remember(videoUrl, retryNonce) { mutableStateOf<String?>(null) }
    var videoViewRef by remember(videoUrl, retryNonce) { mutableStateOf<VideoView?>(null) }

    DisposableEffect(lifecycleOwner, videoViewRef, playbackError) {
        val observer = LifecycleEventObserver { _, event ->
            val vv = videoViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    runCatching { if (vv.isPlaying) vv.pause() }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (playbackError == null && isPrepared) {
                        runCatching { vv.start() }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                videoViewRef?.setOnPreparedListener(null)
                videoViewRef?.setOnErrorListener(null)
                videoViewRef?.stopPlayback()
            }
            videoViewRef = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("preview_detail_video_player")
            .then(
                if (onSingleTap != null) {
                    Modifier.clickable(onClick = onSingleTap)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (playbackError != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .padding(16.dp)
                    .testTag("preview_video_error"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Videocam,
                    contentDescription = null,
                    tint = HordeColors.AmberText,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = playbackError ?: "Unable to play this video preview on this device.",
                    fontSize = 12.sp,
                    color = HordeColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
                OutlinedButton(
                    onClick = {
                        playbackError = null
                        isPrepared = false
                        retryNonce += 1
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("preview_video_retry"),
                ) {
                    Text("Retry", fontWeight = FontWeight.Medium)
                }
                OutlinedButton(
                    onClick = { onOpenCivitaiUrl(civitaiImageUrl) },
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
        } else {
            key(videoUrl, retryNonce) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            contentDescription = "Video preview of $assetName"
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                isPrepared = true
                                playbackError = null
                                runCatching { start() }
                            }
                            setOnErrorListener { _, _, _ ->
                                isPrepared = false
                                playbackError = "This video format or stream could not be played."
                                true
                            }
                            runCatching {
                                setVideoURI(Uri.parse(videoUrl))
                            }.onFailure {
                                playbackError = "Invalid video preview URL."
                            }
                            videoViewRef = this
                        }
                    },
                    update = { vv ->
                        videoViewRef = vv
                    },
                    onRelease = { vv ->
                        runCatching {
                            vv.setOnPreparedListener(null)
                            vv.setOnErrorListener(null)
                            vv.stopPlayback()
                        }
                    },
                )
            }
            if (!isPrepared) {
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
