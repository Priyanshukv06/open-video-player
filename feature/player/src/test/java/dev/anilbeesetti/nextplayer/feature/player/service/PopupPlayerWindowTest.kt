package dev.anilbeesetti.nextplayer.feature.player.service

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowWindowManagerImpl

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PopupPlayerWindowTest {

    private val context = RuntimeEnvironment.getApplication()
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val windows get() = Shadow.extract<ShadowWindowManagerImpl>(windowManager).views
    private val player = mock(Player::class.java)
    private val popup = PopupPlayerWindow(
        context = context,
        onExpand = {},
        onClose = {},
    )

    @Test
    fun showingAddsOneWindowThatFollowsThePlayerAndHidingRemovesIt() {
        popup.show(player)
        popup.show(player)

        assertTrue(popup.isShowing)
        assertEquals(
            1,
            windows.size,
        )
        verify(player).addListener(any())

        popup.hide()

        assertFalse(popup.isShowing)
        assertEquals(
            0,
            windows.size,
        )
        verify(player).removeListener(any())
    }

    @Test
    fun theWindowClosesWhenPlaybackEnds() {
        var closed = false
        val popup = PopupPlayerWindow(
            context = context,
            onExpand = {},
            onClose = { closed = true },
        )
        popup.show(player)
        val listener = ArgumentCaptor.forClass(Player.Listener::class.java)
        verify(player).addListener(listener.capture())

        listener.value.onPlaybackStateChanged(Player.STATE_ENDED)

        assertTrue(closed)
        popup.hide()
    }

    @Test
    fun draggingMovesTheWindow() {
        popup.show(player)
        val window = windows.single()
        val start = window.layoutParams as WindowManager.LayoutParams
        val startX = start.x
        val startY = start.y

        window.touch(
            MotionEvent.ACTION_DOWN,
            100f,
            100f,
        )
        window.touch(
            MotionEvent.ACTION_MOVE,
            200f,
            250f,
        )
        window.touch(
            MotionEvent.ACTION_UP,
            200f,
            250f,
        )

        val moved = window.layoutParams as WindowManager.LayoutParams
        assertEquals(
            startX + 100,
            moved.x,
        )
        assertEquals(
            startY + 150,
            moved.y,
        )
    }

    @Test
    fun tappingShowsTheButtons() {
        popup.show(player)
        val buttons = (windows.single() as ViewGroup).getChildAt(1)
        assertEquals(
            View.GONE,
            buttons.visibility,
        )

        windows.single().touch(
            MotionEvent.ACTION_DOWN,
            100f,
            100f,
        )
        windows.single().touch(
            MotionEvent.ACTION_UP,
            100f,
            100f,
        )

        assertEquals(
            View.VISIBLE,
            buttons.visibility,
        )
    }

    private fun View.touch(action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(
            now,
            now,
            action,
            x,
            y,
            0,
        )
        dispatchTouchEvent(event)
        event.recycle()
    }
}
