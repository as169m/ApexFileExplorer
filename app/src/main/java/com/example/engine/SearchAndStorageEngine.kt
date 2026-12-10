package com.example.engine

import com.example.core.storage.FileCategory
import com.example.core.storage.FileNode
import com.example.core.storage.FormatUtils
import com.example.core.storage.LocalFileSystemProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class SearchFilter(
    val rootPath: String,
    val includeSubfolders: Boolean = true,
    val includeHidden: Boolean = false,
    val caseSensitive: Boolean = false,
    val category: FileCategory? = null
)

data class ParsedSearchQuery(
    val freeTerms: List<String> = emptyList(),
    val extFilter: String? = null,
    val nameFilter: String? = null,
    val folderFilter: String? = null,
    val typeFilter: String? = null,
    val contentFilter: String? = null,
    val regexFilter: Regex? = null,
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val modifiedTodayOnly: Boolean = false
)

class FileSearchEngine(private val localProvider: LocalFileSystemProvider) {

    fun parseQuery(raw: String, caseSensitive: Boolean = false): ParsedSearchQuery {
        val tokens = tokenize(raw)
        val free = mutableListOf<String>()
        var ext: String? = null
        var name: String? = null
        var folder: String? = null
        var type: String? = null
        var content: String? = null
        var regex: Regex? = null
        var minSize: Long? = null
        var maxSize: Long? = null
        var modToday = false

        val regexOpts = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)

