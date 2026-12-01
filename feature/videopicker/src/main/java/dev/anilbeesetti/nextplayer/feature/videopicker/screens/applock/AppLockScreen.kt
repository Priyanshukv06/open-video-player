package dev.anilbeesetti.nextplayer.feature.videopicker.screens.applock

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.vault.VaultPinContent
import org.koin.compose.viewmodel.koinViewModel

/** Shown instead of the app until the vault PIN or a fingerprint unlocks it; back leaves the app. */
@Composable
fun AppLockScreen(onUnlocked: () -> Unit, onExit: () -> Unit) {
    val viewModel = koinViewModel<AppLockViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnUnlocked by rememberUpdatedState(onUnlocked)
    LaunchedEffect(state.unlocked) {
        if (state.unlocked) currentOnUnlocked()
    }
    BackHandler(onBack = onExit)

    VaultPinContent(
        title = stringResource(R.string.enter_vault_pin),
        description = stringResource(R.string.app_lock_pin_description),
        pinErrorCount = state.pinErrorCount,
        errorMessage = stringResource(R.string.incorrect_pin),
        onSubmit = viewModel::submitPin,
        onNavigateUp = onExit,
        onBiometricAuthenticated = viewModel::onBiometricAuthenticated.takeIf {
            state.biometricEnabled
        },
    )
}
