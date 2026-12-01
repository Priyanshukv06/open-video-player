package dev.anilbeesetti.nextplayer.feature.videopicker.screens.applock

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.VaultPinRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

/** Checks the vault PIN, or a fingerprint when the vault allows it, before the app opens. */
@KoinViewModel
class AppLockViewModel(private val vaultPinRepository: VaultPinRepository) : ViewModel() {

    private val stateInternal = MutableStateFlow(value = AppLockUiState())
    val state: StateFlow<AppLockUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            // Without a PIN there is nothing to check against, so the lock can't hold anything back.
            if (!vaultPinRepository.hasPinSet()) {
                stateInternal.update { it.copy(unlocked = true) }
                return@launch
            }
            val biometricEnabled = vaultPinRepository.isBiometricEnabled()
            stateInternal.update { it.copy(biometricEnabled = biometricEnabled) }
        }
    }

    fun submitPin(pin: String) {
        viewModelScope.launch {
            val isValid = vaultPinRepository.verifyPin(pin = pin)
            stateInternal.update {
                if (isValid) {
                    it.copy(unlocked = true)
                } else {
                    it.copy(
                        pinErrorCount =
                            it.pinErrorCount + 1,
                    )
                }
            }
        }
    }

    fun onBiometricAuthenticated() {
        if (stateInternal.value.biometricEnabled) stateInternal.update { it.copy(unlocked = true) }
    }
}

@Stable
data class AppLockUiState(
    val biometricEnabled: Boolean = false,
    val pinErrorCount: Int = 0,
    val unlocked: Boolean = false,
)
