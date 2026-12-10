package com.example.core.storage

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

interface FileSystemProvider {
    val providerType: FileProviderType
    fun getCapabilities(): StorageCapabilities
    suspend fun listChildren(path: String, showHidden: Boolean = false): Result<List<FileNode>>
    suspend fun getMetadata(path: String): Result<FileNode>
    suspend fun openReadStream(path: String): Result<InputStream>
    suspend fun openWriteStream(path: String): Result<OutputStream>
    suspend fun createFile(parentPath: String, name: String): Result<FileNode>
    suspend fun createDirectory(parentPath: String, name: String): Result<FileNode>
    suspend fun rename(path: String, newName: String): Result<FileNode>
    suspend fun delete(path: String): Result<Boolean>
}

class LocalFileSystemProvider : FileSystemProvider {
    override val providerType: FileProviderType = FileProviderType.LOCAL

    override fun getCapabilities(): StorageCapabilities = StorageCapabilities(
        canRead = true,
        canWrite = true,
        canDelete = true,
        canRename = true,
        supportsRecycleBin = true,
        supportsRandomAccess = true,
        exposesRealPath = true
    )

    override suspend fun listChildren(path: String, showHidden: Boolean): Result<List<FileNode>> = runCatching {
        val dir = File(path)
        if (!dir.exists()) error("Directory not found: $path")
        if (!dir.isDirectory) error("Not a directory: $path")
        if (!dir.canRead()) error("Permission denied reading directory: $path")
        val raw = dir.listFiles() ?: emptyArray()
        raw.asSequence()
            .filter { showHidden || !it.name.startsWith(".") }
            .map { fileToNode(it) }
            .toList()
    }

    override suspend fun getMetadata(path: String): Result<FileNode> = runCatching {
        val file = File(path)
        if (!file.exists()) error("File not found: $path")
        fileToNode(file)
    }

    override suspend fun openReadStream(path: String): Result<InputStream> = runCatching {
        FileInputStream(File(path))
    }

    override suspend fun openWriteStream(path: String): Result<OutputStream> = runCatching {
        FileOutputStream(File(path))
    }

    override suspend fun createFile(parentPath: String, name: String): Result<FileNode> = runCatching {
        require(FormatUtils.isValidFileName(name)) { "Invalid filename: $name" }
        val parent = File(parentPath)
        require(parent.exists() && parent.isDirectory) { "Invalid destination folder" }
        val target = File(parent, name)
        if (target.exists()) error("File already exists: $name")
        if (!target.createNewFile()) error("Could not create file: $name")
        fileToNode(target)
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileNode> = runCatching {
        require(FormatUtils.isValidFileName(name)) { "Invalid folder name: $name" }
        val parent = File(parentPath)
        require(parent.exists() && parent.isDirectory) { "Invalid destination folder" }
        val target = File(parent, name)
        if (target.exists()) error("Folder already exists: $name")
        if (!target.mkdirs()) error("Could not create folder: $name")
        fileToNode(target)
    }

    override suspend fun rename(path: String, newName: String): Result<FileNode> = runCatching {
        require(FormatUtils.isValidFileName(newName)) { "Invalid name: $newName" }
        val source = File(path)
        require(source.exists()) { "Source does not exist" }
        val dest = File(source.parentFile ?: error("Cannot rename root"), newName)
        if (dest.exists()) error("A file or folder named '$newName' already exists")
        if (!source.renameTo(dest)) error("Rename failed")
        fileToNode(dest)
    }

    override suspend fun delete(path: String): Result<Boolean> = runCatching {
        val target = File(path)
        if (!target.exists()) return@runCatching true
        target.deleteRecursively()
    }

    fun fileToNode(file: File): FileNode {
        val isDir = file.isDirectory
        val ext = if (isDir) "" else file.extension.lowercase()
        val count = if (isDir && file.canRead()) file.list()?.size else null
        return FileNode(
            id = file.absolutePath,
            name = file.name.ifEmpty { "/" },
            path = file.absolutePath,
            displayLocation = file.parent ?: "/",
            isDirectory = isDir,
            sizeBytes = if (isDir) 0L else file.length(),
            lastModified = file.lastModified(),
            extension = ext,
            mimeType = if (isDir) "inode/directory" else FormatUtils.detectMimeType(ext),
            category = FormatUtils.detectCategory(ext, isDir),
            isHidden = file.name.startsWith("."),
            canRead = file.canRead(),
            canWrite = file.canWrite(),
            childCount = count,
            providerType = FileProviderType.LOCAL
        )
    }

    fun sortNodes(
        nodes: List<FileNode>,
        option: SortOption,
        direction: SortDirection,
        foldersFirst: Boolean
    ): List<FileNode> {
        val comparator = Comparator<FileNode> { a, b ->
            if (foldersFirst && a.isDirectory != b.isDirectory) {
                return@Comparator if (a.isDirectory) -1 else 1
            }
            val primary = when (option) {
                SortOption.NATURAL -> FormatUtils.naturalCompare(a.name, b.name)
                SortOption.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                SortOption.SIZE -> a.sizeBytes.compareTo(b.sizeBytes)
                SortOption.DATE_MODIFIED -> a.lastModified.compareTo(b.lastModified)
                SortOption.EXTENSION -> a.extension.compareTo(b.extension, ignoreCase = true)
                    .let { if (it == 0) FormatUtils.naturalCompare(a.name, b.name) else it }
            }
            if (direction == SortDirection.ASCENDING) primary else -primary
        }
        return nodes.sortedWith(comparator)
    }
}
