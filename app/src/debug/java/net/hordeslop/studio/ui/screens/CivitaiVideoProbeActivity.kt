package net.hordeslop.studio.ui.screens

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import net.hordeslop.studio.domain.CivitaiPreview
import net.hordeslop.studio.ui.theme.HordecraftTheme

/** Debug-only owner route; only the asset is local. Real remote playback still requires the tablet. */
class CivitaiVideoProbeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val rawVideo = CivitaiPreview(
            url = Uri.Builder()
                .scheme("android.resource")
                .authority(packageName)
                .appendPath("raw")
                .appendPath("civitai_playback_probe")
                .build()
                .toString(),
            isMature = false,
            mediaType = "video",
            imageId = 10L,
            width = 160,
            height = 120,
        )
        val secondVideo = rawVideo.copy(imageId = 11L, url = rawVideo.url + "?page=1")
        setContent {
            HordecraftTheme {
                CivitaiPreviewDetailDialog(
                    target = PreviewDetailTarget(
                        preview = rawVideo,
                        modelId = 1L,
                        modelVersionId = 2L,
                        assetName = "Local H.264 CI probe",
                        previews = listOf(rawVideo, secondVideo),
                    ),
                    onOpenCivitaiUrl = {},
                    onDismiss = ::finish,
                )
            }
        }
    }
}
