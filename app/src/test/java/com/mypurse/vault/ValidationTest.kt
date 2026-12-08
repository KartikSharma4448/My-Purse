package com.mypurse.vault

import com.mypurse.vault.data.CardValidation
import com.mypurse.vault.data.VaultRepository
import org.junit.Assert.*
import org.junit.Test

class ValidationTest {
    @Test fun optionalCardNumberAndExpiryAreAccepted() {
        assertNull(CardValidation.error("Travel", "Bank", "Holder", "", ""))
    }

    @Test fun malformedCardDetailsAreRejected() {
        assertNotNull(CardValidation.error("Travel", "Bank", "Holder", "123abc", "12/30"))
        assertNotNull(CardValidation.error("Travel", "Bank", "Holder", "4242424242424242", "13/30"))
        assertNotNull(CardValidation.error("", "Bank", "Holder", "", ""))
        assertNull(CardValidation.error("Travel", "Bank", "Holder", "4242424242424242", "12/30"))
    }

    @Test fun cvvValidationRespectsNetworkRules() {
        assertNull(CardValidation.cvvError("", "Visa"))
        assertNull(CardValidation.cvvError("123", "Visa"))
        assertNull(CardValidation.cvvError("123", "Mastercard"))
        assertNull(CardValidation.cvvError("123", "RuPay"))
        assertNotNull(CardValidation.cvvError("1234", "Visa"))
        assertNotNull(CardValidation.cvvError("1234", "Mastercard"))
        assertNotNull(CardValidation.cvvError("1234", "RuPay"))
        assertNull(CardValidation.cvvError("123", "Amex"))
        assertNull(CardValidation.cvvError("1234", "Amex"))
        assertNull(CardValidation.cvvError("1234", "Other"))
        assertNull(CardValidation.cvvError("1234"))
        assertNotNull(CardValidation.cvvError("12", "Amex"))
        assertNotNull(CardValidation.cvvError("12345", "Amex"))
        assertNotNull(CardValidation.cvvError("12a", "Visa"))
    }

    @Test fun fileContentDeterminesAcceptedType() {
        val pdf = "%PDF-1.7____".toByteArray()
        assertEquals("application/pdf", VaultRepository.detectMime(pdf, pdf.size))
        assertEquals("", VaultRepository.detectMime("not a pdf___".toByteArray(), 12))
        assertEquals("", VaultRepository.detectMime(byteArrayOf(), 0))
        assertEquals(
            "image/png",
            VaultRepository.detectMime(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10), 8)
        )
        assertEquals(
            "image/jpeg",
            VaultRepository.detectMime(byteArrayOf(255.toByte(), 216.toByte(), 255.toByte(), 224.toByte()), 4)
        )
        val webp = "RIFF1234WEBP".toByteArray(Charsets.US_ASCII)
        assertEquals("image/webp", VaultRepository.detectMime(webp, webp.size))

        // Short/partial headers must not match
        assertEquals("", VaultRepository.detectMime("%PDF".toByteArray(), 4))
        assertEquals("", VaultRepository.detectMime(byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26), 7))
        assertEquals("", VaultRepository.detectMime(byteArrayOf(255.toByte(), 216.toByte()), 2))
        assertEquals("", VaultRepository.detectMime("RIFF1234WEB".toByteArray(Charsets.US_ASCII), 11))
    }

    @Test fun documentTitleFallsBackWhenBasenameIsBlank() {
        assertEquals("statement", VaultRepository.documentTitle("statement.pdf"))
        assertEquals("tax.2025.final", VaultRepository.documentTitle("tax.2025.final.pdf"))
        assertEquals("Passport", VaultRepository.documentTitle("Passport"))
        assertEquals("Document", VaultRepository.documentTitle(".pdf"))
        assertEquals("Document", VaultRepository.documentTitle("   .png"))
        assertEquals("Document", VaultRepository.documentTitle(""))
        assertEquals("Document", VaultRepository.documentTitle("   "))
        assertEquals(100, VaultRepository.documentTitle("${"a".repeat(150)}.pdf").length)
    }

    @Test fun uiMessagesHaveDistinctIds() {
        val first = UiMessage(text = "First")
        val second = UiMessage(text = "Second")
        assertNotEquals(first.id, second.id)
    }
}
