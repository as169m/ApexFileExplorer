package com.example.engine

import com.example.core.storage.FileNode
import com.example.core.storage.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.File
import java.io.FileInputStream
import java.io.StringReader
import java.io.StringWriter
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.CRC32
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

// --- Batch Rename ---

enum class RenameCaseMode(val label: String) {
    UNCHANGED("Keep Case"),
    LOWER("lowercase"),
    UPPER("UPPERCASE"),
    TITLE("Title Case"),
    SNAKE("snake_case")
}

data class BatchRenameConfig(
    val prefix: String = "",
    val suffix: String = "",
    val findText: String = "",
    val replaceText: String = "",
    val useRegex: Boolean = false,
    val caseMode: RenameCaseMode = RenameCaseMode.UNCHANGED,
    val replaceSpacesWith: String = "",
    val addNumbering: Boolean = false,
    val startNumber: Int = 1,
    val padDigits: Int = 3,
    val newExtension: String = ""
)

data class BatchRenamePreviewItem(
    val sourcePath: String,
    val originalName: String,
    val proposedName: String,
    val hasConflict: Boolean,
    val isInvalid: Boolean
)

class BatchRenameEngine {
    fun buildPreview(files: List<FileNode>, config: BatchRenameConfig): List<BatchRenamePreviewItem> {
        val proposedNames = files.mapIndexed { idx, node ->
            val origName = node.name
            val hasExt = !node.isDirectory && origName.contains('.')
            var base = if (hasExt) origName.substringBeforeLast('.') else origName
            var ext = if (hasExt) origName.substringAfterLast('.') else ""

            if (config.findText.isNotEmpty()) {
                base = if (config.useRegex) {
                    runCatching { base.replace(Regex(config.findText), config.replaceText) }.getOrDefault(base)
                } else {
                    base.replace(config.findText, config.replaceText)
                }
            }

            if (config.replaceSpacesWith.isNotEmpty()) {
                base = base.replace(" ", config.replaceSpacesWith)
            }

            base = when (config.caseMode) {
                RenameCaseMode.UNCHANGED -> base
                RenameCaseMode.LOWER -> base.lowercase(Locale.US)
                RenameCaseMode.UPPER -> base.uppercase(Locale.US)
                RenameCaseMode.TITLE -> base.split(" ", "_", "-").joinToString(" ") { w ->
                    w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                }
                RenameCaseMode.SNAKE -> base.trim().replace(Regex("[\\s\\-]+"), "_").lowercase(Locale.US)
            }

            val seq = if (config.addNumbering) {
                "_" + (config.startNumber + idx).toString().padStart(config.padDigits.coerceIn(1, 6), '0')
            } else ""

            base = "${config.prefix}$base${config.suffix}$seq"
            if (!node.isDirectory && config.newExtension.isNotBlank()) {
                ext = config.newExtension.trim().removePrefix(".")
            }
            if (!node.isDirectory && ext.isNotEmpty()) "$base.$ext" else base
        }

        val nameCounts = proposedNames.groupingBy { it.lowercase(Locale.US) }.eachCount()

        return files.mapIndexed { idx, node ->
            val proposed = proposedNames[idx]
            val parent = File(node.path).parentFile
            val existingConflict = proposed != node.name && parent != null && File(parent, proposed).exists()
            val duplicateInBatch = (nameCounts[proposed.lowercase(Locale.US)] ?: 0) > 1
            BatchRenamePreviewItem(
                sourcePath = node.path,
                originalName = node.name,
                proposedName = proposed,
                hasConflict = existingConflict || duplicateInBatch,
                isInvalid = !FormatUtils.isValidFileName(proposed)
            )
        }
    }

    suspend fun execute(previews: List<BatchRenamePreviewItem>): Pair<Int, List<String>> = withContext(Dispatchers.IO) {
        var renamed = 0
        val errors = mutableListOf<String>()
        for (item in previews) {
            if (item.originalName == item.proposedName) continue
            if (item.hasConflict || item.isInvalid) {
                errors.add("Skipped ${item.originalName}: conflict or invalid target name")
                continue
            }
            val src = File(item.sourcePath)
            val dst = File(src.parentFile ?: continue, item.proposedName)
            if (src.renameTo(dst)) renamed++ else errors.add("Failed to rename ${item.originalName}")
        }
        renamed to errors
    }
}

