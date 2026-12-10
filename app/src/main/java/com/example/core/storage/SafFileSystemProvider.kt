package com.example.core.storage

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.InputStream
import java.io.OutputStream

/**
 * Storage Access Framework (SAF) document tree provider for SD cards, USB OTG, and user-authorized folders.
 * Preserves honest content URIs rather than fabricating filesystem paths.
 */
class SafFileSystemProvider(private val context: Context) : FileSystemProvider {
    override val providerType: FileProviderType = FileProviderType.SAF

    override fun getCapabilities(): StorageCapabilities = StorageCapabilities(
        canRead = true,
        canWrite = true,
        canDelete = true,
        canRename = true,
        supportsRecycleBin = false,
        supportsRandomAccess = false,
        exposesRealPath = false
    )

    override suspend fun listChildren(path: String, showHidden: Boolean): Result<List<FileNode>> = runCatching {
        val treeUri = Uri.parse(path)
        val docId = if (DocumentsContract.isDocumentUri(context, treeUri)) {
            DocumentsContract.getDocumentId(treeUri)
        } else {
            DocumentsContract.getTreeDocumentId(treeUri)
        }
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_FLAGS
        )
        val result = mutableListOf<FileNode>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            val flagIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)
            while (cursor.moveToNext()) {
                val childDocId = cursor.getString(idIdx) ?: continue
                val name = cursor.getString(nameIdx) ?: "Untitled"
                if (!showHidden && name.startsWith(".")) continue
                val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                val flags = if (flagIdx >= 0 && !cursor.isNull(flagIdx)) cursor.getInt(flagIdx) else 0
                val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
                result.add(
                    FileNode(
                        id = childUri.toString(),
                        name = name,
                        path = childUri.toString(),
                        displayLocation = "SAF Document Tree",
                        isDirectory = isDir,
                        sizeBytes = size,
                        lastModified = modified,
                        extension = ext,
                        mimeType = mime,
                        category = FormatUtils.detectCategory(ext, isDir),
                        isHidden = name.startsWith("."),
                        canRead = true,
                        canWrite = (flags and DocumentsContract.Document.FLAG_SUPPORTS_WRITE) != 0 ||
                            (flags and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0,
                        providerType = FileProviderType.SAF,
                        contentUri = childUri.toString()
                    )
                )
            }
        }
        result
    }

    override suspend fun getMetadata(path: String): Result<FileNode> = runCatching {
        val uri = Uri.parse(path)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0) ?: "Document"
                val mime = cursor.getString(1) ?: "application/octet-stream"
                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                val size = if (!cursor.isNull(2)) cursor.getLong(2) else 0L
                val mod = if (!cursor.isNull(3)) cursor.getLong(3) else 0L
                val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
                return@runCatching FileNode(
                    id = path,
                    name = name,
                    path = path,
                    displayLocation = "SAF Provider",
                    isDirectory = isDir,
                    sizeBytes = size,
                    lastModified = mod,
                    extension = ext,
                    mimeType = mime,
                    category = FormatUtils.detectCategory(ext, isDir),
                    isHidden = name.startsWith("."),
                    canRead = true,
                    canWrite = true,
                    providerType = FileProviderType.SAF,
                    contentUri = path
                )
            }
        }
        error("Unable to inspect SAF document URI")
    }

    override suspend fun openReadStream(path: String): Result<InputStream> = runCatching {
        context.contentResolver.openInputStream(Uri.parse(path))
            ?: error("Unable to open read stream for SAF document")
    }

    override suspend fun openWriteStream(path: String): Result<OutputStream> = runCatching {
        context.contentResolver.openOutputStream(Uri.parse(path))
            ?: error("Unable to open write stream for SAF document")
    }

    override suspend fun createFile(parentPath: String, name: String): Result<FileNode> = runCatching {
        require(FormatUtils.isValidFileName(name)) { "Invalid filename" }
        val parentUri = Uri.parse(parentPath)
        val ext = name.substringAfterLast('.', "")
        val created = DocumentsContract.createDocument(
            context.contentResolver,
            parentUri,
            FormatUtils.detectMimeType(ext),
            name
        ) ?: error("SAF provider refused file creation")
        getMetadata(created.toString()).getOrThrow()
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileNode> = runCatching {
        require(FormatUtils.isValidFileName(name)) { "Invalid folder name" }
        val parentUri = Uri.parse(parentPath)
        val created = DocumentsContract.createDocument(
            context.contentResolver,
            parentUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            name
        ) ?: error("SAF provider refused folder creation")
        getMetadata(created.toString()).getOrThrow()
    }

    override suspend fun rename(path: String, newName: String): Result<FileNode> = runCatching {
        require(FormatUtils.isValidFileName(newName)) { "Invalid name" }
        val renamed = DocumentsContract.renameDocument(context.contentResolver, Uri.parse(path), newName)
            ?: error("SAF rename failed")
        getMetadata(renamed.toString()).getOrThrow()
    }

    override suspend fun delete(path: String): Result<Boolean> = runCatching {
        DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(path))
    }
}
