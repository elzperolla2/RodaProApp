package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.domain.rides.RobotRuntimeController
import com.example.domain.rides.RobotRuntimeState
import com.example.domain.rides.RobotUnlockConfirmationPolicy
import com.example.ui.components.HARD_LOCK_BANNER_TEXT
import com.example.ui.components.RobotHardLockBanner
import com.example.ui.theme.RodaNorteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h824dp-xxxhdpi")
class HardLockAndUnlockSafetyTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun lockedState(platformName: String = "inDrive"): RobotRuntimeState = RobotRuntimeState(
        isHardLocked = true,
        lockedPlatformId = "indrive",
        lockedPlatformName = platformName,
        lockedAtMillis = 1_700_000_000_000L
    )

    @Test
    fun `compact Hard-Lock banner fits S23 Ultra 384x824dp with fontScale 1_15 without overlap or long text`() {
        var unlocked = false
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.15f)) {
                RodaNorteTheme {
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                        RobotHardLockBanner(
                            runtime = lockedState("inDrive"),
                            onUnlockClick = { unlocked = true }
                        )
                    }
                }
            }
        }

        val banner = composeRule.onNodeWithTag("robot_hard_lock_banner").assertIsDisplayed()
        composeRule.onNodeWithText(HARD_LOCK_BANNER_TEXT).assertIsDisplayed()
        composeRule.onNodeWithText("Destravar", useUnmergedTree = true).assertIsDisplayed()

        // Não deve exibir nome da plataforma nem texto explicativo longo.
        composeRule.onNodeWithText("inDrive", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("liberar novas leituras", substring = true).assertDoesNotExist()

        val bannerBounds = banner.getUnclippedBoundsInRoot()
        val heightDp = bannerBounds.bottom - bannerBounds.top
        assertTrue("Faixa Hard-Lock deve ser fina e compacta (<= 64dp), mas teve $heightDp", heightDp <= 64.dp)

        val textBounds = composeRule.onNodeWithText(HARD_LOCK_BANNER_TEXT).getUnclippedBoundsInRoot()
        val buttonBounds = composeRule.onNodeWithTag("robot_unlock_button").getUnclippedBoundsInRoot()
        assertTrue(
            "Texto ($textBounds) não pode sobrepor o botão Destravar ($buttonBounds)",
            textBounds.right <= buttonBounds.left + 1.dp
        )
        assertFalse(unlocked)
    }

    @Test
    fun `tapping Destravar opens 5s confirmation dialog without unlocking immediately`() {
        var unlockCount = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                RobotHardLockBanner(
                    runtime = lockedState(),
                    onUnlockClick = { unlockCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("robot_unlock_button").performClick()
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("robot_unlock_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Deseja destravar o robô?").assertIsDisplayed()
        composeRule.onNodeWithTag("unlock_confirm_countdown").assertIsDisplayed()
        composeRule.onNodeWithText("5s").assertIsDisplayed()
        composeRule.onNodeWithText("Sim").assertIsDisplayed()
        composeRule.onNodeWithText("Não").assertIsDisplayed()
        assertEquals(0, unlockCount)
    }

    @Test
    fun `tapping Sim within 5 seconds unlocks robot`() {
        var unlockCount = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                RobotHardLockBanner(
                    runtime = lockedState(),
                    onUnlockClick = { unlockCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("robot_unlock_button").performClick()
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(2_050L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("3s").assertIsDisplayed()
        assertEquals(0, unlockCount)

        composeRule.onNodeWithTag("unlock_confirm_yes_button").performClick()
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()

        assertEquals(1, unlockCount)
        composeRule.onNodeWithTag("robot_unlock_confirm_dialog").assertDoesNotExist()
    }

    @Test
    fun `tapping Nao closes dialog and keeps robot locked`() {
        var unlockCount = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                RobotHardLockBanner(
                    runtime = lockedState(),
                    onUnlockClick = { unlockCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("robot_unlock_button").performClick()
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("unlock_confirm_no_button").performClick()
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()

        assertEquals(0, unlockCount)
        composeRule.onNodeWithTag("robot_unlock_confirm_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("robot_hard_lock_banner").assertIsDisplayed()
    }

    @Test
    fun `5 second timeout closes dialog and NEVER unlocks robot`() {
        var unlockCount = 0
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RodaNorteTheme {
                RobotHardLockBanner(
                    runtime = lockedState(),
                    onUnlockClick = { unlockCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("robot_unlock_button").performClick()
        composeRule.mainClock.advanceTimeBy(5_500L)
        composeRule.waitForIdle()

        assertEquals(0, unlockCount)
        composeRule.onNodeWithTag("robot_unlock_confirm_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("robot_hard_lock_banner").assertIsDisplayed()
    }

    @Test
    fun `unlock policy rejects confirmYes after expiration and keeps locked on dismiss`() {
        var state = RobotUnlockConfirmationPolicy.open("LOCK")
        assertTrue(state.isVisible)
        assertEquals(5, state.remainingSeconds)

        repeat(4) {
            val (next, result) = RobotUnlockConfirmationPolicy.tickSecond(state)
            state = next
            assertEquals(RobotUnlockConfirmationPolicy.TickResult.COUNTING, result)
        }
        val (expired, timeoutResult) = RobotUnlockConfirmationPolicy.tickSecond(state)
        assertEquals(RobotUnlockConfirmationPolicy.TickResult.TIMED_OUT_KEEP_LOCKED, timeoutResult)
        assertFalse(expired.isVisible)

        val (_, shouldUnlockAfterTimeout) = RobotUnlockConfirmationPolicy.confirmYes(expired)
        assertFalse(shouldUnlockAfterTimeout)

        val dismissed = RobotUnlockConfirmationPolicy.dismissKeepLocked()
        assertFalse(dismissed.isVisible)
        assertFalse(RobotUnlockConfirmationPolicy.confirmYes(dismissed).second)
    }

    @Test
    fun `beginRide locks automatically and endRide or restart restore NEVER auto-unlock`() {
        RobotRuntimeController.forceUnlock("setup")
        assertFalse(RobotRuntimeController.isBlockedByHardLock())

        RobotRuntimeController.beginRide(
            platformId = "indrive",
            platformName = "inDrive",
            fareBrl = 18.50,
            originText = "Centro",
            destinationText = "Bairro X"
        )
        assertTrue(RobotRuntimeController.isBlockedByHardLock())

        // Fim de corrida / troca de tela não pode destravar.
        RobotRuntimeController.endRide()
        assertTrue(RobotRuntimeController.isBlockedByHardLock())

        // Reinício de serviço/app com snapshot restaurado continua travado.
        val snap = RobotRuntimeController.snapshotLock()
        RobotRuntimeController.forceUnlock("simula restart em memória")
        RobotRuntimeController.restoreLock(snap)
        assertTrue(RobotRuntimeController.isBlockedByHardLock())

        // Somente confirmação explícita manual libera.
        RobotRuntimeController.forceUnlock("Confirmação manual Sim")
        assertFalse(RobotRuntimeController.isBlockedByHardLock())
    }
}
