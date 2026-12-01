package dev.anilbeesetti.nextplayer.feature.player.service

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/** Bluetooth outputs add their own latency, so each one gets its own remembered audio delay. */
private val BLUETOOTH_OUTPUT_TYPES = setOf(
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_HEARING_AID,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
)

/** Reports the name of the Bluetooth device audio plays through, or null for none. */
internal class BluetoothOutputTracker(
    context: Context,
    private val onChange: (deviceName: String?) -> Unit,
) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    var deviceName: String? = currentDeviceName()
        private set

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refresh()

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refresh()
    }

    fun start() {
        audioManager.registerAudioDeviceCallback(
            callback,
            handler,
        )
    }

    fun stop() {
        audioManager.unregisterAudioDeviceCallback(callback)
    }

    private fun refresh() {
        val name = currentDeviceName()
        if (name == deviceName) return
        deviceName = name
        onChange(name)
    }

    private fun currentDeviceName(): String? = audioManager
        .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .firstOrNull { it.type in BLUETOOTH_OUTPUT_TYPES }
        ?.productName
        ?.toString()
        ?.takeIf { it.isNotBlank() }
}