        for (token in tokens) {
            val lower = token.lowercase(Locale.US)
            when {
                lower.startsWith("ext:") -> ext = token.substringAfter(":").trim().lowercase(Locale.US)
                lower.startsWith("name:") -> name = token.substringAfter(":").trim()
                lower.startsWith("folder:") -> folder = token.substringAfter(":").trim()
                lower.startsWith("type:") -> type = token.substringAfter(":").trim().lowercase(Locale.US)
                lower.startsWith("content:") -> content = token.substringAfter(":").trim().trim('"')
                lower.startsWith("regex:") -> {
                    val pattern = token.substringAfter(":").trim()
                    regex = runCatching { Regex(pattern, regexOpts) }.getOrNull()
                }
                lower.startsWith("size:>") -> minSize = parseSizeToken(token.substringAfter(":>"))
                lower.startsWith("size:<") -> maxSize = parseSizeToken(token.substringAfter(":<"))
                lower == "modified:today" -> modToday = true
                else -> free.add(token)
            }
        }
        return ParsedSearchQuery(free, ext, name, folder, type, content, regex, minSize, maxSize, modToday)
    }

    suspend fun search(rawQuery: String, filter: SearchFilter, maxResults: Int = 400): List<FileNode> =
        withContext(Dispatchers.IO) {
            val root = File(filter.rootPath)
            if (!root.exists() || !root.canRead()) return@withContext emptyList()
            val parsed = parseQuery(rawQuery, filter.caseSensitive)
            val results = mutableListOf<FileNode>()
            val todayCutoff = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(24)

            val stack = ArrayDeque<File>()
            stack.add(root)
            while (stack.isNotEmpty() && results.size < maxResults) {
                coroutineContext.ensureActive()
                val dir = stack.removeFirst()
                val children = dir.listFiles() ?: continue
                for (file in children) {
                    if (!filter.includeHidden && file.name.startsWith(".")) continue
                    if (file.isDirectory && filter.includeSubfolders) {
                        stack.add(file)
                    }
                    val node = localProvider.fileToNode(file)
                    if (matches(file, node, parsed, filter, todayCutoff)) {
                        results.add(node)
                        if (results.size >= maxResults) break
                    }
                }
            }
            results
        }

    private fun matches(
        file: File,
        node: FileNode,
        q: ParsedSearchQuery,
        filter: SearchFilter,
        todayCutoff: Long
    ): Boolean {
        val ignoreCase = !filter.caseSensitive
        if (filter.category != null && node.category != filter.category) return false
        if (q.extFilter != null && !node.extension.equals(q.extFilter, ignoreCase = true)) return false
        if (q.nameFilter != null && !node.name.contains(q.nameFilter, ignoreCase = ignoreCase)) return false
        if (q.folderFilter != null && !node.displayLocation.contains(q.folderFilter, ignoreCase = ignoreCase)) return false
        if (q.typeFilter != null) {
            val catMatch = node.category.name.equals(q.typeFilter, ignoreCase = true) ||
                node.category.label.contains(q.typeFilter, ignoreCase = true)
            if (!catMatch) return false
        }
        if (q.minSizeBytes != null && node.sizeBytes < q.minSizeBytes) return false
        if (q.maxSizeBytes != null && node.sizeBytes > q.maxSizeBytes) return false
        if (q.modifiedTodayOnly && node.lastModified < todayCutoff) return false
        if (q.regexFilter != null && !q.regexFilter.containsMatchIn(node.name)) return false

        for (term in q.freeTerms) {
            if (term.contains('*') || term.contains('?')) {
                val glob = Regex(
                    "^" + Regex.escape(term).replace("\\*", ".*").replace("\\?", ".") + "$",
                    if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
                )
                if (!glob.matches(node.name)) return false
            } else if (!node.name.contains(term, ignoreCase = ignoreCase)) {
                return false
            }
        }

        if (q.contentFilter != null) {
            if (file.isDirectory || !FormatUtils.isTextEditable(node.extension) || file.length() > 2 * 1024 * 1024) {
                return false
            }
            val found = runCatching {
                file.bufferedReader().useLines { lines ->
                    lines.any { it.contains(q.contentFilter, ignoreCase = ignoreCase) }
                }
            }.getOrDefault(false)
            if (!found) return false
        }

        return true
    }

    private fun tokenize(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (c in input.trim()) {
            when {
                c == '"' -> {
                    inQuotes = !inQuotes
                    current.append(c)
                }
                c.isWhitespace() && !inQuotes -> {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(c)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    private fun parseSizeToken(raw: String): Long? {
        val clean = raw.trim().uppercase(Locale.US)
        val match = Regex("^([0-9]+(?:\\.[0-9]+)?)(B|KB|MB|GB)?$").matchEntire(clean) ?: return null
        val number = match.groupValues[1].toDoubleOrNull() ?: return null
        val mult = when (match.groupValues[2]) {
            "GB" -> 1024L * 1024L * 1024L
            "MB" -> 1024L * 1024L
            "KB" -> 1024L
            else -> 1L
        }
        return (number * mult).toLong()
    }
}

data class FolderSizeEntry(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val fractionOfParent: Float
)

data class CategoryUsage(
    val category: FileCategory,
    val sizeBytes: Long,
    val fileCount: Int
)

data class CleanupCandidateGroup(
    val id: String,
    val title: String,
    val description: String,
    val items: List<FileNode>,
    val recoverableBytes: Long
)

data class StorageAnalysisReport(
    val rootPath: String,
    val scannedFiles: Int,
    val scannedFolders: Int,
    val totalAccessibleBytes: Long,
    val incompleteScan: Boolean,
    val topFolders: List<FolderSizeEntry>,
    val largestFiles: List<FileNode>,
    val categoryBreakdown: List<CategoryUsage>,
    val cleanupGroups: List<CleanupCandidateGroup>
)

class StorageAnalyzerEngine(private val localProvider: LocalFileSystemProvider) {

    suspend fun analyze(rootPath: String, includeHidden: Boolean = false): StorageAnalysisReport =
        withContext(Dispatchers.IO) {
            val root = File(rootPath)
            if (!root.exists() || !root.canRead()) {
                return@withContext StorageAnalysisReport(
                    rootPath, 0, 0, 0L, true, emptyList(), emptyList(), emptyList(), emptyList()
                )
            }

            var totalFiles = 0
            var totalFolders = 0
            var totalBytes = 0L
            var incomplete = false

            val allFiles = mutableListOf<FileNode>()
            val emptyFolders = mutableListOf<FileNode>()
            val tempAndLogs = mutableListOf<FileNode>()
            val apkFiles = mutableListOf<FileNode>()
            val archiveFiles = mutableListOf<FileNode>()
            val categorySizeMap = mutableMapOf<FileCategory, Long>()
            val categoryCountMap = mutableMapOf<FileCategory, Int>()
            val directChildSizes = mutableListOf<Pair<File, Pair<Long, Int>>>()

            val topChildren = root.listFiles() ?: emptyArray()
            for (child in topChildren) {
                coroutineContext.ensureActive()
                if (!includeHidden && child.name.startsWith(".")) continue
                if (child.isDirectory) {
                    totalFolders++
                    val (dirBytes, dirFiles, dirIncomplete) = scanDirectory(
                        dir = child,
                        includeHidden = includeHidden,
                        allFiles = allFiles,
                        emptyFolders = emptyFolders,
                        tempAndLogs = tempAndLogs,
                        apkFiles = apkFiles,
                        archiveFiles = archiveFiles,
                        categorySizeMap = categorySizeMap,
                        categoryCountMap = categoryCountMap
                    )
                    if (dirIncomplete) incomplete = true
                    totalFiles += dirFiles
                    totalBytes += dirBytes
                    directChildSizes.add(child to (dirBytes to dirFiles))
                } else {
                    val node = localProvider.fileToNode(child)
                    totalFiles++
                    totalBytes += node.sizeBytes
                    allFiles.add(node)
                    classifyFile(node, tempAndLogs, apkFiles, archiveFiles, categorySizeMap, categoryCountMap)
                    directChildSizes.add(child to (node.sizeBytes to 1))
                }
            }

            val denom = totalBytes.coerceAtLeast(1L).toFloat()
            val topFolders = directChildSizes
                .sortedByDescending { it.second.first }
                .take(16)
                .map { (file, stats) ->
                    FolderSizeEntry(
                        name = file.name,
                        path = file.absolutePath,
                        sizeBytes = stats.first,
                        fileCount = stats.second,
                        fractionOfParent = (stats.first.toFloat() / denom).coerceIn(0f, 1f)
                    )
                }

            val largestFiles = allFiles.sortedByDescending { it.sizeBytes }.take(30)
            val largeThreshold = 1024L * 1024L // 1 MB+
            val largeCandidates = allFiles.filter { it.sizeBytes >= largeThreshold }.sortedByDescending { it.sizeBytes }

            val cleanupGroups = buildList {
                if (emptyFolders.isNotEmpty()) {
                    add(
                        CleanupCandidateGroup(
                            id = "empty_folders",
                            title = "Empty Folders",
                            description = "Directories with zero files or subfolders",
                            items = emptyFolders,
                            recoverableBytes = 0L
                        )
                    )
                }
                if (tempAndLogs.isNotEmpty()) {
                    add(
                        CleanupCandidateGroup(
                            id = "temp_logs",
                            title = "Temp & Log Files",
                            description = "Accessible .tmp, .bak, and .log artifacts",
                            items = tempAndLogs,
                            recoverableBytes = tempAndLogs.sumOf { it.sizeBytes }
                        )
                    )
                }
                if (apkFiles.isNotEmpty()) {
                    add(
                        CleanupCandidateGroup(
                            id = "apk_installers",
                            title = "APK Installers",
                            description = "Saved Android installer packages",
                            items = apkFiles,
                            recoverableBytes = apkFiles.sumOf { it.sizeBytes }
                        )
                    )
                }
                if (archiveFiles.isNotEmpty()) {
                    add(
                        CleanupCandidateGroup(
                            id = "archives",
                            title = "Archive Files",
                            description = "ZIP, TAR, GZ and compressed packages",
                            items = archiveFiles,
                            recoverableBytes = archiveFiles.sumOf { it.sizeBytes }
                        )
                    )
                }
                if (largeCandidates.isNotEmpty()) {
                    add(
                        CleanupCandidateGroup(
                            id = "large_files",
                            title = "Large Files (> 1 MB)",
                            description = "Review largest files taking space",
                            items = largeCandidates,
                            recoverableBytes = largeCandidates.sumOf { it.sizeBytes }
                        )
                    )
                }
            }

            val categories = categorySizeMap.entries
                .map { CategoryUsage(it.key, it.value, categoryCountMap[it.key] ?: 0) }
                .sortedByDescending { it.sizeBytes }

            StorageAnalysisReport(
                rootPath = rootPath,
                scannedFiles = totalFiles,
                scannedFolders = totalFolders,
                totalAccessibleBytes = totalBytes,
                incompleteScan = incomplete,
                topFolders = topFolders,
                largestFiles = largestFiles,
                categoryBreakdown = categories,
                cleanupGroups = cleanupGroups
            )
        }

    private suspend fun scanDirectory(
        dir: File,
        includeHidden: Boolean,
        allFiles: MutableList<FileNode>,
        emptyFolders: MutableList<FileNode>,
        tempAndLogs: MutableList<FileNode>,
        apkFiles: MutableList<FileNode>,
        archiveFiles: MutableList<FileNode>,
        categorySizeMap: MutableMap<FileCategory, Long>,
        categoryCountMap: MutableMap<FileCategory, Int>
    ): Triple<Long, Int, Boolean> {
        var bytes = 0L
        var count = 0
        var incomplete = false
        val stack = ArrayDeque<File>()
        stack.add(dir)

        while (stack.isNotEmpty()) {
            coroutineContext.ensureActive()
            val curr = stack.removeFirst()
            if (!curr.canRead()) {
                incomplete = true
                continue
            }
            val list = curr.listFiles()
            if (list == null) {
                incomplete = true
                continue
            }
            if (list.isEmpty()) {
                emptyFolders.add(localProvider.fileToNode(curr))
                continue
            }
            for (f in list) {
                if (!includeHidden && f.name.startsWith(".")) continue
                if (f.isDirectory) {
                    stack.add(f)
                } else {
                    val node = localProvider.fileToNode(f)
                    bytes += node.sizeBytes
                    count++
                    allFiles.add(node)
                    classifyFile(node, tempAndLogs, apkFiles, archiveFiles, categorySizeMap, categoryCountMap)
                }
            }
        }
        return Triple(bytes, count, incomplete)
    }

    private fun classifyFile(
        node: FileNode,
        tempAndLogs: MutableList<FileNode>,
        apkFiles: MutableList<FileNode>,
        archiveFiles: MutableList<FileNode>,
        categorySizeMap: MutableMap<FileCategory, Long>,
        categoryCountMap: MutableMap<FileCategory, Int>
    ) {
        categorySizeMap[node.category] = (categorySizeMap[node.category] ?: 0L) + node.sizeBytes
        categoryCountMap[node.category] = (categoryCountMap[node.category] ?: 0) + 1
        when (node.extension) {
            "tmp", "bak", "log", "cache" -> tempAndLogs.add(node)
            "apk", "apks" -> apkFiles.add(node)
            "zip", "7z", "tar", "gz", "rar" -> archiveFiles.add(node)
        }
    }
}

data class DuplicateGroup(
    val sha256: String,
    val fileSize: Long,
    val files: List<FileNode>
) {
    val potentialSavingsBytes: Long
        get() = fileSize * (files.size - 1).coerceAtLeast(0)
}

/**
 * Staged exact duplicate finder:
 * 1. Group files by exact byte size
 * 2. Compute fast 8KB partial SHA-256 hash
 * 3. Compute full streaming SHA-256 hash on remaining candidates
 */
class DuplicateFinderEngine(private val localProvider: LocalFileSystemProvider) {

    suspend fun findDuplicates(rootPath: String, includeHidden: Boolean = false): List<DuplicateGroup> =
        withContext(Dispatchers.IO) {
            val root = File(rootPath)
            if (!root.exists() || !root.canRead()) return@withContext emptyList()

            val bySize = mutableMapOf<Long, MutableList<File>>()
            val stack = ArrayDeque<File>()
            stack.add(root)
            while (stack.isNotEmpty()) {
                coroutineContext.ensureActive()
                val dir = stack.removeFirst()
                val children = dir.listFiles() ?: continue
                for (f in children) {
                    if (!includeHidden && f.name.startsWith(".")) continue
                    if (f.isDirectory) {
                        stack.add(f)
                    } else if (f.length() > 0L) {
                        bySize.getOrPut(f.length()) { mutableListOf() }.add(f)
                    }
                }
            }

            // Stage 2: partial 8KB hash
            val byPartialHash = mutableMapOf<String, MutableList<File>>()
            for ((size, group) in bySize) {
                if (group.size < 2) continue
                for (f in group) {
                    coroutineContext.ensureActive()
                    val partial = computePartialHash(f) ?: continue
                    byPartialHash.getOrPut("$size:$partial") { mutableListOf() }.add(f)
                }
            }

            // Stage 3: full SHA-256 hash
            val byFullHash = mutableMapOf<String, MutableList<File>>()
            for ((_, group) in byPartialHash) {
                if (group.size < 2) continue
                for (f in group) {
                    coroutineContext.ensureActive()
                    val full = computeFullSha256(f) ?: continue
                    byFullHash.getOrPut(full) { mutableListOf() }.add(f)
                }
            }

            byFullHash.entries
                .filter { it.value.size >= 2 }
                .map { (hash, files) ->
                    DuplicateGroup(
                        sha256 = hash,
                        fileSize = files.first().length(),
                        files = files.map { localProvider.fileToNode(it) }.sortedByDescending { it.lastModified }
                    )
                }
                .sortedByDescending { it.potentialSavingsBytes }
        }

    private fun computePartialHash(file: File): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(8192)
        FileInputStream(file).use { input ->
            val read = input.read(buf)
            if (read > 0) md.update(buf, 0, read)
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun computeFullSha256(file: File): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        FileInputStream(file).use { input ->
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                md.update(buf, 0, read)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()
}
