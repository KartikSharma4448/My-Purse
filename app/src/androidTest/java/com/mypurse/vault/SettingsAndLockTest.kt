package com.mypurse.vault

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.mypurse.vault.data.VaultCard
import com.mypurse.vault.data.VaultDocument
import com.mypurse.vault.data.readableSize
import com.mypurse.vault.ui.LockOnBackground
import com.mypurse.vault.ui.PurseTheme
import com.mypurse.vault.ui.SettingsSheet
import com.mypurse.vault.ui.VaultPreferences
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class SettingsAndLockTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun settingsSheetDisplaysStorageCountsAndPrivacyPolicy() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = (context.applicationContext as PurseApplication).repository
        val prefs = VaultPreferences(context)
        val fixtureDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val pngFile = File(fixtureDir, "Settings Doc.png")
        val bmp = Bitmap.createBitmap(320, 400, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            Canvas(this).drawText("Settings Doc", 30f, 70f, Paint().apply { textSize = 24f; color = Color.DKGRAY })
        }
        pngFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val card = VaultCard(
            id = UUID.randomUUID().toString(),
            title = "Settings Card",
            bank = "Vault Bank",
            holder = "Test User",
            number = "4242424242424242",
            expiry = "12/30"
        )
        var doc: VaultDocument? = null
        try {
            runBlocking {
                prefs.setLock(false)
                repo.save(card)
                doc = repo.import(FileProvider.getUriForFile(context, "${context.packageName}.files", pngFile), "Personal")
            }
            val importedDoc = doc!!

            ActivityScenario.launch(MainActivity::class.java).use {
                waitForDashboard()
                compose.onNodeWithContentDescription("Settings").performClick()

                compose.waitUntil(10000) {
                    compose.onAllNodesWithText("Encrypted vault size").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText("Settings").assertIsDisplayed()
                compose.onNodeWithText("Security").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("App lock").performScrollTo().assertIsDisplayed()
                val lockSwitch = SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)
                compose.waitUntil(10_000) {
                    compose.onAllNodes(lockSwitch and isEnabled()).fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNode(lockSwitch)
                    .assertIsEnabled()
                    .assertIsOff()
                compose.onNodeWithText("Screenshot protection").performScrollTo().assertIsDisplayed()

                compose.onNodeWithText("Storage").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("Encrypted vault size").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText(readableSize(importedDoc.size)).performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("1 cards · 1 documents").performScrollTo().assertIsDisplayed()

                compose.onNodeWithText("About").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("My Purse ${BuildConfig.VERSION_NAME}").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("Privacy policy").performScrollTo().performClick()

                compose.onNodeWithText("My Purse Privacy Policy", substring = true).assertExists()
                compose.onNodeWithText("Retention and deletion", substring = true).assertExists()
                compose.onNodeWithText("Done").performClick()
                compose.onNodeWithText("Retention and deletion", substring = true).assertDoesNotExist()
                compose.onNodeWithText("Settings").assertIsDisplayed()

                compose.onNodeWithContentDescription("Close settings").performClick()
                compose.onNodeWithText("Encrypted vault size").assertDoesNotExist()
            }
        } finally {
            runBlocking {
                prefs.setLock(false)
                repo.dao.card(card.id)?.let { repo.delete(it) }
                doc?.let { repo.dao.document(it.id)?.let { latest -> repo.delete(latest) } }
            }
            pngFile.delete()
        }
    }

    @Test fun appLockColdStartHidesVaultBehindUnlockScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = (context.applicationContext as PurseApplication).repository
        val prefs = VaultPreferences(context)
        val card = VaultCard(
            id = UUID.randomUUID().toString(),
            title = "Hidden Vault Card",
            bank = "Secret Bank",
            holder = "Test User",
            number = "4242424242424242",
            expiry = "12/30"
        )
        try {
            runBlocking {
                repo.save(card)
                prefs.setLock(true)
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(25000) {
                    compose.onAllNodesWithContentDescription("Add card").assertCountEquals(0)
                    compose.onAllNodesWithText("Offline Vault").assertCountEquals(0)
                    compose.onAllNodesWithContentDescription("Card Hidden Vault Card, Secret Bank").assertCountEquals(0)

                    val skipNodes = compose.onAllNodesWithContentDescription("Skip intro").fetchSemanticsNodes()
                    val lockedNodes = compose.onAllNodesWithContentDescription("Locked vault").fetchSemanticsNodes()
                    skipNodes.isNotEmpty() || lockedNodes.isNotEmpty()
                }
                if (compose.onAllNodesWithContentDescription("Skip intro").fetchSemanticsNodes().isNotEmpty()) {
                    runCatching { compose.onNodeWithContentDescription("Skip intro").performClick() }
                }

                val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                val biometricReady = BiometricManager.from(context).canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                ) == BiometricManager.BIOMETRIC_SUCCESS

                if (keyguard?.isDeviceSecure != true && !biometricReady) {
                    compose.waitUntil(15000) {
                        compose.onAllNodesWithText("Protected on this device").fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onNodeWithContentDescription("Locked vault").assertIsDisplayed()
                    compose.onNodeWithText("Protected on this device").assertIsDisplayed()
                    compose.onNodeWithText("Unlock").assertIsDisplayed()
                    compose.onNodeWithText("Set up a screen lock or biometric in Android settings first.", substring = true)
                        .assertIsDisplayed()
                }
                compose.onAllNodesWithContentDescription("Add card").assertCountEquals(0)
                compose.onAllNodesWithContentDescription("Card Hidden Vault Card, Secret Bank").assertCountEquals(0)
            }
        } finally {
            runBlocking {
                prefs.setLock(false)
                repo.dao.card(card.id)?.let { repo.delete(it) }
            }
        }
    }

    @Test fun settingsSheetClearsSuppressLockViaOnAfterAuthWhenAuthFinishesWithoutOnStop() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = VaultPreferences(context)
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val biometricReady = BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
        if (keyguard?.isDeviceSecure == true || biometricReady) return

        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = registry
        }
        var suppressLock by mutableStateOf(false)
        var beforeAuthCount = 0
        var afterAuthCount = 0
        var lockCount = 0

        try {
            runBlocking { prefs.setLock(true) }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    owner.registry.currentState = Lifecycle.State.RESUMED
                    activity.setContent {
                        PurseTheme {
                            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                                LockOnBackground(
                                    enabled = true,
                                    suppressLock = suppressLock,
                                    onClearSuppress = { suppressLock = false },
                                    onLock = { lockCount++ }
                                )
                                SettingsSheet(
                                    prefs = prefs,
                                    activity = activity,
                                    bytes = 0L,
                                    cards = 0,
                                    documents = 0,
                                    onBeforeAuth = {
                                        beforeAuthCount++
                                        suppressLock = true
                                    },
                                    onAfterAuth = {
                                        afterAuthCount++
                                        suppressLock = false
                                    },
                                    onAuthenticated = {},
                                    onClose = {}
                                )
                            }
                        }
                    }
                }

                val lockSwitch = SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)
                compose.waitUntil(10_000) {
                    compose.onAllNodes(lockSwitch and isOn() and isEnabled()).fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNode(lockSwitch).assertIsOn().performClick()
                compose.waitForIdle()

                assertEquals(1, beforeAuthCount)
                assertEquals(1, afterAuthCount)
                assertFalse(suppressLock)

                scenario.onActivity {
                    owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                    owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                }
                compose.waitForIdle()
                assertEquals(1, lockCount)
            }
        } finally {
            runBlocking { prefs.setLock(false) }
        }
    }

    @Test fun dismissMessageIgnoresStaleIdAndClearsMatchingId() {
        val app = ApplicationProvider.getApplicationContext<PurseApplication>()
        val repo = app.repository
        lateinit var vm: VaultViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            vm = VaultViewModel(app)
        }
        val card = VaultCard(
            id = UUID.randomUUID().toString(),
            title = "VM Message Card",
            bank = "Vault Bank",
            holder = "Test User",
            number = "4242424242424242",
            expiry = "12/30"
        )
        try {
            compose.waitUntil(15_000) { vm.state.value.ready }
            vm.save(card)
            compose.waitUntil(10_000) { vm.state.value.uiMessage?.text == "Card saved" }
            val firstMessage = vm.state.value.uiMessage!!

            vm.toggleFavorite(card)
            compose.waitUntil(10_000) {
                val current = vm.state.value.uiMessage
                current != null && current.id != firstMessage.id
            }
            val secondMessage = vm.state.value.uiMessage!!
            assertEquals("Added to favorites", secondMessage.text)
            assertTrue(secondMessage.id != firstMessage.id)

            vm.dismissMessage(firstMessage.id)
            assertEquals(secondMessage, vm.state.value.uiMessage)

            vm.dismissMessage(secondMessage.id)
            assertNull(vm.state.value.uiMessage)
        } finally {
            runBlocking { repo.dao.card(card.id)?.let { repo.delete(it) } }
        }
    }

    private fun waitForDashboard() {
        compose.waitUntil(25000) {
            compose.onAllNodesWithContentDescription("Settings").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithContentDescription("Skip intro").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithContentDescription("Skip intro").fetchSemanticsNodes().isNotEmpty()) {
            runCatching { compose.onNodeWithContentDescription("Skip intro").performClick() }
        }
        compose.waitUntil(25000) {
            compose.onAllNodesWithContentDescription("Settings").fetchSemanticsNodes().isNotEmpty()
        }
    }
}

