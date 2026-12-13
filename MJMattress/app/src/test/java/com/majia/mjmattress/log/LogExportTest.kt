package com.majia.mjmattress.log

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

class LogExportTest {

    @Test
    fun zipKeepsLogNamesAndContent() {
        val dir = java.nio.file.Files.createTempDirectory("log-export").toFile()
        try {
            val current = File(dir, "mattress.log").apply { writeText("hello") }
            val older = File(dir, "mattress.log.1").apply { writeText("older") }
            val zip = File(dir, "out.zip")
            zipLogFiles(listOf(current, older), zip)
            ZipFile(zip).use { archive ->
                assertEquals("hello", archive.readText("mattress.log"))
                assertEquals("older", archive.readText("mattress.log.1"))
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun ZipFile.readText(name: String): String =
        getInputStream(getEntry(name)).bufferedReader().use { it.readText() }
}
