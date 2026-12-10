package com.example.engine

import com.example.core.database.ApexDao
import com.example.core.database.FileActivityEntity
import com.example.core.database.RecycleBinEntity
import com.example.core.storage.ConflictStrategy
import com.example.core.storage.FileNode
import com.example.core.storage.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

enum class ClipboardMode { COPY, CUT }

data class ClipboardEntry(
    val node: FileNode,
    val mode: ClipboardMode,
    val addedAt: Long = System.currentTimeMillis()
)

enum class TransferState { RUNNING, COMPLETED, FAILED, CANCELLED }

data class TransferJob(
    val id: String = UUID.randomUUID().toString(),
    val operationType: String, // COPY, MOVE, DELETE, EXTRACT, COMPRESS, BACKUP
    val currentFile: String,
    val destinationPath: String,
    val filesCompleted: Int,
    val totalFiles: Int,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val state: TransferState,
    val errorMessage: String? = null
) {
    val progress: Float
        get() = when {
            totalBytes > 0L -> (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            totalFiles > 0 -> (filesCompleted.toFloat() / totalFiles.toFloat()).coerceIn(0f, 1f)
            state == TransferState.COMPLETED -> 1f
            else -> 0f
        }
}

data class ConflictCandidate(
    val sourceFile: File,
    val existingDestFile: File
)

data class OperationSummary(
    val succeededCount: Int,
    val skippedCount: Int,
    val failedMessages: List<String>,
    val totalBytes: Long
)

class FileClipboardManager {
    private val _entries = MutableStateFlow<List<ClipboardEntry>>(emptyList())
    val entries: StateFlow<List<ClipboardEntry>> = _entries.asStateFlow()

    fun setItems(nodes: List<FileNode>, mode: ClipboardMode) {
        _entries.value = nodes.map { ClipboardEntry(it, mode) }
    }

    fun removeItem(path: String) {
        _entries.value = _entries.value.filterNot { it.node.path == path }
    }

    fun clear() {
        _entries.value = emptyList()
    }
}

class FileOperationManager(
    private val dao: ApexDao,
    private val trashRoot: File
) {
    private val _activeJobs = MutableStateFlow<List<TransferJob>>(emptyList())
    val activeJobs: StateFlow<List<TransferJob>> = _activeJobs.asStateFlow()

    private val cancelledIds = mutableSetOf<String>()

    fun cancelJob(jobId: String) {
        cancelledIds.add(jobId)
    }

    fun clearFinishedJobs() {
        _activeJobs.value = _activeJobs.value.filter { it.state == TransferState.RUNNING }
    }

    fun detectConflicts(sourcePaths: List<String>, destinationDir: File): List<ConflictCandidate> {
        return sourcePaths.mapNotNull { path ->
            val src = File(path)
            val dst = File(destinationDir, src.name)
            if (src.exists() && dst.exists() && src.canonicalPath != dst.canonicalPath) {
                ConflictCandidate(src, dst)
            } else {
                null
            }
        }
    }

    suspend fun copyOrMoveFiles(
        sourcePaths: List<String>,
        destinationDirPath: String,
        isMove: Boolean,
        conflictStrategy: ConflictStrategy = ConflictStrategy.KEEP_BOTH,
        recordHistory: Boolean = true
    ): OperationSummary = withContext(Dispatchers.IO) {
        val destDir = File(destinationDirPath)
        if (!destDir.exists() || !destDir.isDirectory) {
            return@withContext OperationSummary(0, 0, listOf("Destination folder not found"), 0L)
        }

        val allSources = sourcePaths.map { File(it) }.filter { it.exists() }
        val totalBytes = allSources.sumOf { calculateSize(it) }
        val jobId = UUID.randomUUID().toString()
        val opName = if (isMove) "MOVE" else "COPY"
        val startTime = System.currentTimeMillis()

        upsertJob(
            TransferJob(
                id = jobId,
                operationType = opName,
                currentFile = allSources.firstOrNull()?.name ?: "",
                destinationPath = destinationDirPath,
                filesCompleted = 0,
                totalFiles = allSources.size,
                bytesTransferred = 0L,
                totalBytes = totalBytes,
                speedBytesPerSec = 0L,
                state = TransferState.RUNNING
            )
        )

        var succeeded = 0
        var skipped = 0
        var transferred = 0L
        val failures = mutableListOf<String>()

        for ((idx, src) in allSources.withIndex()) {
            coroutineContext.ensureActive()
            if (jobId in cancelledIds) {
                updateJobState(jobId, TransferState.CANCELLED, "Cancelled by user")
                return@withContext OperationSummary(succeeded, skipped, failures + "Cancelled", transferred)
            }

            // Prevent copying/moving a folder into itself
            if (src.isDirectory && destDir.canonicalPath.startsWith(src.canonicalPath)) {
                failures.add("Cannot ${opName.lowercase()} '${src.name}' into itself")
                continue
            }

            var target = File(destDir, src.name)
            if (target.exists()) {
                when (conflictStrategy) {
                    ConflictStrategy.SKIP -> {
                        skipped++
                        continue
                    }
                    ConflictStrategy.KEEP_BOTH -> {
                        target = generateUniqueTarget(destDir, src.name)
                    }
                    ConflictStrategy.REPLACE_IF_NEWER -> {
                        if (src.lastModified() <= target.lastModified()) {
                            skipped++
                            continue
                        }
                    }
                    ConflictStrategy.REPLACE_IF_LARGER -> {
                        if (src.length() <= target.length()) {
                            skipped++
                            continue
                        }
                    }
                    ConflictStrategy.REPLACE -> {
                        if (src.canonicalPath == target.canonicalPath) {
                            skipped++
                            continue
                        }
                    }
                }
            }

            val result = runCatching {
                if (isMove && !target.exists() && src.renameTo(target)) {
                    transferred += calculateSize(target)
                } else {
                    // Safe cross-storage copy -> verify -> delete source ONLY after verified copy
                    copyRecursiveVerified(src, target) { chunk ->
                        transferred += chunk
                        val elapsedMs = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                        val speed = (transferred * 1000L) / elapsedMs
                        upsertJob(
                            TransferJob(
                                id = jobId,
                                operationType = opName,
                                currentFile = src.name,
                                destinationPath = destinationDirPath,
                                filesCompleted = idx,
                                totalFiles = allSources.size,
                                bytesTransferred = transferred,
                                totalBytes = totalBytes,
                                speedBytesPerSec = speed,
                                state = TransferState.RUNNING
                            )
                        )
                    }
                    if (isMove) {
                        val verified = verifyCopy(src, target)
                        if (!verified) {
                            error("Destination verification failed for ${src.name}; source preserved.")
                        }
                        if (!src.deleteRecursively()) {
                            error("Copied safely, but could not remove original ${src.name}")
                        }
                    }
                }
            }

            if (result.isSuccess) {
                succeeded++
            } else {
                failures.add("${src.name}: ${result.exceptionOrNull()?.message ?: "Failed"}")
            }
        }

        val finalState = if (failures.isEmpty()) TransferState.COMPLETED else TransferState.FAILED
        upsertJob(
            TransferJob(
                id = jobId,
                operationType = opName,
                currentFile = allSources.lastOrNull()?.name ?: "",
                destinationPath = destinationDirPath,
                filesCompleted = succeeded,
                totalFiles = allSources.size,
                bytesTransferred = transferred,
                totalBytes = totalBytes,
                speedBytesPerSec = 0L,
                state = finalState,
                errorMessage = failures.firstOrNull()
            )
        )

        if (recordHistory) {
            dao.insertActivity(
                FileActivityEntity(
                    operationType = opName,
                    sourcePath = allSources.firstOrNull()?.parent ?: "",
                    destinationPath = destinationDirPath,
                    fileCount = succeeded,
                    totalBytes = transferred,
                    status = if (failures.isEmpty()) "SUCCESS" else "PARTIAL",
                    message = "$opName $succeeded item(s), skipped $skipped"
                )
            )
        }

        OperationSummary(succeeded, skipped, failures, transferred)
    }

    suspend fun deleteFiles(
        paths: List<String>,
        useRecycleBin: Boolean,
        retentionDays: Int,
        recordHistory: Boolean = true
    ): OperationSummary = withContext(Dispatchers.IO) {
        if (!trashRoot.exists()) trashRoot.mkdirs()
        var succeeded = 0
        var totalBytes = 0L
        val failures = mutableListOf<String>()

        for (path in paths) {
            val file = File(path)
            if (!file.exists()) continue
            val size = calculateSize(file)
            val opResult = runCatching {
                if (useRecycleBin) {
                    val trashFile = File(trashRoot, "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}_${file.name}")
                    val moved = file.renameTo(trashFile)
                    if (!moved) {
                        copyRecursiveVerified(file, trashFile) {}
                        if (!verifyCopy(file, trashFile)) error("Failed staging file into recycle bin")
                        file.deleteRecursively()
                    }
                    val expiresAt = if (retentionDays <= 0) {
                        Long.MAX_VALUE
                    } else {
                        System.currentTimeMillis() + TimeUnit.DAYS.toMillis(retentionDays.toLong())
                    }
                    dao.insertRecycleBinItem(
                        RecycleBinEntity(
                            originalPath = file.absolutePath,
                            trashPath = trashFile.absolutePath,
                            fileName = file.name,
                            isDirectory = trashFile.isDirectory,
                            sizeBytes = size,
                            expiresAt = expiresAt
                        )
                    )
                } else {
                    if (!file.deleteRecursively()) error("Unable to permanently delete ${file.name}")
                }
            }
            if (opResult.isSuccess) {
                succeeded++
                totalBytes += size
            } else {
                failures.add("${file.name}: ${opResult.exceptionOrNull()?.message}")
            }
        }

        if (recordHistory && succeeded > 0) {
            dao.insertActivity(
                FileActivityEntity(
                    operationType = if (useRecycleBin) "TRASH" else "DELETE",
                    sourcePath = paths.firstOrNull() ?: "",
                    destinationPath = if (useRecycleBin) "Recycle Bin" else null,
                    fileCount = succeeded,
                    totalBytes = totalBytes,
                    status = if (failures.isEmpty()) "SUCCESS" else "PARTIAL",
                    message = if (useRecycleBin) "Moved $succeeded item(s) to Recycle Bin" else "Permanently deleted $succeeded item(s)"
                )
            )
        }
        OperationSummary(succeeded, 0, failures, totalBytes)
    }

    suspend fun restoreFromRecycleBin(item: RecycleBinEntity, customDestinationDir: String? = null): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trashFile = File(item.trashPath)
                if (!trashFile.exists()) {
                    dao.deleteRecycleBinItem(item.id)
                    error("Trashed file no longer exists on disk")
                }
                val desiredTarget = if (customDestinationDir != null) {
                    File(customDestinationDir, item.fileName)
                } else {
                    File(item.originalPath)
                }
                desiredTarget.parentFile?.mkdirs()
                val finalTarget = if (desiredTarget.exists()) {
                    generateUniqueTarget(desiredTarget.parentFile!!, desiredTarget.name)
                } else {
                    desiredTarget
                }
                if (!trashFile.renameTo(finalTarget)) {
                    copyRecursiveVerified(trashFile, finalTarget) {}
                    if (!verifyCopy(trashFile, finalTarget)) error("Restore verification failed")
                    trashFile.deleteRecursively()
                }
                dao.deleteRecycleBinItem(item.id)
                dao.insertActivity(
                    FileActivityEntity(
                        operationType = "RESTORE",
                        sourcePath = "Recycle Bin",
                        destinationPath = finalTarget.absolutePath,
                        fileCount = 1,
                        totalBytes = item.sizeBytes,
                        status = "SUCCESS",
                        message = "Restored ${item.fileName}"
                    )
                )
                finalTarget
            }
        }

    suspend fun permanentlyDeleteRecycleItem(item: RecycleBinEntity) = withContext(Dispatchers.IO) {
        File(item.trashPath).deleteRecursively()
        dao.deleteRecycleBinItem(item.id)
    }

    suspend fun emptyRecycleBin() = withContext(Dispatchers.IO) {
        val items = dao.getAllRecycleBinItems()
        items.forEach { File(it.trashPath).deleteRecursively() }
        dao.clearRecycleBinTable()
    }

    suspend fun purgeExpiredRecycleItems() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.getAllRecycleBinItems().filter { it.expiresAt < now }.forEach {
            File(it.trashPath).deleteRecursively()
            dao.deleteRecycleBinItem(it.id)
        }
    }

    fun generateUniqueTarget(dir: File, originalName: String): File {
        val base = originalName.substringBeforeLast('.', originalName)
        val ext = originalName.substringAfterLast('.', "")
        var index = 1
        while (true) {
            val candidateName = if (ext.isNotEmpty() && originalName.contains('.')) {
                "${base}_($index).$ext"
            } else {
                "${base}_($index)"
            }
            val candidate = File(dir, candidateName)
            if (!candidate.exists()) return candidate
            index++
        }
    }

    private fun copyRecursiveVerified(src: File, dst: File, onBytes: (Long) -> Unit) {
        if (src.isDirectory) {
            if (!dst.exists()) dst.mkdirs()
            src.listFiles()?.forEach { child ->
                copyRecursiveVerified(child, File(dst, child.name), onBytes)
            }
        } else {
            dst.parentFile?.mkdirs()
            val buffer = ByteArray(64 * 1024)
            FileInputStream(src).use { input ->
                FileOutputStream(dst).use { output ->
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        onBytes(read.toLong())
                    }
                    output.flush()
                }
            }
            dst.setLastModified(src.lastModified())
        }
    }

    private fun verifyCopy(src: File, dst: File): Boolean {
        if (!dst.exists()) return false
        if (src.isFile) return dst.isFile && src.length() == dst.length()
        if (src.isDirectory) {
            val children = src.listFiles() ?: return true
            return children.all { verifyCopy(it, File(dst, it.name)) }
        }
        return true
    }

    private fun calculateSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { calculateSize(it) } ?: 0L
    }

    private fun upsertJob(job: TransferJob) {
        val current = _activeJobs.value.toMutableList()
        val idx = current.indexOfFirst { it.id == job.id }
        if (idx >= 0) current[idx] = job else current.add(0, job)
        _activeJobs.value = current.take(25)
    }

    private fun updateJobState(jobId: String, state: TransferState, error: String?) {
        _activeJobs.value = _activeJobs.value.map {
            if (it.id == jobId) it.copy(state = state, errorMessage = error) else it
        }
    }
}
