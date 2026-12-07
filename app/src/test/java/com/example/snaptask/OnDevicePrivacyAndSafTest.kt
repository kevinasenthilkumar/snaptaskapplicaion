package com.example.snaptask

import com.example.snaptask.data.cleaner.MediaCleaner
import com.example.snaptask.data.local.SafFolderManager
import com.example.snaptask.data.repository.ScreenshotRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Verifies strict on-device privacy guarantees and SAF file filtering rules:
 * - Zero broad gallery permissions in AndroidManifest.xml
 * - Zero Retrofit/OkHttp/ApiService dependencies in ScreenshotRepository or MediaCleaner
 * - Strict SAF image MIME/extension validation and deterministic document ID generation
 */
class OnDevicePrivacyAndSafTest {

    @Test
    fun `manifest declares zero broad media permissions`() {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        )
        val manifestFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate AndroidManifest.xml")
        val content = manifestFile.readText()

        assertFalse("READ_MEDIA_IMAGES must not be requested", content.contains("READ_MEDIA_IMAGES"))
        assertFalse(
            "READ_MEDIA_VISUAL_USER_SELECTED must not be requested",
            content.contains("READ_MEDIA_VISUAL_USER_SELECTED"),
        )
        assertFalse(
            "READ_EXTERNAL_STORAGE must not be requested",
            content.contains("READ_EXTERNAL_STORAGE"),
        )
    }

    @Test
    fun `screenshot repository and media cleaner hold zero network dependencies`() {
        val forbiddenPackages = listOf("retrofit2", "okhttp3", "ApiService")

        for (field in ScreenshotRepository::class.java.declaredFields) {
            val typeName = field.type.name
            for (forbidden in forbiddenPackages) {
                assertFalse(
                    "ScreenshotRepository must not depend on $forbidden (found ${field.name}: $typeName)",
                    typeName.contains(forbidden),
                )
            }
        }

        for (field in MediaCleaner::class.java.declaredFields) {
            val typeName = field.type.name
            for (forbidden in forbiddenPackages) {
                assertFalse(
                    "MediaCleaner must not depend on $forbidden (found ${field.name}: $typeName)",
                    typeName.contains(forbidden),
                )
            }
        }
    }

    @Test
    fun `saf image type validation accepts supported images and rejects unsupported files`() {
        assertTrue(SafFolderManager.isSupportedImage("image/png", "ticket.png"))
        assertTrue(SafFolderManager.isSupportedImage("image/jpeg", "receipt.jpg"))
        assertTrue(SafFolderManager.isSupportedImage("image/webp", "note.webp"))
        assertTrue(SafFolderManager.isSupportedImage(null, "PHOTO.JPEG"))
        assertTrue(SafFolderManager.isSupportedImage("application/octet-stream", "scan.PNG"))

        assertFalse(SafFolderManager.isSupportedImage("application/pdf", "statement.pdf"))
        assertFalse(SafFolderManager.isSupportedImage("video/mp4", "clip.mp4"))
        assertFalse(SafFolderManager.isSupportedImage("text/plain", "notes.txt"))
        assertFalse(SafFolderManager.isSupportedImage(null, ".nomedia"))
    }

    @Test
    fun `saf document id generation is positive and deterministic`() {
        val uri1 = "content://com.android.externalstorage.documents/tree/primary%3APictures%2FScreenshots/document/primary%3APictures%2FScreenshots%2Fimg1.png"
        val uri2 = "content://com.android.externalstorage.documents/tree/primary%3APictures%2FScreenshots/document/primary%3APictures%2FScreenshots%2Fimg2.png"

        val id1a = SafFolderManager.stableDocumentId(uri1)
        val id1b = SafFolderManager.stableDocumentId(uri1)
        val id2 = SafFolderManager.stableDocumentId(uri2)

        assertTrue(id1a > 0L)
        assertTrue(id2 > 0L)
        assertEquals(id1a, id1b)
        assertNotEquals(id1a, id2)
    }
}
