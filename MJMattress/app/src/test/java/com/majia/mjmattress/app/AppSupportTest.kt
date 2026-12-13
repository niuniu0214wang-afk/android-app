package com.majia.mjmattress.app

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.majia.mjmattress.log.clipLogRemark
import com.majia.mjmattress.log.formatByteSize
import com.majia.mjmattress.log.looksLikeZip
import com.majia.mjmattress.log.phoneInfoJson
import com.majia.mjmattress.network.model.AppUpdateDto
import com.majia.mjmattress.network.model.toUpdateInfo
import com.majia.mjmattress.network.downloadPercent
import com.majia.mjmattress.ui.screen.shouldResumeInstall
import com.majia.mjmattress.network.resolveDownloadUrl
import com.majia.mjmattress.network.shouldPromptUpdate
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSupportTest {

    @Test
    fun skippedVersionIsNotPromptedUntilANewerOne() {
        assertFalse(shouldPromptUpdate(skippedVersion = 8, offeredVersion = 8))
        assertTrue(shouldPromptUpdate(skippedVersion = 8, offeredVersion = 9))
        assertTrue(shouldPromptUpdate(skippedVersion = 0, offeredVersion = 8))
        assertFalse(shouldPromptUpdate(skippedVersion = 0, offeredVersion = 0))
    }

    @Test
    fun onlyANewerDownloadedPackageIsResumed() {
        assertTrue(shouldResumeInstall(savedVersion = 8, installedVersion = 7))
        assertFalse(shouldResumeInstall(savedVersion = 7, installedVersion = 7))
        assertFalse(shouldResumeInstall(savedVersion = 6, installedVersion = 7))
        assertFalse(shouldResumeInstall(savedVersion = 0, installedVersion = 7))
    }

    @Test
    fun downloadPercentUsesBytesAndHidesUnknownLength() {
        assertNull(downloadPercent(bytesRead = 10, totalBytes = -1))
        assertNull(downloadPercent(bytesRead = 10, totalBytes = 0))
        assertEquals(0, downloadPercent(bytesRead = 0, totalBytes = 200))
        assertEquals(42, downloadPercent(bytesRead = 42, totalBytes = 100))
        assertEquals(100, downloadPercent(bytesRead = 200, totalBytes = 200))
    }

    @Test
    fun resolvesRelativeAndAbsoluteDownloadUrls() {
        assertEquals(
            "http://47.107.92.138:18080/files/app/latest.apk",
            resolveDownloadUrl("http://47.107.92.138:18080/", "/files/app/latest.apk"),
        )
        assertEquals(
            "https://cdn.example.com/a.apk",
            resolveDownloadUrl("http://ignored", "https://cdn.example.com/a.apk"),
        )
        assertNull(resolveDownloadUrl("http://host", "  "))
    }

    @Test
    fun clipsRemarkAndBuildsPhoneInfoObject() {
        assertEquals("abc", clipLogRemark("  abc  "))
        assertEquals(200, clipLogRemark("a".repeat(250)).length)
        val json = Gson().fromJson(
            phoneInfoJson("Google", "google", "Pixel", 34),
            JsonObject::class.java,
        )
        assertEquals("Google", json.get("manufacturer").asString)
        assertEquals("Pixel", json.get("model").asString)
        assertEquals(34, json.get("sdk").asInt)
    }

    @Test
    fun formatsSizeAndDetectsZip() {
        assertEquals("512 B", formatByteSize(512))
        assertEquals("1.0 KB", formatByteSize(1024))
        assertEquals("1.0 MB", formatByteSize(1024 * 1024))
        val dir = java.nio.file.Files.createTempDirectory("apk-check").toFile()
        try {
            val apk = File(dir, "a.apk").apply {
                writeBytes(byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4))
            }
            val text = File(dir, "a.txt").apply { writeText("nope") }
            assertTrue(looksLikeZip(apk))
            assertFalse(looksLikeZip(text))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun mapsUpdatePayload() {
        val info = AppUpdateDto(
            hasUpdate = true,
            versionName = " 1.1.0 ",
            versionCode = 8,
            releaseNotes = " fix ",
            fileSize = 0,
        ).toUpdateInfo("http://host/files/app/latest.apk")
        assertEquals("1.1.0", info.versionName)
        assertEquals("fix", info.releaseNotes)
        assertEquals(8, info.versionCode)
        assertNull(info.fileSize)
        assertEquals("http://host/files/app/latest.apk", info.downloadUrl)
    }
}
