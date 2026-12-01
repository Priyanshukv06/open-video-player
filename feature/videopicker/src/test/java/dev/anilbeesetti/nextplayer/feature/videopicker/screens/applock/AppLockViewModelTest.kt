package dev.anilbeesetti.nextplayer.feature.videopicker.screens.applock

import dev.anilbeesetti.nextplayer.core.data.repository.VaultPinRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher = dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun wrongPinKeepsTheAppLockedAndRightPinOpensIt() = runTest(dispatcher.scheduler) {
        val viewModel = AppLockViewModel(pinRepository())
        advanceUntilIdle()

        viewModel.submitPin("0000")
        advanceUntilIdle()
        assertFalse(viewModel.state.value.unlocked)
        assertEquals(
            1,
            viewModel.state.value.pinErrorCount,
        )

        viewModel.submitPin("1234")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.unlocked)
    }

    @Test
    fun biometricsOnlyUnlockWhenTheVaultAllowsThem() = runTest(dispatcher.scheduler) {
        val withoutBiometrics = AppLockViewModel(pinRepository(biometricEnabled = false))
        advanceUntilIdle()
        withoutBiometrics.onBiometricAuthenticated()
        assertFalse(withoutBiometrics.state.value.unlocked)

        val withBiometrics = AppLockViewModel(pinRepository(biometricEnabled = true))
        advanceUntilIdle()
        withBiometrics.onBiometricAuthenticated()
        assertTrue(withBiometrics.state.value.unlocked)
    }

    @Test
    fun withoutAPinThereIsNothingToLock() = runTest(dispatcher.scheduler) {
        val viewModel = AppLockViewModel(pinRepository(hasPin = false))
        advanceUntilIdle()

        assertTrue(viewModel.state.value.unlocked)
    }

    private fun pinRepository(hasPin: Boolean = true, biometricEnabled: Boolean = false) =
        object : VaultPinRepository {
            override suspend fun hasPinSet(): Boolean = hasPin
            override suspend fun setPin(pin: String) = Unit
            override suspend fun verifyPin(pin: String): Boolean = pin == "1234"
            override suspend fun isBiometricEnabled(): Boolean = biometricEnabled
            override suspend fun setBiometricEnabled(enabled: Boolean) = Unit
            override suspend fun hasShownHideConfirmation(): Boolean = false
            override suspend fun setHideConfirmationShown() = Unit
        }
}
