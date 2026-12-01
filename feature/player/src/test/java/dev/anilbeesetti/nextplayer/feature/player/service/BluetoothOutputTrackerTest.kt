package dev.anilbeesetti.nextplayer.feature.player.service

import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BluetoothOutputTrackerTest {

    private val context = RuntimeEnvironment.getApplication()
    private val audioManager = shadowOf(context.getSystemService(AudioManager::class.java))

    @Test
    fun reportsBluetoothOutputsAsTheyConnectAndDisconnect() {
        val changes = mutableListOf<String?>()
        val tracker = BluetoothOutputTracker(context) { changes += it }
        tracker.start()
        val buds = output(
            type = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            name = "Buds",
        )

        audioManager.addOutputDevice(
            buds,
            true,
        )
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(
            "Buds",
            tracker.deviceName,
        )

        audioManager.removeOutputDevice(
            buds,
            true,
        )
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(tracker.deviceName)
        assertEquals(
            listOf(
                "Buds",
                null,
            ),
            changes,
        )
        tracker.stop()
    }

    @Test
    fun ignoresWiredOutputs() {
        audioManager.addOutputDevice(
            output(
                type = AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                name = "Wired",
            ),
            false,
        )

        assertNull(BluetoothOutputTracker(context) {}.deviceName)
    }

    private fun output(type: Int, name: String): AudioDeviceInfo =
        mock(AudioDeviceInfo::class.java).also {
            `when`(it.type).thenReturn(type)
            `when`(it.isSink).thenReturn(true)
            `when`(it.productName).thenReturn(name)
        }
}
