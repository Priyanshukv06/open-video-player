package dev.anilbeesetti.nextplayer.feature.player

import android.graphics.Rect
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import dev.anilbeesetti.nextplayer.feature.player.extensions.toContentScale
import dev.anilbeesetti.nextplayer.feature.player.state.CuesState
import dev.anilbeesetti.nextplayer.feature.player.state.PictureInPictureState
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitlePositionState
import dev.anilbeesetti.nextplayer.feature.player.state.VideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.ui.AudioOnlyView
import dev.anilbeesetti.nextplayer.feature.player.ui.MpvSubtitleArea
import dev.anilbeesetti.nextplayer.feature.player.ui.ShutterView
import dev.anilbeesetti.nextplayer.feature.player.ui.SubtitleConfiguration
import dev.anilbeesetti.nextplayer.feature.player.ui.SubtitleView

/** Gives the controls the current SurfaceView, for screenshots. */
class VideoSurfaceHolder {
    var view: SurfaceView? = null
        internal set
}

/** Media3's PlayerSurface, but with the SurfaceView exposed through [holder]. */
@Composable
private fun VideoSurface(
    player: Player,
    holder: VideoSurfaceHolder,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = remember { SurfaceView(context) }
    AndroidView(
        factory = { view },
        modifier = modifier,
    )
    DisposableEffect(
        player,
        view,
    ) {
        if (player.isCommandAvailable(Player.COMMAND_SET_VIDEO_SURFACE)) {
            player.setVideoSurfaceView(view)
        }
        holder.view = view
        onDispose {
            if (player.isCommandAvailable(Player.COMMAND_SET_VIDEO_SURFACE)) {
                player.clearVideoSurfaceView(view)
            }
            if (holder.view === view) holder.view = null
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerContentFrame(
    modifier: Modifier = Modifier,
    player: Player,
    pictureInPictureState: PictureInPictureState,
    videoZoomAndContentScaleState: VideoZoomAndContentScaleState,
    subtitleConfiguration: SubtitleConfiguration,
    cuesState: CuesState,
    subtitlePositionState: SubtitlePositionState,
    videoVisible: Boolean = true,
    displayAspectRatio: Float? = null,
    engine: PlaybackEngine = PlaybackEngine.MEDIA3,
    videoSurface: VideoSurfaceHolder = remember { VideoSurfaceHolder() },
) {
    val presentationState = rememberPresentationState(player = player)
    val videoModifier = Modifier
        .resizeWithContentScale(
            contentScale = videoZoomAndContentScaleState.videoContentScale
                .toContentScale(),
            sourceSizeDp = presentationState.videoSizeDp?.let { size ->
                size.copy(
                    width = with(LocalDensity.current) {
                        (
                            displayAspectRatio?.let {
                                size.height * it
                            } ?: size.width
                            ).toDp().value
                    },
                    height = with(LocalDensity.current) { size.height.toDp().value },
                )
            },
        )
        .graphicsLayer {
            scaleX = videoZoomAndContentScaleState.zoom
            scaleY = videoZoomAndContentScaleState.zoom
            translationX = videoZoomAndContentScaleState.offset.x
            translationY = videoZoomAndContentScaleState.offset.y
        }
    Box(modifier.fillMaxSize()) {
        if (videoVisible) {
            // A new engine has no surface yet; a fresh SurfaceView hands it one through the session.
            key(engine) {
                VideoSurface(
                    player = player,
                    holder = videoSurface,
                    modifier = videoModifier
                        .onGloballyPositioned {
                            val bounds = it.boundsInWindow()
                            val rect = Rect(
                                bounds.left.toInt(),
                                bounds.top.toInt(),
                                bounds.right.toInt(),
                                bounds.bottom.toInt(),
                            )
                            pictureInPictureState.setVideoViewRect(rect)
                        },
                )
            }
        }

        AudioOnlyView(player = player)

        AnimatedVisibility(
            visible =
                subtitleConfiguration.controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f)),
            )
        }
        if (engine == PlaybackEngine.MPV) {
            MpvSubtitleArea(positionState = subtitlePositionState)
        } else {
            SubtitleView(
                bitmapModifier = videoModifier,
                cuesState = cuesState,
                positionState = subtitlePositionState,
                isInPictureInPictureMode = pictureInPictureState.isInPictureInPictureMode,
                configuration = subtitleConfiguration,
            )
        }

        if (videoVisible && presentationState.coverSurface) {
            ShutterView()
        }
    }
}
