package com.mypurse.vault

import com.mypurse.vault.data.CardValidation
import com.mypurse.vault.data.VaultRepository
import com.mypurse.vault.data.readableSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChallengerRegressionTest {

    @Test
    fun cardValidation_rejectsWhitespaceOnlyRequiredFieldsAndBoundaryLengths() {
        assertNotNull(CardValidation.error("   ", "Bank", "Holder", "", ""))
        assertNotNull(CardValidation.error("Title", " \t ", "Holder", "", ""))
        assertNotNull(CardValidation.error("Title", "Bank", "\n  ", "", ""))

        // 11 and 20 digits must fail; 12 and 19 digits must pass
        assertNotNull(CardValidation.error("Title", "Bank", "Holder", "1".repeat(11), ""))
        assertNull(CardValidation.error("Title", "Bank", "Holder", "1".repeat(12), ""))
        assertNull(CardValidation.error("Title", "Bank", "Holder", "1".repeat(19), ""))
        assertNotNull(CardValidation.error("Title", "Bank", "Holder", "1".repeat(20), ""))

        // Month 00 and 13 must fail; 01..12 and historical/future YY allowed
        assertNotNull(CardValidation.error("Title", "Bank", "Holder", "", "00/30"))
        assertNotNull(CardValidation.error("Title", "Bank", "Holder", "", "13/30"))
        assertNotNull(CardValidation.error("Title", "Bank", "Holder", "", "1/30"))
        assertNotNull(CardValidation.error("Title", "Bank", "Holder", "", "12/3"))
        assertNull(CardValidation.error("Title", "Bank", "Holder", "", "01/00"))
        assertNull(CardValidation.error("Title", "Bank", "Holder", "", "12/99"))
    }

    @Test
    fun cvvValidation_enforcesNetworkLengthsAndRejectsWhitespace() {
        assertNull(CardValidation.cvvError("", "Visa"))
        assertNotNull(CardValidation.cvvError("   ", "Visa"))
        assertNotNull(CardValidation.cvvError("12", "Visa"))
        assertNull(CardValidation.cvvError("123", "visa"))
        assertNotNull(CardValidation.cvvError("1234", "Mastercard"))
        assertNotNull(CardValidation.cvvError("1234", "RuPay"))

        assertNotNull(CardValidation.cvvError("12", "Amex"))
        assertNull(CardValidation.cvvError("123", "Amex"))
        assertNull(CardValidation.cvvError("1234", "American Express"))
        assertNotNull(CardValidation.cvvError("12345", "Amex"))
        assertNull(CardValidation.cvvError("1234", "Other"))
        assertNotNull(CardValidation.cvvError("12a4", "Other"))
    }

    @Test
    fun detectMime_handlesPartialHeadersJpegVariantsAndNonWebpRiff() {
        // 1-byte and partial headers
        assertEquals("", VaultRepository.detectMime(byteArrayOf(0x25), 1))
        assertEquals("", VaultRepository.detectMime("%PDF".toByteArray(Charsets.US_ASCII), 4))
        assertEquals("application/pdf", VaultRepository.detectMime("%PDF-1.4".toByteArray(Charsets.US_ASCII), 5))

        val pngHeader = byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10)
        assertEquals("", VaultRepository.detectMime(pngHeader, 7))
        assertEquals("image/png", VaultRepository.detectMime(pngHeader, 8))

        // RIFF without WEBP or 11-byte RIFF
        assertEquals("", VaultRepository.detectMime("RIFF1234WEB".toByteArray(Charsets.US_ASCII), 11))
        assertEquals("", VaultRepository.detectMime("RIFF1234WAVE".toByteArray(Charsets.US_ASCII), 12))
        assertEquals("image/webp", VaultRepository.detectMime("RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII), 12))

        // JPEG marker variants (JFIF E0, Exif E1, DQT DB, Adobe EE)
        listOf(0xE0, 0xE1, 0xDB, 0xEE).forEach { marker ->
            val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), marker.toByte())
            assertEquals("image/jpeg", VaultRepository.detectMime(jpeg, jpeg.size))
        }
        assertEquals("", VaultRepository.detectMime(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x00), 3))
    }

    @Test
    fun documentTitle_handlesDotsWhitespaceAndLongNames() {
        assertEquals("Document", VaultRepository.documentTitle(".pdf"))
        assertEquals("Document", VaultRepository.documentTitle("   .png"))
        assertEquals("..", VaultRepository.documentTitle("..."))
        assertEquals("NoExtension", VaultRepository.documentTitle("  NoExtension  "))
        assertEquals("b".repeat(100), VaultRepository.documentTitle("   ${"b".repeat(150)}.pdf"))
    }

    @Test
    fun readableSize_formatsBoundaryBytesCorrectly() {
        assertEquals("0 B", readableSize(0))
        assertEquals("1023 B", readableSize(1023))
        assertEquals("1.0 KB", readableSize(1024))
        assertEquals("1.0 MB", readableSize(1048576))
    }

    @Test
    fun uiMessage_explicitIdsAndFlagsPreserveContract() {
        val m1 = UiMessage(id = 1L, text = "Same error", isError = true)
        val m2 = UiMessage(id = 2L, text = "Same error", isError = true)
        assertNotEquals(m1.id, m2.id)
        assertEquals("Same error", m1.text)
        assertFalse(UiMessage(text = "Saved").isError)
    }
}
