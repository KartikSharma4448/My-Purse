package com.mypurse.vault

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.mypurse.vault.ui.ImportDialog
import com.mypurse.vault.ui.LocalVaultConsentScreen
import com.mypurse.vault.ui.PrivacyPolicyButton
import com.mypurse.vault.ui.PurseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PrivacyPolicyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun firstUseConsentRequiresAnExplicitChoice() {
        var accepted = false
        var declined = false
        compose.setContent {
            PurseTheme {
                LocalVaultConsentScreen(
                    onAccept = { accepted = true },
                    onDecline = { declined = true }
                )
            }
        }

        compose.onNodeWithText("Agree and continue").assertIsNotEnabled()
        compose.onNodeWithText("Decline and exit").performClick()
        assertTrue(declined)
        assertFalse(accepted)

        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)).performClick()
        compose.onNodeWithText("Agree and continue").assertIsEnabled().performClick()
        assertTrue(accepted)
    }

    @Test fun fullPolicyIsAvailableOfflineAndDismisses() {
        compose.setContent { MaterialTheme { PrivacyPolicyButton() } }
        compose.onNodeWithText("Privacy policy").performClick()
        compose.onNodeWithText("My Purse Privacy Policy", substring = true).assertExists()
        compose.onNodeWithText("kartikuma9261@gmail.com", substring = true).assertExists()
        compose.onNodeWithText("Retention and deletion", substring = true).assertExists()
        compose.onNodeWithText("has no Internet permission", substring = true).assertExists()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Retention and deletion", substring = true).assertDoesNotExist()
    }

    @Test fun documentImportKeepsCategoryAfterViewingPolicy() {
        compose.setContent { MaterialTheme { ImportDialog(onClose = {}, onImport = {}) } }
        compose.onNodeWithText("Certificates").performClick()
        compose.onNodeWithText("Privacy policy").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.onNode(isSelected() and hasAnySibling(hasText("Certificates")), useUnmergedTree = true).assertExists()
        compose.onAllNodes(isSelected()).assertCountEquals(1)
    }

    @Test fun documentImportShowsFileNameAndSubmitsSelectedCategory() {
        var importedCategory: String? = null
        compose.setContent {
            PurseTheme {
                ImportDialog(
                    fileName = "passport-scan.pdf",
                    onClose = {},
                    onImport = { importedCategory = it }
                )
            }
        }
        compose.onNodeWithText("passport-scan.pdf").assertIsDisplayed()
        compose.onNodeWithText("Identity").performClick()
        compose.onNodeWithText("Import").performClick()
        assertEquals("Identity", importedCategory)
    }
}