// --- Developer Tools ---

data class FileChecksums(
    val md5Legacy: String,
    val sha1Legacy: String,
    val sha256: String,
    val sha512: String,
    val crc32: String
)

data class SignatureInspection(
    val fileName: String,
    val declaredExtension: String,
    val detectedSignature: String,
    val detectedMime: String,
    val extensionMismatch: Boolean,
    val headerHex: String
)

enum class TreeExportFormat(val label: String) {
    PLAIN_TEXT("Plain Text"),
    MARKDOWN("Markdown"),
    JSON("JSON"),
    CSV("CSV"),
    HTML("HTML")
}

class DeveloperToolsEngine {

    fun formatJson(input: String, minify: Boolean = false): Result<String> = runCatching {
        val trimmed = input.trim()
        val indent = if (minify) 0 else 2
        when {
            trimmed.startsWith("{") -> {
                val obj = JSONObject(trimmed)
                if (minify) obj.toString() else obj.toString(indent)
            }
            trimmed.startsWith("[") -> {
                val arr = JSONArray(trimmed)
                if (minify) arr.toString() else arr.toString(indent)
            }
            else -> error("Valid JSON must start with '{' or '['")
        }
    }

    /**
     * Secure XML formatter & validator with external entities / DTD explicitly disabled (XXE protection).
     */
    fun formatXml(input: String, minify: Boolean = false): Result<String> = runCatching {
        val trimmed = input.trim()
        require(!trimmed.contains("<!DOCTYPE", ignoreCase = true) && !trimmed.contains("<!ENTITY", ignoreCase = true)) {
            "Blocked XML DOCTYPE/ENTITY declarations for XXE security"
        }
        val dbf = DocumentBuilderFactory.newInstance().apply {
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            isXIncludeAware = false
            isExpandEntityReferences = false
        }
        val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(trimmed)))
        stripWhitespaceTextNodes(doc)
        val tf = TransformerFactory.newInstance().apply {
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        }
        val transformer = tf.newTransformer().apply {
            setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no")
            setOutputProperty(OutputKeys.INDENT, if (minify) "no" else "yes")
            if (!minify) {
                setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2")
            }
        }
        val sw = StringWriter()
        transformer.transform(DOMSource(doc), StreamResult(sw))
        sw.toString().trim()
    }

    private fun stripWhitespaceTextNodes(node: Node) {
        val children = node.childNodes
        for (i in children.length - 1 downTo 0) {
            val child = children.item(i)
            if (child.nodeType == Node.TEXT_NODE && child.textContent.isBlank()) {
                node.removeChild(child)
            } else if (child.hasChildNodes()) {
                stripWhitespaceTextNodes(child)
            }
        }
    }

    fun base64Encode(text: String): String =
        Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8))

    fun base64Decode(encoded: String): Result<String> = runCatching {
        String(Base64.getDecoder().decode(encoded.trim()), Charsets.UTF_8)
    }

    fun urlEncode(text: String): String = URLEncoder.encode(text, "UTF-8")

    fun urlDecode(text: String): Result<String> = runCatching { URLDecoder.decode(text, "UTF-8") }

    fun htmlEncode(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    fun removeDuplicateLines(text: String): String =
        text.lines().distinct().joinToString("\n")

    fun sortLines(text: String, descending: Boolean = false): String =
        if (descending) text.lines().sortedDescending().joinToString("\n")
        else text.lines().sorted().joinToString("\n")

    fun generateUuid(): String = UUID.randomUUID().toString()

    fun convertUnixTimestamp(epochSeconds: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
        return fmt.format(Date(epochSeconds * 1000L))
    }

    fun hashText(text: String): FileChecksums {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val crc = CRC32().apply { update(bytes) }.value
        return FileChecksums(
            md5Legacy = digestBytes("MD5", bytes),
            sha1Legacy = digestBytes("SHA-1", bytes),
            sha256 = digestBytes("SHA-256", bytes),
            sha512 = digestBytes("SHA-512", bytes),
            crc32 = "%08x".format(crc)
        )
    }

    suspend fun hashFile(file: File): Result<FileChecksums> = withContext(Dispatchers.IO) {
        runCatching {
            val md5 = MessageDigest.getInstance("MD5")
            val sha1 = MessageDigest.getInstance("SHA-1")
            val sha256 = MessageDigest.getInstance("SHA-256")
            val sha512 = MessageDigest.getInstance("SHA-512")
            val crc = CRC32()
            val buf = ByteArray(64 * 1024)
            FileInputStream(file).use { ins ->
                var read: Int
                while (ins.read(buf).also { read = it } != -1) {
                    md5.update(buf, 0, read)
                    sha1.update(buf, 0, read)
                    sha256.update(buf, 0, read)
                    sha512.update(buf, 0, read)
                    crc.update(buf, 0, read)
                }
            }
            FileChecksums(
                md5Legacy = md5.digest().toHex(),
                sha1Legacy = sha1.digest().toHex(),
                sha256 = sha256.digest().toHex(),
                sha512 = sha512.digest().toHex(),
                crc32 = "%08x".format(crc.value)
            )
        }
    }

    suspend fun inspectFileSignature(file: File): Result<SignatureInspection> = withContext(Dispatchers.IO) {
        runCatching {
            val header = ByteArray(16)
            val count = FileInputStream(file).use { it.read(header).coerceAtLeast(0) }
            val actual = header.copyOf(count)
            val hex = actual.joinToString(" ") { "%02X".format(it) }
            val ext = file.extension.lowercase(Locale.US)

            val (sigName, mime, expectedExts) = when {
                hex.startsWith("89 50 4E 47 0D 0A 1A 0A") -> Triple("PNG Image", "image/png", setOf("png"))
                hex.startsWith("FF D8 FF") -> Triple("JPEG Image", "image/jpeg", setOf("jpg", "jpeg"))
                hex.startsWith("25 50 44 46") -> Triple("PDF Document", "application/pdf", setOf("pdf"))
                hex.startsWith("50 4B 03 04") -> Triple("ZIP / APK / Office Container", "application/zip", setOf("zip", "apk", "jar", "docx", "xlsx", "pptx", "epub"))
                hex.startsWith("1F 8B") -> Triple("GZIP Archive", "application/gzip", setOf("gz", "tgz"))
                hex.startsWith("47 49 46 38") -> Triple("GIF Image", "image/gif", setOf("gif"))
                hex.startsWith("52 49 46 46") -> Triple("RIFF (WebP / WAV / AVI)", "application/octet-stream", setOf("webp", "wav", "avi"))
                hex.startsWith("7F 45 4C 46") -> Triple("ELF Binary", "application/x-elf", setOf("so", "bin", "elf", ""))
                hex.startsWith("53 51 4C 69 74 65") -> Triple("SQLite 3 Database", "application/vnd.sqlite3", setOf("db", "sqlite", "sqlite3"))
                actual.all { it == 9.toByte() || it == 10.toByte() || it == 13.toByte() || (it in 32..126) } ->
                    Triple("UTF-8 / ASCII Text", FormatUtils.detectMimeType(ext), emptySet())
                else -> Triple("Generic Binary", "application/octet-stream", emptySet())
            }

            val mismatch = expectedExts.isNotEmpty() && ext.isNotEmpty() && ext !in expectedExts
            SignatureInspection(file.name, ext.ifEmpty { "(none)" }, sigName, mime, mismatch, hex)
        }
    }

    suspend fun generateDirectoryTree(
        rootPath: String,
        maxDepth: Int = 4,
        includeFiles: Boolean = true,
        includeHidden: Boolean = false,
        includeSizes: Boolean = false,
        excludeBuildDirs: Boolean = true,
        format: TreeExportFormat = TreeExportFormat.PLAIN_TEXT
    ): String = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        if (!root.exists()) return@withContext "Directory not found: $rootPath"
        val ignoredDirs = setOf("node_modules", ".gradle", "build", "dist", ".next", ".cache", "__pycache__", ".venv", "vendor")

        when (format) {
            TreeExportFormat.PLAIN_TEXT, TreeExportFormat.MARKDOWN -> {
                val sb = StringBuilder()
                if (format == TreeExportFormat.MARKDOWN) sb.appendLine("```text")
                sb.appendLine("${root.name}/")
                buildTextTree(root, "", 1, maxDepth, includeFiles, includeHidden, includeSizes, excludeBuildDirs, ignoredDirs, sb)
                if (format == TreeExportFormat.MARKDOWN) sb.append("```")
                sb.toString().trimEnd()
            }
            TreeExportFormat.JSON -> {
                buildJsonTree(root, 0, maxDepth, includeFiles, includeHidden, excludeBuildDirs, ignoredDirs).toString(2)
            }
            TreeExportFormat.CSV -> {
                val sb = StringBuilder("relative_path,type,size_bytes\n")
                buildCsvTree(root, root, 0, maxDepth, includeFiles, includeHidden, excludeBuildDirs, ignoredDirs, sb)
                sb.toString().trimEnd()
            }
            TreeExportFormat.HTML -> {
                val sb = StringBuilder("<ul><li><strong>${htmlEncode(root.name)}/</strong>")
                buildHtmlTree(root, 1, maxDepth, includeFiles, includeHidden, excludeBuildDirs, ignoredDirs, sb)
                sb.append("</li></ul>")
                sb.toString()
            }
        }
    }

    private fun buildTextTree(
        dir: File,
        prefix: String,
        depth: Int,
        maxDepth: Int,
        includeFiles: Boolean,
        includeHidden: Boolean,
        includeSizes: Boolean,
        excludeBuildDirs: Boolean,
        ignored: Set<String>,
        out: StringBuilder
    ) {
        if (depth > maxDepth) return
        val children = (dir.listFiles() ?: return)
            .filter { (includeHidden || !it.name.startsWith(".")) && (includeFiles || it.isDirectory) }
            .filter { !(excludeBuildDirs && it.isDirectory && it.name in ignored) }
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase(Locale.US) })

        children.forEachIndexed { idx, child ->
            val isLast = idx == children.lastIndex
            val connector = if (isLast) "└── " else "├── "
            val sizeTag = if (includeSizes && child.isFile) " (${FormatUtils.formatBytes(child.length())})" else ""
            val slash = if (child.isDirectory) "/" else ""
            out.appendLine("$prefix$connector${child.name}$slash$sizeTag")
            if (child.isDirectory) {
                val nextPrefix = prefix + if (isLast) "    " else "│   "
                buildTextTree(child, nextPrefix, depth + 1, maxDepth, includeFiles, includeHidden, includeSizes, excludeBuildDirs, ignored, out)
            }
        }
    }

    private fun buildJsonTree(
        file: File,
        depth: Int,
        maxDepth: Int,
        includeFiles: Boolean,
        includeHidden: Boolean,
        excludeBuildDirs: Boolean,
        ignored: Set<String>
    ): JSONObject {
        val obj = JSONObject()
        obj.put("name", file.name)
        obj.put("type", if (file.isDirectory) "directory" else "file")
        if (file.isFile) obj.put("size", file.length())
        if (file.isDirectory && depth < maxDepth) {
            val arr = JSONArray()
            val children = (file.listFiles() ?: emptyArray())
                .filter { (includeHidden || !it.name.startsWith(".")) && (includeFiles || it.isDirectory) }
                .filter { !(excludeBuildDirs && it.isDirectory && it.name in ignored) }
                .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name })
            children.forEach { arr.put(buildJsonTree(it, depth + 1, maxDepth, includeFiles, includeHidden, excludeBuildDirs, ignored)) }
            obj.put("children", arr)
        }
        return obj
    }

    private fun buildCsvTree(
        root: File,
        dir: File,
        depth: Int,
        maxDepth: Int,
        includeFiles: Boolean,
        includeHidden: Boolean,
        excludeBuildDirs: Boolean,
        ignored: Set<String>,
        out: StringBuilder
    ) {
        if (depth >= maxDepth) return
        val children = (dir.listFiles() ?: return)
            .filter { (includeHidden || !it.name.startsWith(".")) && (includeFiles || it.isDirectory) }
            .filter { !(excludeBuildDirs && it.isDirectory && it.name in ignored) }
            .sortedBy { it.name }
        for (c in children) {
            val rel = c.relativeTo(root).path
            out.appendLine("\"$rel\",${if (c.isDirectory) "dir" else "file"},${if (c.isFile) c.length() else 0}")
            if (c.isDirectory) buildCsvTree(root, c, depth + 1, maxDepth, includeFiles, includeHidden, excludeBuildDirs, ignored, out)
        }
    }

    private fun buildHtmlTree(
        dir: File,
        depth: Int,
        maxDepth: Int,
        includeFiles: Boolean,
        includeHidden: Boolean,
        excludeBuildDirs: Boolean,
        ignored: Set<String>,
        out: StringBuilder
    ) {
        if (depth > maxDepth) return
        val children = (dir.listFiles() ?: return)
            .filter { (includeHidden || !it.name.startsWith(".")) && (includeFiles || it.isDirectory) }
            .filter { !(excludeBuildDirs && it.isDirectory && it.name in ignored) }
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name })
        if (children.isEmpty()) return
        out.append("<ul>")
        for (c in children) {
            out.append("<li>${htmlEncode(c.name)}${if (c.isDirectory) "/" else ""}")
            if (c.isDirectory) buildHtmlTree(c, depth + 1, maxDepth, includeFiles, includeHidden, excludeBuildDirs, ignored, out)
            out.append("</li>")
        }
        out.append("</ul>")
    }

    private fun digestBytes(algo: String, bytes: ByteArray): String =
        MessageDigest.getInstance(algo).digest(bytes).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

