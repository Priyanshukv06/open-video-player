package dev.anilbeesetti.nextplayer.feature.player.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.engine.mpv.MpvPlayer
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A small video window over other apps. Drag it to move it, pinch it to resize it, and tap it for
 * its buttons: play or pause, back to the full player, and close. It belongs to the player
 * service, which keeps running while media plays, so it outlives the player screen.
 */
@UnstableApi
internal class PopupPlayerWindow(
    private val context: Context,
    private val onExpand: () -> Unit,
    private val onClose: () -> Unit,
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val handler = Handler(Looper.getMainLooper())
    private val hideButtons = Runnable { buttons?.visibility = View.GONE }

    private var window: FrameLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var buttons: View? = null
    private var playPause: ImageButton? = null
    private var player: Player? = null
    private var surface: Surface? = null

    val isShowing: Boolean
        get() = window != null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = updatePlayPause()

        // Nothing is left to play, so the window goes, as the player screen does.
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) onClose()
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) = fitToVideo()
    }

    private val surfaceCallback = object : SurfaceHolder.Callback {
        override fun surfaceCreated(holder: SurfaceHolder) {
            surface = holder.surface
            player?.setVideoSurface(holder.surface)
        }

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            (player as? MpvPlayer)?.setSurfaceSize(
                width,
                height,
            )
        }

        override fun surfaceDestroyed(holder: SurfaceHolder) {
            player?.clearVideoSurface(holder.surface)
            surface = null
        }
    }

    fun show(player: Player) {
        if (window == null) addWindow()
        attach(player)
    }

    /** Moves the window to [player], such as after the service switched engines. */
    fun attach(player: Player) {
        if (this.player === player) return
        detachPlayer()
        this.player = player
        player.addListener(playerListener)
        surface?.let(player::setVideoSurface)
        updatePlayPause()
        fitToVideo()
    }

    /** Shows the video here again after another screen cleared the player's surface. */
    fun reattachSurface() {
        surface?.let { player?.setVideoSurface(it) }
    }

    fun hide() {
        handler.removeCallbacks(hideButtons)
        detachPlayer()
        window?.let(windowManager::removeView)
        window = null
        params = null
        buttons = null
        playPause = null
    }

    private fun detachPlayer() {
        val player = player ?: return
        player.removeListener(playerListener)
        surface?.let(player::clearVideoSurface)
        this.player = null
    }

    private fun addWindow() {
        val size = (BUTTON_SIZE_DP * density).roundToInt()
        val playButton = button(
            R.drawable.ic_pause,
            R.string.pause,
        ) {
            player?.run { if (isPlaying) pause() else play() }
            showButtons()
        }
        val buttonLayer = FrameLayout(context).apply {
            setBackgroundColor(BUTTONS_SCRIM)
            visibility = View.GONE
            addView(
                button(
                    R.drawable.ic_open_in_full,
                    R.string.open_full_player,
                ) { onExpand() },
                FrameLayout.LayoutParams(
                    size,
                    size,
                    Gravity.TOP or Gravity.START,
                ),
            )
            addView(
                button(
                    R.drawable.ic_close,
                    R.string.close_popup_player,
                ) { onClose() },
                FrameLayout.LayoutParams(
                    size,
                    size,
                    Gravity.TOP or Gravity.END,
                ),
            )
            addView(
                playButton,
                FrameLayout.LayoutParams(
                    size,
                    size,
                    Gravity.CENTER,
                ),
            )
        }
        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            addView(
                SurfaceView(context).apply { holder.addCallback(surfaceCallback) },
                FrameLayout.LayoutParams(
                    MATCH_PARENT,
                    MATCH_PARENT,
                ),
            )
            addView(
                buttonLayer,
                FrameLayout.LayoutParams(
                    MATCH_PARENT,
                    MATCH_PARENT,
                ),
            )
            setOnClickListener {
                if (buttonLayer.visibility == View.VISIBLE) hideNow() else showButtons()
            }
            setOnTouchListener(DragAndPinch())
        }
        val metrics = context.resources.displayMetrics
        val width = (
            min(
                metrics.widthPixels,
                metrics.heightPixels,
            ) * START_WIDTH_FRACTION
            ).roundToInt()
        val params = WindowManager.LayoutParams(
            width,
            (width / DEFAULT_ASPECT_RATIO).roundToInt(),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = metrics.widthPixels - width - (EDGE_MARGIN_DP * density).roundToInt()
            y = (metrics.heightPixels * START_TOP_FRACTION).roundToInt()
        }
        windowManager.addView(
            root,
            params,
        )
        window = root
        this.params = params
        buttons = buttonLayer
        playPause = playButton
    }

    private fun button(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) =
        ImageButton(context).apply {
            setImageResource(icon)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = context.getString(label)
            setOnClickListener { onClick() }
        }

    private fun showButtons() {
        buttons?.visibility = View.VISIBLE
        handler.removeCallbacks(hideButtons)
        handler.postDelayed(
            hideButtons,
            BUTTONS_TIMEOUT_MS,
        )
    }

    private fun hideNow() {
        handler.removeCallbacks(hideButtons)
        hideButtons.run()
    }

    private fun updatePlayPause() {
        val isPlaying = player?.isPlaying == true
        playPause?.setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        playPause?.contentDescription =
            context.getString(if (isPlaying) R.string.pause else R.string.play)
    }

    /** Keeps the width and gives the window the video's shape. */
    private fun fitToVideo() {
        val params = params ?: return
        params.height = (params.width / aspectRatio()).roundToInt()
        window?.let {
            windowManager.updateViewLayout(
                it,
                params,
            )
        }
    }

    private fun resize(factor: Float) {
        val params = params ?: return
        val metrics = context.resources.displayMetrics
        params.width = (params.width * factor).roundToInt()
            .coerceIn(
                (MIN_WIDTH_DP * density).roundToInt(),
                metrics.widthPixels,
            )
        fitToVideo()
    }

    private fun aspectRatio(): Float {
        val video = player?.videoSize ?: return DEFAULT_ASPECT_RATIO
        if (video.width <= 0 || video.height <= 0) return DEFAULT_ASPECT_RATIO
        return video.width * video.pixelWidthHeightRatio / video.height
    }

    /** One finger moves the window, two resize it; a touch that doesn't move is a click. */
    private inner class DragAndPinch : View.OnTouchListener {
        private val scaleDetector = ScaleGestureDetector(
            context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    resize(detector.scaleFactor)
                    return true
                }
            },
        )
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var moved = false
        private var pinched = false

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(view: View, event: MotionEvent): Boolean {
            scaleDetector.onTouchEvent(event)
            val params = params ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    pinched = false
                }

                MotionEvent.ACTION_POINTER_DOWN -> pinched = true

                MotionEvent.ACTION_MOVE -> if (!pinched) {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!moved && hypot(
                            dx,
                            dy,
                        ) > touchSlop
                    ) {
                        moved = true
                    }
                    if (moved) {
                        params.x = startX + dx.roundToInt()
                        params.y = startY + dy.roundToInt()
                        windowManager.updateViewLayout(
                            view,
                            params,
                        )
                    }
                }

                MotionEvent.ACTION_UP -> if (!moved && !pinched) view.performClick()
            }
            return true
        }
    }
}

private fun overlayType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
} else {
    @Suppress("DEPRECATION")
    WindowManager.LayoutParams.TYPE_PHONE
}

private const val BUTTON_SIZE_DP = 48
private const val MIN_WIDTH_DP = 160
private const val EDGE_MARGIN_DP = 16
private const val START_WIDTH_FRACTION = 0.6f
private const val START_TOP_FRACTION = 0.55f
private const val DEFAULT_ASPECT_RATIO = 16f / 9f
private const val BUTTONS_TIMEOUT_MS = 3_000L
private const val BUTTONS_SCRIM = 0x66000000
