package com.example.core.storage

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FileProviderType {
    LOCAL,
    SAF,
    ARCHIVE,
    VAULT,
    NETWORK
}

enum class FileCategory(val label: String) {
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Music"),
    DOCUMENTS("Documents"),
    DOWNLOADS("Downloads"),
    APK("APK"),
    ARCHIVES("Archives"),
    CODE("Source Code"),
    EBOOKS("E-Books"),
    FONTS("Fonts"),
    OTHER("Other")
}

enum class ViewMode(val label: String) {
    DETAILED_LIST("Detailed List"),
    COMPACT_LIST("Compact List"),
    ICON_GRID("Icon Grid"),
    DEVELOPER_LIST("Developer View")
}

enum class SortOption(val label: String) {
    NATURAL("Natural Name"),
    NAME("Alphabetical"),
    SIZE("Size"),
    DATE_MODIFIED("Date Modified"),
    EXTENSION("Extension")
}

enum class SortDirection {
    ASCENDING,
    DESCENDING
}

enum class ConflictStrategy(val label: String) {
    REPLACE("Replace"),
    SKIP("Skip"),
    KEEP_BOTH("Keep Both"),
    REPLACE_IF_NEWER("Replace if Newer"),
    REPLACE_IF_LARGER("Replace if Larger")
}

data class StorageCapabilities(
    val canRead: Boolean = true,
    val canWrite: Boolean = true,
    val canDelete: Boolean = true,
    val canRename: Boolean = true,
    val supportsRecycleBin: Boolean = true,
    val supportsRandomAccess: Boolean = true,
    val exposesRealPath: Boolean = true
)

data class FileNode(
    val id: String,
    val name: String,
    val path: String,
    val displayLocation: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String,
    val mimeType: String,
    val category: FileCategory,
    val isHidden: Boolean,
    val canRead: Boolean,
    val canWrite: Boolean,
    val childCount: Int? = null,
    val providerType: FileProviderType = FileProviderType.LOCAL,
    val contentUri: String? = null
)

data class StorageVolumeInfo(
    val id: String,
    val label: String,
    val rootPath: String,
    val providerType: FileProviderType,
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val isAccessible: Boolean,
    val description: String
)

data class PermissionMatrixRow(
    val androidVersion: String,
    val apiRange: String,
    val primaryAccess: String,
    val notes: String
)

object FormatUtils {
    private val sizeDf = DecimalFormat("#,##0.#")
    private val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.US)

    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIdx = 0
        while (value >= 1024.0 && unitIdx < units.lastIndex) {
            value /= 1024.0
            unitIdx++
        }
        return "${sizeDf.format(value)} ${units[unitIdx]}"
    }

    fun formatDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Unknown"
        return dateFormat.format(Date(timestampMs))
    }

    fun isValidFileName(name: String): Boolean {
        if (name.isBlank() || name == "." || name == "..") return false
        val forbidden = charArrayOf('/', '\\', '\u0000', ':', '*', '?', '"', '<', '>', '|')
        return name.none { it in forbidden }
    }

    fun detectCategory(extension: String, isDirectory: Boolean = false): FileCategory {
        if (isDirectory) return FileCategory.OTHER
        return when (extension.lowercase(Locale.US)) {
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heif", "heic", "svg", "ico" -> FileCategory.IMAGES
            "mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v" -> FileCategory.VIDEOS
            "mp3", "wav", "flac", "ogg", "aac", "m4a", "opus" -> FileCategory.AUDIO
            "pdf", "txt", "md", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "rtf", "log" -> FileCategory.DOCUMENTS
            "apk", "apks", "xapk", "aab" -> FileCategory.APK
            "zip", "7z", "tar", "gz", "tgz", "bz2", "xz", "rar", "jar" -> FileCategory.ARCHIVES
            "kt", "kts", "java", "js", "jsx", "ts", "tsx", "py", "php", "c", "cpp", "h", "hpp",
            "cs", "go", "rs", "rb", "swift", "sql", "json", "xml", "yaml", "yml", "toml", "ini",
            "env", "html", "htm", "css", "scss", "sh", "bash", "gradle", "dockerfile", "gitignore" -> FileCategory.CODE
            "epub", "mobi", "azw3", "fb2" -> FileCategory.EBOOKS
            "ttf", "otf", "woff", "woff2" -> FileCategory.FONTS
            else -> FileCategory.OTHER
        }
    }

    fun detectMimeType(extension: String): String {
        return when (extension.lowercase(Locale.US)) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "gz", "tgz" -> "application/gzip"
            "apk" -> "application/vnd.android.package-archive"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "js" -> "application/javascript"
            "csv" -> "text/csv"
            "md" -> "text/markdown"
            "kt", "java", "py", "php", "txt", "log", "sh", "sql", "yaml", "yml", "toml", "ini", "env" -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    fun isTextEditable(extension: String): Boolean {
        val ext = extension.lowercase(Locale.US)
        return ext in setOf(
            "txt", "md", "json", "xml", "yaml", "yml", "toml", "ini", "env", "csv", "log",
            "kt", "kts", "java", "js", "jsx", "ts", "tsx", "py", "php", "c", "cpp", "h",
            "cs", "go", "rs", "sql", "html", "htm", "css", "sh", "gradle", "properties",
            "gitignore", "dockerfile", "conf", "cfg"
        )
    }

    /**
     * Natural alphanumeric comparator so file2.txt comes before file10.txt.
     */
    fun naturalCompare(a: String, b: String): Int {
        var ia = 0
        var ib = 0
        while (ia < a.length && ib < b.length) {
            val ca = a[ia]
            val cb = b[ib]
            if (ca.isDigit() && cb.isDigit()) {
                var numA = 0L
                while (ia < a.length && a[ia].isDigit()) {
                    numA = (numA * 10 + (a[ia] - '0')).coerceAtMost(Long.MAX_VALUE / 10)
                    ia++
                }
                var numB = 0L
                while (ib < b.length && b[ib].isDigit()) {
                    numB = (numB * 10 + (b[ib] - '0')).coerceAtMost(Long.MAX_VALUE / 10)
                    ib++
                }
                if (numA != numB) return numA.compareTo(numB)
            } else {
                val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (cmp != 0) return cmp
                ia++
                ib++
            }
        }
        return a.length.compareTo(b.length)
    }
}
