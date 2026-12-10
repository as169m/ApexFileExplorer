package com.example

import com.example.core.storage.FileCategory
import com.example.core.storage.FileNode
import com.example.core.storage.FormatUtils
import com.example.core.storage.LocalFileSystemProvider
import com.example.engine.ArchiveEngine
import com.example.engine.BatchRenameConfig
import com.example.engine.BatchRenameEngine
import com.example.engine.DeveloperToolsEngine
import com.example.engine.DiffType
import com.example.engine.DuplicateFinderEngine
import com.example.engine.FileCompareEngine
import com.example.engine.FileSearchEngine
import com.example.engine.RenameCaseMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ApexEngineUnitTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun naturalSortOrdersNumbersCorrectly() {
        val unsorted = listOf("report_10.pdf", "report_2.pdf", "report_1.pdf", "report_20.pdf")
        val sorted = unsorted.sortedWith { a, b -> FormatUtils.naturalCompare(a, b) }
        assertEquals(listOf("report_1.pdf", "report_2.pdf", "report_10.pdf", "report_20.pdf"), sorted)
    }

    @Test
    fun fileNameValidationRejectsTraversalAndInvalidChars() {
        assertFalse(FormatUtils.isValidFileName(""))
        assertFalse(FormatUtils.isValidFileName(".."))
        assertFalse(FormatUtils.isValidFileName("../secret.txt"))
        assertFalse(FormatUtils.isValidFileName("bad:name.txt"))
        assertTrue(FormatUtils.isValidFileName("valid_file-2026.kt"))
    }

    @Test
    fun searchQueryParserHandlesDeveloperSyntax() {
        val engine = FileSearchEngine(LocalFileSystemProvider())
        val parsed = engine.parseQuery("""ext:kt size:>1MB content:"Apex" modified:today""")
        assertEquals("kt", parsed.extFilter)
        assertEquals(1024L * 1024L, parsed.minSizeBytes)
        assertEquals("Apex", parsed.contentFilter)
        assertTrue(parsed.modifiedTodayOnly)
    }

    @Test
    fun batchRenameBuildsSequentialPreviewAndDetectsConflicts() {
        val dir = tempFolder.newFolder("rename_test")
        val f1 = File(dir, "IMG 01.jpg").apply { writeText("a") }
        val f2 = File(dir, "IMG 02.jpg").apply { writeText("b") }
        val provider = LocalFileSystemProvider()
        val nodes = listOf(provider.fileToNode(f1), provider.fileToNode(f2))

        val engine = BatchRenameEngine()
        val preview = engine.buildPreview(
            nodes,
            BatchRenameConfig(
                prefix = "Project_",
                findText = "IMG",
                replaceText = "Photo",
                replaceSpacesWith = "_",
                addNumbering = true,
                startNumber = 1,
                padDigits = 3,
                caseMode = RenameCaseMode.UNCHANGED
            )
        )
        assertEquals("Project_Photo_01_001.jpg", preview[0].proposedName)
        assertEquals("Project_Photo_02_002.jpg", preview[1].proposedName)
        assertFalse(preview[0].hasConflict)
    }

    @Test
    fun archiveEngineBlocksZipSlipPathTraversal() = runTest {
        val maliciousZip = File(tempFolder.root, "malicious.zip")
        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.txt"))
            zos.write("pwned".toByteArray())
            zos.closeEntry()
        }
        val destDir = tempFolder.newFolder("extract_safe")
        val result = ArchiveEngine().extractZipSafely(maliciousZip.absolutePath, destDir.absolutePath)
        assertTrue("Zip Slip traversal must be blocked", result.isFailure)
    }

    @Test
    fun archiveEngineCreatesAndExtractsValidZip() = runTest {
        val src = tempFolder.newFile("hello.txt").apply { writeText("Apex Archive Test") }
        val zipFile = File(tempFolder.root, "ok.zip")
        val engine = ArchiveEngine()
        val created = engine.createZip(listOf(src.absolutePath), zipFile.absolutePath)
        assertTrue(created.isSuccess)

        val integrity = engine.testIntegrity(zipFile.absolutePath)
        assertTrue(integrity.isValid)
        assertEquals(1, integrity.totalEntries)

        val outDir = tempFolder.newFolder("out_ok")
        val extracted = engine.extractZipSafely(zipFile.absolutePath, outDir.absolutePath)
        assertEquals(1, extracted.getOrThrow())
        assertEquals("Apex Archive Test", File(outDir, "hello.txt").readText())
    }

    @Test
    fun duplicateFinderIdentifiesExactSha256Copies() = runTest {
        val root = tempFolder.newFolder("dups")
        File(root, "a.txt").writeText("identical_payload_1234567890")
        File(root, "b.txt").writeText("identical_payload_1234567890")
        File(root, "c.txt").writeText("different_payload_0987654321")

        val groups = DuplicateFinderEngine(LocalFileSystemProvider()).findDuplicates(root.absolutePath)
        assertEquals(1, groups.size)
        assertEquals(2, groups.first().files.size)
    }

    @Test
    fun developerToolsXmlXxeHashBase64AndDiffWorkCorrectly() {
        val dev = DeveloperToolsEngine()
        val encoded = dev.base64Encode("ApexFileExplorer")
        assertEquals("ApexFileExplorer", dev.base64Decode(encoded).getOrThrow())

        val hashes = dev.hashText("Apex")
        assertEquals(64, hashes.sha256.length)
        assertEquals(128, hashes.sha512.length)

        val xxeXml = """<!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]><root>&xxe;</root>"""
        val xmlRes = dev.formatXml(xxeXml)
        assertTrue("XXE DTD must be rejected", xmlRes.isFailure)

        val safeXml = dev.formatXml("<config><mode>offline</mode></config>")
        assertTrue(safeXml.isSuccess)

        val diff = FileCompareEngine().diffText("line1\nline2", "line1\nline3")
        assertTrue(diff.any { it.type == DiffType.REMOVED && it.content == "line2" })
        assertTrue(diff.any { it.type == DiffType.ADDED && it.content == "line3" })
    }
}
