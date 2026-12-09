package com.mypurse.vault.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultPreferencesTest {
    @Test
    fun missingConsentPreferenceRequiresConsent() {
        assertFalse(localVaultConsentAcceptedOrDefault(null))
    }

    @Test
    fun savedConsentValueIsPreserved() {
        assertTrue(localVaultConsentAcceptedOrDefault(true))
        assertFalse(localVaultConsentAcceptedOrDefault(false))
    }
}
