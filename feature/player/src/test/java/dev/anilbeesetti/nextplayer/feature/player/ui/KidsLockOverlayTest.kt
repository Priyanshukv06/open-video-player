package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KidsLockOverlayTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun holdingTwoFingersForThreeSecondsUnlocks() {
        var unlocked = false
        composeRule.setContent {
            KidsLockOverlay(
                onUnlock = { unlocked = true },
                modifier = Modifier.testTag(LOCK_TAG),
            )
        }
        // Waiting for idle would otherwise run the unlock timeout straight away.
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithTag(LOCK_TAG).performTouchInput {
            down(
                0,
                center,
            )
            down(
                1,
                center + Offset(
                    100f,
                    0f,
                ),
            )
        }
        composeRule.mainClock.advanceTimeBy(3_200)

        composeRule.runOnIdle { assertTrue(unlocked) }
        composeRule.onNodeWithTag(LOCK_TAG).performTouchInput {
            up(1)
            up(0)
        }
    }

    @Test
    fun shortHoldOrOneFingerDoesNotUnlock() {
        var unlocked = false
        composeRule.setContent {
            KidsLockOverlay(
                onUnlock = { unlocked = true },
                modifier = Modifier.testTag(LOCK_TAG),
            )
        }
        // Waiting for idle would otherwise run the unlock timeout straight away.
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithTag(LOCK_TAG).performTouchInput {
            down(
                0,
                center,
            )
            down(
                1,
                center + Offset(
                    100f,
                    0f,
                ),
            )
        }
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithTag(LOCK_TAG).performTouchInput {
            up(1)
            up(0)
        }
        composeRule.onNodeWithTag(LOCK_TAG).performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(5_000)
        composeRule.onNodeWithTag(LOCK_TAG).performTouchInput { up() }

        composeRule.runOnIdle { assertFalse(unlocked) }
    }

    @Test
    fun touchesNeverReachThePlayerBelow() {
        var clicked = false
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable { clicked = true },
                )
                KidsLockOverlay(
                    onUnlock = {},
                    modifier = Modifier.testTag(LOCK_TAG),
                )
            }
        }

        composeRule.onNodeWithTag(LOCK_TAG).performClick()

        composeRule.runOnIdle { assertFalse(clicked) }
    }

    private companion object {
        const val LOCK_TAG = "kids_lock"
    }
}
