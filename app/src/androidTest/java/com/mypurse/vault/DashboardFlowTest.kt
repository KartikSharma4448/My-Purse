package com.mypurse.vault

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.mypurse.vault.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class DashboardFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun addCardAndBrowseImportedDocument() {
        waitForDashboard()
        compose.onNodeWithText("No cards yet").assertIsDisplayed()
        compose.onNodeWithText("Create your first card").assertIsDisplayed()
        screenshot("empty-cards")

        compose.onNodeWithText("Documents").performClick()
        compose.onNodeWithText("No documents yet").assertIsDisplayed()
        compose.onNodeWithText("Choose a document").assertIsDisplayed()
        compose.onNodeWithText("Cards").performClick()

        compose.onNodeWithContentDescription("Add card").performClick()
        compose.onNodeWithText("Card title").performScrollTo().performTextInput("Everyday")
        compose.onNodeWithText("Bank name").performScrollTo().performTextInput("Finaci")
        compose.onNodeWithText("RuPay").performScrollTo().performClick()
        compose.onNodeWithText("Holder name").performScrollTo().performTextInput("Demo Holder")
        compose.onNodeWithText("Card number (optional)").performScrollTo().performTextInput("4242424242424242")
        compose.onNodeWithText("4242 4242 4242 4242").assertExists()

        val expiryField = compose.onNodeWithText("Valid upto MM/YY")
        expiryField.performScrollTo().performTextInput("12")
        compose.onNodeWithText("12/").assertExists()
        expiryField.performTextInput("30")
        compose.onNodeWithText("12/30").assertExists()

        compose.onNodeWithText("CVV (back)").performScrollTo().performTextInput("123")
        compose.onNode(hasClickAction() and hasAnyDescendant(hasContentDescription("Selected color")))
            .onSiblings()[0]
            .performScrollTo()
            .performClick()

        compose.onNodeWithText("Save card").performScrollTo().performClick()
        compose.waitUntil(8000) { compose.onAllNodesWithText("Card saved").fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Card Everyday, Finaci").fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithContentDescription("Card Everyday, Finaci").performClick()
        compose.onNodeWithText("Everyday").assertIsDisplayed()
        compose.onNodeWithContentDescription("Show or hide number").performClick()
        screenshot("card-details")
        compose.onNodeWithText("4242 4242 4242 4242").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Flip card").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Show or hide CVV").performClick()
        compose.onNodeWithContentDescription("Back of Everyday").assertIsDisplayed()
        screenshot("bank-back")
        compose.onNodeWithContentDescription("Copy CVV").performScrollTo().performClick()
        compose.runOnIdle {
            val clipboard = compose.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            assertEquals("123", clipboard.primaryClip!!.getItemAt(0).text.toString())
            if (android.os.Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip()
        }
        compose.onNodeWithContentDescription("Close card details").performClick()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = (context.applicationContext as PurseApplication).repository
        val createdCard = runBlocking { repo.cards.first().first { it.title == "Everyday" && it.holder == "Demo Holder" } }
        assertNotEquals(0, createdCard.color)

        val extras = listOf(
            VaultCard(UUID.randomUUID().toString(), "Travel", "Finaci", "Demo Holder", "5555555555554444", "02/30", color = 1),
            VaultCard(UUID.randomUUID().toString(), "Personal", "Finaci", "Demo Holder", "4111111111111111", "08/29", color = 2)
        )
        val fixtureDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val pdfFile = File(fixtureDir, "Personal Documents.pdf")
        createPdf(pdfFile, listOf("Personal Documents"))
        var imported: VaultDocument? = null
        val otherDocs = mutableListOf<VaultDocument>()
        val imageFiles = mutableListOf<File>()
        try {
            runBlocking {
                extras.forEach { repo.save(it) }
                listOf("Identity", "Certificates").forEachIndexed { index, category ->
                    val image = Bitmap.createBitmap(400, 500, Bitmap.Config.ARGB_8888)
                    image.eraseColor(Color.WHITE)
                    val canvas = Canvas(image)
                    canvas.drawText(category, 35f, 75f, Paint().apply { textSize = 28f; color = Color.rgb(90, 70, 140) })
                    repeat(6) {
                        canvas.drawRect(
                            35f, 120f + it * 30, 330f - it * 20, 130f + it * 30,
                            Paint().apply { color = Color.rgb(190, 180, 220 + index * 10) }
                        )
                    }
                    val input = File(fixtureDir, "$category.png")
                    imageFiles += input
                    input.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    otherDocs += repo.import(FileProvider.getUriForFile(context, "${context.packageName}.files", input), category)
                }
                imported = repo.import(FileProvider.getUriForFile(context, "${context.packageName}.files", pdfFile), "Personal")
            }
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Card Everyday, Finaci").fetchSemanticsNodes().isNotEmpty() }
            screenshot("cards")
            compose.onNodeWithText("Documents").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Document Personal Documents").fetchSemanticsNodes().isNotEmpty() }
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Preview Personal Documents").fetchSemanticsNodes().isNotEmpty() }
            screenshot("documents")
            compose.onNodeWithContentDescription("Document Personal Documents").performTouchInput {
                swipeUp(startY = height * .85f, endY = height * .15f, durationMillis = 600)
            }
            compose.onNodeWithTag("vault-carousel").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "2 of 3"))
            screenshot("documents-scrolled")
            compose.onNodeWithTag("vault-carousel").performTouchInput { swipeDown() }
            compose.onNodeWithTag("vault-carousel").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 of 3"))
            compose.onNodeWithContentDescription("Document Personal Documents").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Reset zoom").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("1 / 1").assertIsDisplayed()
            screenshot("document-viewer")
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithText("Cards").performClick()
            compose.onNodeWithContentDescription("Card Everyday, Finaci").assertIsDisplayed()
        } finally {
            runBlocking {
                extras.forEach { repo.delete(it) }
                repo.delete(createdCard)
                imported?.let { repo.delete(it) }
                otherDocs.forEach { repo.delete(it) }
            }
            imageFiles.forEach { it.delete() }
            pdfFile.delete()
        }
    }

    @Test fun bankCardEditFavoriteFilterSearchAndDelete() {
        waitForDashboard()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = (context.applicationContext as PurseApplication).repository
        try {
            compose.onNodeWithText("Create your first card").performClick()
            compose.onNodeWithText("Save").performClick()
            compose.onNodeWithText("Enter a card title.").performScrollTo().assertIsDisplayed()

            compose.onNodeWithText("Card title").performScrollTo().performTextInput("Everyday")
            compose.onNodeWithText("Enter a card title.").assertDoesNotExist()
            compose.onNodeWithText("Bank name").performScrollTo().performTextInput("Finaci")
            compose.onNodeWithText("Holder name").performScrollTo().performTextInput("Demo Holder")
            compose.onNodeWithText("Save card").performScrollTo().performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithText("Card saved").fetchSemanticsNodes().isNotEmpty() }
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Card Everyday, Finaci").fetchSemanticsNodes().isNotEmpty() }

            compose.onNodeWithContentDescription("Card Everyday, Finaci").performClick()
            compose.onNodeWithContentDescription("Favorite card").performScrollTo().performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithText("Added to favorites").fetchSemanticsNodes().isNotEmpty() }

            compose.onNodeWithContentDescription("Edit card").performScrollTo().performClick()
            compose.onNodeWithText("Edit card").assertIsDisplayed()
            compose.onNodeWithText("Card title").performScrollTo().performTextReplacement("Everyday Plus")
            compose.onNodeWithText("Save").performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithText("Card saved").fetchSemanticsNodes().isNotEmpty() }
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Card Everyday Plus, Finaci").fetchSemanticsNodes().isNotEmpty() }

            compose.onNodeWithText("ID").performScrollTo().performClick()
            compose.onNodeWithText("No matching cards").assertIsDisplayed()
            compose.onNodeWithText("Clear filters").performClick()
            compose.onNodeWithContentDescription("Card Everyday Plus, Finaci").assertIsDisplayed()

            compose.onNodeWithText("Favorites").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Card Everyday Plus, Finaci").assertIsDisplayed()
            compose.onNodeWithText("All").performScrollTo().performClick()

            compose.onNodeWithContentDescription("Search vault").performClick()
            compose.onNodeWithText("Search cards by title, bank, or holder").performTextInput("zzznomatch")
            compose.onNodeWithText("No matching cards").assertIsDisplayed()
            compose.onNodeWithText("Clear filters").performClick()
            compose.onNodeWithContentDescription("Close search").performClick()

            compose.onNodeWithContentDescription("Card Everyday Plus, Finaci").performClick()
            compose.onNodeWithContentDescription("Delete card").performScrollTo().performClick()
            compose.onNodeWithText("Delete Everyday Plus?").assertIsDisplayed()
            compose.onNodeWithText("Delete").performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithText("Card deleted").fetchSemanticsNodes().isNotEmpty() }
            compose.waitUntil(15000) { compose.onAllNodesWithText("No cards yet").fetchSemanticsNodes().isNotEmpty() }
        } finally {
            runBlocking {
                repo.cards.first()
                    .filter { it.holder == "Demo Holder" && (it.title == "Everyday" || it.title == "Everyday Plus") }
                    .forEach { repo.delete(it) }
            }
        }
    }

    @Test fun idCardFrontBackAndImageCopy() {
        waitForDashboard()
        compose.onNodeWithContentDescription("Add card").performClick()
        compose.onNodeWithText("ID Card").performClick()
        compose.onNodeWithContentDescription("Upload Front image").assertExists()
        compose.onNodeWithContentDescription("Upload Back image").assertExists()
        compose.onNodeWithText("Save card").performScrollTo().performClick()
        compose.onNodeWithText("Enter a card title.").assertExists()
        compose.onNodeWithContentDescription("Close").performClick()

        val context = compose.activity
        val repo = (context.applicationContext as PurseApplication).repository
        val files = listOf("Front", "Back").mapIndexed { index, side ->
            val file = File(File(context.cacheDir, "shared").apply { mkdirs() }, "id-$side-${UUID.randomUUID()}.png")
            val bitmap = Bitmap.createBitmap(600, 380, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(if (index == 0) Color.rgb(210, 238, 235) else Color.rgb(224, 213, 247))
            Canvas(bitmap).drawText("DEMO ID - $side", 40f, 100f, Paint().apply { textSize = 38f; color = Color.DKGRAY })
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            file
        }
        val id = UUID.randomUUID().toString()
        val card = VaultCard(id, "Personal ID", "", "", "", "", kind = "ID")
        try {
            runBlocking {
                repo.saveCard(
                    card,
                    FileProvider.getUriForFile(context, "${context.packageName}.files", files[0]),
                    FileProvider.getUriForFile(context, "${context.packageName}.files", files[1])
                )
            }
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("ID card Personal ID, Front").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("ID card Personal ID, Front").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Front of Personal ID").fetchSemanticsNodes().isNotEmpty() }
            screenshot("id-front")

            compose.onNodeWithContentDescription("View Front full screen").performScrollTo().performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithText("Front side").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Reset image zoom").assertIsNotEnabled()
            compose.onNodeWithContentDescription("Front of Personal ID").performTouchInput { doubleClick() }
            compose.onNodeWithContentDescription("Reset image zoom").assertIsEnabled()
            compose.onNodeWithContentDescription("Reset image zoom").performClick()
            compose.onNodeWithContentDescription("Reset image zoom").assertIsNotEnabled()
            compose.onNodeWithContentDescription("Close image viewer").performClick()

            compose.onNodeWithContentDescription("Flip card").performScrollTo().performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Back of Personal ID").fetchSemanticsNodes().isNotEmpty() }
            screenshot("id-back")

            compose.onNodeWithContentDescription("Copy Back image").performScrollTo().performClick()
            compose.waitUntil(10000) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.primaryClip?.getItemAt(0)?.uri != null
            }
            compose.runOnIdle {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                context.contentResolver.openInputStream(clipboard.primaryClip!!.getItemAt(0).uri)!!.use {
                    assertArrayEquals(files[1].readBytes(), it.readBytes())
                }
                if (android.os.Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip()
            }

            compose.onNodeWithContentDescription("Delete card").performScrollTo().performClick()
            compose.onNodeWithText("Delete Personal ID?").assertIsDisplayed()
            compose.onNodeWithText("Delete").performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithText("Card deleted").fetchSemanticsNodes().isNotEmpty() }
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("ID card Personal ID, Front").fetchSemanticsNodes().isEmpty() }
        } finally {
            runBlocking { repo.dao.card(id)?.let { repo.delete(it) } }
            files.forEach { it.delete() }
        }
    }

    @Test fun documentFiltersSearchViewerZoomPagesEditAndDelete() {
        waitForDashboard()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = (context.applicationContext as PurseApplication).repository
        val fixtureDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val pdfFile = File(fixtureDir, "Tax Return.pdf")
        val pngFile = File(fixtureDir, "Degree.png")
        createPdf(pdfFile, listOf("Tax Return Page 1", "Tax Return Page 2"))
        val bmp = Bitmap.createBitmap(400, 500, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            Canvas(this).drawText("Degree", 40f, 80f, Paint().apply { textSize = 28f; color = Color.DKGRAY })
        }
        pngFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        var docPdf: VaultDocument? = null
        var docPng: VaultDocument? = null
        try {
            runBlocking {
                docPng = repo.import(FileProvider.getUriForFile(context, "${context.packageName}.files", pngFile), "Certificates")
                docPdf = repo.import(FileProvider.getUriForFile(context, "${context.packageName}.files", pdfFile), "Personal")
            }
            compose.onNodeWithText("Documents").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Document Tax Return").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("vault-carousel").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 of 2"))

            compose.onNodeWithText("Certificates").performScrollTo().performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("Document Degree").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Document Tax Return").assertDoesNotExist()

            compose.onNodeWithText("Personal").performScrollTo().performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("Document Tax Return").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Document Degree").assertDoesNotExist()

            compose.onNodeWithText("All").performScrollTo().performClick()
            compose.onNodeWithTag("vault-carousel").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 of 2"))

            compose.onNodeWithContentDescription("Search vault").performClick()
            compose.onNodeWithText("Search documents by title or category").performTextInput("zzznomatch")
            compose.onNodeWithText("No matching documents").assertIsDisplayed()
            compose.onNodeWithText("Clear filters").performClick()
            compose.onNodeWithTag("vault-carousel").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 of 2"))

            compose.onNodeWithText("Search documents by title or category").performTextInput("Degree")
            compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("Document Degree").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Clear search").performClick()
            compose.onNodeWithContentDescription("Close search").performClick()

            compose.onNodeWithContentDescription("Document Tax Return").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Reset zoom").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("1 / 2").assertIsDisplayed()
            compose.onNodeWithContentDescription("Reset zoom").assertIsNotEnabled()

            compose.onNodeWithContentDescription("Next page").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithText("2 / 2").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Previous page").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithText("1 / 2").fetchSemanticsNodes().isNotEmpty() }

            compose.onNodeWithContentDescription("Tax Return").performTouchInput { doubleClick() }
            compose.onNodeWithContentDescription("Reset zoom").assertIsEnabled()
            compose.onNodeWithContentDescription("Reset zoom").performClick()
            compose.onNodeWithContentDescription("Reset zoom").assertIsNotEnabled()

            compose.onNodeWithContentDescription("Favorite document").performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithText("Added to favorites").fetchSemanticsNodes().isNotEmpty() }

            compose.onNodeWithContentDescription("Edit document").performClick()
            compose.onNodeWithText("Edit document").assertIsDisplayed()
            compose.onNodeWithText("Title").performTextReplacement("Tax Return 2026")
            compose.onNodeWithText("Identity").performClick()
            compose.onNodeWithText("Save").performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithText("Document updated").fetchSemanticsNodes().isNotEmpty() }
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Document Tax Return 2026").fetchSemanticsNodes().isNotEmpty() }

            compose.onNodeWithContentDescription("Filter favorites").performClick()
            compose.onNodeWithTag("vault-carousel").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 of 1"))
            compose.onNodeWithContentDescription("Document Tax Return 2026").assertIsDisplayed()
            compose.onNodeWithContentDescription("Filter favorites").performClick()

            compose.onNodeWithContentDescription("Document Degree").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Degree").fetchSemanticsNodes().isNotEmpty() }
            File(context.noBackupFilesDir, "vault/${docPng!!.fileName}").delete()
            compose.onNodeWithContentDescription("Share document").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("Dismiss share error").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Dismiss share error").assertIsDisplayed().performClick()
            compose.onNodeWithContentDescription("Dismiss share error").assertDoesNotExist()
            compose.onNodeWithContentDescription("Back").performClick()

            compose.onNodeWithContentDescription("Document Tax Return 2026").performClick()
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Delete document").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Delete document").performClick()
            compose.onNodeWithText("Delete Tax Return 2026?").assertIsDisplayed()
            compose.onNodeWithText("Delete").performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithText("Document deleted").fetchSemanticsNodes().isNotEmpty() }
            compose.waitUntil(15000) { compose.onAllNodesWithContentDescription("Document Tax Return 2026").fetchSemanticsNodes().isEmpty() }
        } finally {
            runBlocking {
                docPdf?.let { repo.dao.document(it.id)?.let { latest -> repo.delete(latest) } }
                docPng?.let { repo.dao.document(it.id)?.let { latest -> repo.delete(latest) } }
            }
            pdfFile.delete()
            pngFile.delete()
        }
    }

    private fun waitForDashboard() {
        compose.waitUntil(25000) {
            compose.onAllNodesWithContentDescription("Add card").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithContentDescription("Skip intro").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithContentDescription("Skip intro").fetchSemanticsNodes().isNotEmpty()) {
            runCatching { compose.onNodeWithContentDescription("Skip intro").performClick() }
        }
        compose.waitUntil(25000) {
            compose.onAllNodesWithContentDescription("Add card").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun createPdf(target: File, pageTitles: List<String>) {
        val pdf = PdfDocument()
        try {
            pageTitles.forEachIndexed { index, title ->
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(400, 550, index + 1).create())
                page.canvas.drawText(title, 35f, 70f, Paint().apply { textSize = 24f; color = Color.rgb(70, 80, 110) })
                repeat(8) {
                    page.canvas.drawRect(
                        35f, 120f + it * 28, 320f - it * 10, 130f + it * 28,
                        Paint().apply { color = Color.rgb(195, 205, 225) }
                    )
                }
                pdf.finishPage(page)
            }
            target.outputStream().use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("screencap -p /sdcard/Download/mypurse-$name.png")
        android.os.ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }
}