class LockOnBackgroundTest {
    @get:Rule val compose = createComposeRule()

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    @Test fun lockOnBackgroundSuppressesOnceOnStopAndLocksOnNextStop() {
        val owner = TestOwner()
        var enabled by mutableStateOf(true)
        var suppressLock by mutableStateOf(true)
        var lockCount = 0
        var clearCount = 0

        compose.runOnUiThread {
            owner.registry.currentState = Lifecycle.State.RESUMED
        }
        compose.setContent {
            PurseTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    LockOnBackground(
                        enabled = enabled,
                        suppressLock = suppressLock,
                        onClearSuppress = {
                            clearCount++
                            suppressLock = false
                        },
                        onLock = { lockCount++ }
                    )
                }
            }
        }
        compose.waitForIdle()

        // First ON_STOP while suppressLock == true: clears suppression, does not lock.
        compose.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        compose.waitForIdle()
        assertEquals(1, clearCount)
        assertFalse(suppressLock)
        assertEquals(0, lockCount)

        // Second ON_STOP with suppressLock == false: locks the vault.
        compose.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        compose.waitForIdle()
        assertEquals(1, lockCount)
        assertEquals(1, clearCount)

        // Updating suppressLock dynamically is honored via rememberUpdatedState.
        suppressLock = true
        compose.waitForIdle()
        compose.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        compose.waitForIdle()
        assertEquals(2, clearCount)
        assertFalse(suppressLock)
        assertEquals(1, lockCount)

        // When App Lock is disabled, ON_STOP never locks.
        enabled = false
        compose.waitForIdle()
        compose.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        compose.waitForIdle()
        assertEquals(1, lockCount)
    }

    @Test fun onAfterAuthClearsSuppressionSoSubsequentStopLocksVault() {
        val owner = TestOwner()
        var suppressLock by mutableStateOf(false)
        var lockCount = 0

        compose.runOnUiThread {
            owner.registry.currentState = Lifecycle.State.RESUMED
        }
        compose.setContent {
            PurseTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    LockOnBackground(
                        enabled = true,
                        suppressLock = suppressLock,
                        onClearSuppress = { suppressLock = false },
                        onLock = { lockCount++ }
                    )
                }
            }
        }
        compose.waitForIdle()

        // Simulate onBeforeAuth -> onAfterAuth completing without ON_STOP (e.g., overlay prompt).
        suppressLock = true
        compose.waitForIdle()
        suppressLock = false
        compose.waitForIdle()

        compose.runOnUiThread {
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        compose.waitForIdle()
        assertEquals(1, lockCount)
    }
}
