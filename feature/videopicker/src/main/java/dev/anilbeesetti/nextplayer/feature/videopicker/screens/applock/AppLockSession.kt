package dev.anilbeesetti.nextplayer.feature.videopicker.screens.applock

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

/**
 * Whether the user has passed the app lock. It holds while the app is in use, the player included,
 * and locks again once the whole app has been in the background for [RELOCK_AFTER_MS].
 */
object AppLockSession {
    var isUnlocked by mutableStateOf(value = false)
        private set

    private var hiddenAtMs = 0L

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    hiddenAtMs = SystemClock.elapsedRealtime()
                }

                override fun onStart(owner: LifecycleOwner) {
                    val hiddenForMs = SystemClock.elapsedRealtime() - hiddenAtMs
                    if (hiddenAtMs != 0L && hiddenForMs >= RELOCK_AFTER_MS) isUnlocked = false
                }
            },
        )
    }

    fun unlock() {
        isUnlocked = true
    }
}

private const val RELOCK_AFTER_MS = 60_000L