// --- File & Folder Comparison + Sync ---

enum class DiffType { SAME, ADDED, REMOVED }

data class DiffLine(
    val leftLineNum: Int?,
    val rightLineNum: Int?,
    val type: DiffType,
    val content: String
)

enum class SyncMode(val label: String, val destructive: Boolean = false) {
    COPY_MISSING("Copy Missing Only"),
    UPDATE_NEWER("Update Newer Files"),
    TWO_WAY("Two-Way Sync"),
    MIRROR("Mirror (Deletes Extra Dest Files)", destructive = true)
}

enum class SyncActionType { COPY_TO_DEST, COPY_TO_SOURCE, DELETE_DEST, IDENTICAL }

data class SyncPlanItem(
    val relativePath: String,
    val action: SyncActionType,
    val sourceFile: File?,
    val destFile: File?,
    val sizeBytes: Long
)

class FileCompareEngine {

    fun diffText(
        leftText: String,
        rightText: String,
        ignoreWhitespace: Boolean = false,
        ignoreCase: Boolean = false
    ): List<DiffLine> {
        val leftLines = leftText.lines()
        val rightLines = rightText.lines()
        val m = leftLines.size
        val n = rightLines.size

        fun norm(s: String): String {
            var v = if (ignoreWhitespace) s.trim().replace(Regex("\\s+"), " ") else s
            if (ignoreCase) v = v.lowercase(Locale.US)
            return v
        }

        // Guard DP table for very large files
        if (m * n > 250_000) {
            val max = maxOf(m, n)
            return (0 until max).flatMap { i ->
                val l = leftLines.getOrNull(i)
                val r = rightLines.getOrNull(i)
                when {
                    l != null && r != null && norm(l) == norm(r) -> listOf(DiffLine(i + 1, i + 1, DiffType.SAME, l))
                    else -> buildList {
                        if (l != null) add(DiffLine(i + 1, null, DiffType.REMOVED, l))
                        if (r != null) add(DiffLine(null, i + 1, DiffType.ADDED, r))
                    }
                }
            }
        }

        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (norm(leftLines[i]) == norm(rightLines[j])) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val out = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        while (i < m && j < n) {
            if (norm(leftLines[i]) == norm(rightLines[j])) {
                out.add(DiffLine(i + 1, j + 1, DiffType.SAME, leftLines[i]))
                i++
                j++
            } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                out.add(DiffLine(i + 1, null, DiffType.REMOVED, leftLines[i]))
                i++
            } else {
                out.add(DiffLine(null, j + 1, DiffType.ADDED, rightLines[j]))
                j++
            }
        }
        while (i < m) {
            out.add(DiffLine(i + 1, null, DiffType.REMOVED, leftLines[i]))
            i++
        }
        while (j < n) {
            out.add(DiffLine(null, j + 1, DiffType.ADDED, rightLines[j]))
            j++
        }
        return out
    }

    suspend fun buildSyncPlan(sourceDirPath: String, destDirPath: String, mode: SyncMode): List<SyncPlanItem> =
        withContext(Dispatchers.IO) {
            val srcRoot = File(sourceDirPath)
            val dstRoot = File(destDirPath)
            if (!srcRoot.exists() || !dstRoot.exists()) return@withContext emptyList()

            val srcMap = collectRelativeFiles(srcRoot)
            val dstMap = collectRelativeFiles(dstRoot)
            val allKeys = (srcMap.keys + dstMap.keys).sorted()

            allKeys.mapNotNull { rel ->
                val s = srcMap[rel]
                val d = dstMap[rel]
                when {
                    s != null && d == null -> SyncPlanItem(rel, SyncActionType.COPY_TO_DEST, s, File(dstRoot, rel), s.length())
                    s == null && d != null -> when (mode) {
                        SyncMode.MIRROR -> SyncPlanItem(rel, SyncActionType.DELETE_DEST, null, d, d.length())
                        SyncMode.TWO_WAY -> SyncPlanItem(rel, SyncActionType.COPY_TO_SOURCE, File(srcRoot, rel), d, d.length())
                        else -> null
                    }
                    s != null && d != null -> {
                        val same = s.length() == d.length() && kotlin.math.abs(s.lastModified() - d.lastModified()) < 2000L
                        when {
                            same -> SyncPlanItem(rel, SyncActionType.IDENTICAL, s, d, s.length())
                            mode == SyncMode.COPY_MISSING -> SyncPlanItem(rel, SyncActionType.IDENTICAL, s, d, s.length())
                            s.lastModified() >= d.lastModified() -> SyncPlanItem(rel, SyncActionType.COPY_TO_DEST, s, d, s.length())
                            mode == SyncMode.TWO_WAY -> SyncPlanItem(rel, SyncActionType.COPY_TO_SOURCE, s, d, d.length())
                            else -> SyncPlanItem(rel, SyncActionType.IDENTICAL, s, d, s.length())
                        }
                    }
                    else -> null
                }
            }
        }

    suspend fun executeSyncPlan(plan: List<SyncPlanItem>): String = withContext(Dispatchers.IO) {
        var copied = 0
        var deleted = 0
        for (item in plan) {
            when (item.action) {
                SyncActionType.COPY_TO_DEST -> {
                    val s = item.sourceFile ?: continue
                    val d = item.destFile ?: continue
                    d.parentFile?.mkdirs()
                    s.copyTo(d, overwrite = true)
                    d.setLastModified(s.lastModified())
                    copied++
                }
                SyncActionType.COPY_TO_SOURCE -> {
                    val s = item.sourceFile ?: continue
                    val d = item.destFile ?: continue
                    s.parentFile?.mkdirs()
                    d.copyTo(s, overwrite = true)
                    s.setLastModified(d.lastModified())
                    copied++
                }
                SyncActionType.DELETE_DEST -> {
                    if (item.destFile?.delete() == true) deleted++
                }
                SyncActionType.IDENTICAL -> Unit
            }
        }
        "Sync complete: $copied file(s) synced, $deleted file(s) removed."
    }

    private fun collectRelativeFiles(root: File): Map<String, File> {
        val map = mutableMapOf<String, File>()
        root.walkTopDown().filter { it.isFile }.forEach { f ->
            map[f.relativeTo(root).path] = f
        }
        return map
    }
}
