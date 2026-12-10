package com.example.engine

import com.example.core.database.ApexDao
import com.example.core.database.VaultItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.coroutineContext

data class ArchiveEntryInfo(
    val name: String,
    val isDirectory: Boolean,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val crc: Long,
    val lastModified: Long
)

data class ArchiveIntegrityReport(
    val archivePath: String,
    val totalEntries: Int,
    val totalCompressedBytes: Long,
    val totalUncompressedBytes: Long,
    val isValid: Boolean,
    val warnings: List<String>
)

/**
 * Safe ZIP archive manager with Zip Slip canonical path validation and decompression bomb guards.
 */
class ArchiveEngine {
    companion object {
        private const val MAX_EXTRACT_BYTES = 2L * 1024L * 1024L * 1024L // 2 GB safety cap
        private const val MAX_ENTRIES = 10_000
    }

    suspend fun listZipEntries(zipPath: String): Result<List<ArchiveEntryInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(zipPath)
            require(file.exists() && file.canRead()) { "Archive not readable" }
            ZipFile(file).use { zf ->
                val list = mutableListOf<ArchiveEntryInfo>()
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    coroutineContext.ensureActive()
                    val e = entries.nextElement()
                    list.add(
                        ArchiveEntryInfo(
                            name = e.name,
                            isDirectory = e.isDirectory,
                            compressedSize = e.compressedSize.coerceAtLeast(0L),
                            uncompressedSize = e.size.coerceAtLeast(0L),
                            crc = e.crc,
                            lastModified = e.time
                        )
                    )
                }
                list.sortedWith(compareByDescending<ArchiveEntryInfo> { it.isDirectory }.thenBy { it.name })
            }
        }
    }

    suspend fun createZip(
        sourcePaths: List<String>,
        destinationZipPath: String,
        compressionLevel: Int = 6
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outZip = File(destinationZipPath)
            outZip.parentFile?.mkdirs()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outZip))).use { zos ->
                zos.setLevel(compressionLevel.coerceIn(0, 9))
                for (path in sourcePaths) {
                    coroutineContext.ensureActive()
                    val src = File(path)
                    if (!src.exists()) continue
                    if (src.isDirectory) {
                        addFolderToZip(src, src.name, zos)
                    } else {
                        addFileToZip(src, src.name, zos)
                    }
                }
            }
            outZip
        }
    }

    suspend fun extractZipSafely(
        zipPath: String,
        destinationDirPath: String,
        selectedEntryNames: Set<String>? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = File(destinationDirPath).apply { mkdirs() }
            val canonicalDest = destDir.canonicalPath + File.separator
            var extractedCount = 0
            var totalBytesExtracted = 0L

            ZipInputStream(BufferedInputStream(FileInputStream(File(zipPath)))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    coroutineContext.ensureActive()
                    if (extractedCount >= MAX_ENTRIES) {
                        error("Archive exceeds maximum safe entry count ($MAX_ENTRIES)")
                    }
                    val entryName = entry.name
                    if (selectedEntryNames == null || entryName in selectedEntryNames) {
                        val outFile = File(destDir, entryName)
                        val canonicalOut = outFile.canonicalPath
                        // Strict Zip Slip / Directory Traversal confinement check
                        if (!canonicalOut.startsWith(canonicalDest)) {
                            error("Security blocked unsafe archive path traversal: $entryName")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            val buf = ByteArray(32 * 1024)
                            FileOutputStream(outFile).use { fos ->
                                var read: Int
                                while (zis.read(buf).also { read = it } != -1) {
                                    totalBytesExtracted += read
                                    if (totalBytesExtracted > MAX_EXTRACT_BYTES) {
                                        error("Security blocked potential decompression bomb (> 2 GB)")
                                    }
                                    fos.write(buf, 0, read)
                                }
                            }
                            extractedCount++
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            extractedCount
        }
    }

    suspend fun testIntegrity(zipPath: String): ArchiveIntegrityReport = withContext(Dispatchers.IO) {
        val warnings = mutableListOf<String>()
        var count = 0
        var compTotal = 0L
        var uncompTotal = 0L
        val valid = runCatching {
            ZipFile(File(zipPath)).use { zf ->
                val entries = zf.entries()
                val buf = ByteArray(16 * 1024)
                while (entries.hasMoreElements()) {
                    coroutineContext.ensureActive()
                    val e = entries.nextElement()
                    count++
                    if (e.name.contains("..") || e.name.startsWith("/")) {
                        warnings.add("Suspicious path entry blocked: ${e.name}")
                    }
                    compTotal += e.compressedSize.coerceAtLeast(0L)
                    uncompTotal += e.size.coerceAtLeast(0L)
                    if (!e.isDirectory) {
                        val crc = CRC32()
                        zf.getInputStream(e).use { ins ->
                            var r: Int
                            while (ins.read(buf).also { r = it } != -1) {
                                crc.update(buf, 0, r)
                            }
                        }
                        if (e.crc != -1L && crc.value != e.crc) {
                            warnings.add("CRC mismatch on ${e.name}")
                        }
                    }
                }
            }
            warnings.isEmpty()
        }.getOrElse {
            warnings.add("Archive read error: ${it.message}")
            false
        }
        ArchiveIntegrityReport(zipPath, count, compTotal, uncompTotal, valid, warnings)
    }

    private fun addFolderToZip(folder: File, baseName: String, zos: ZipOutputStream) {
        val children = folder.listFiles() ?: return
        if (children.isEmpty()) {
            zos.putNextEntry(ZipEntry("$baseName/"))
            zos.closeEntry()
            return
        }
        for (child in children) {
            val childEntry = "$baseName/${child.name}"
            if (child.isDirectory) {
                addFolderToZip(child, childEntry, zos)
            } else {
                addFileToZip(child, childEntry, zos)
            }
        }
    }

    private fun addFileToZip(file: File, entryName: String, zos: ZipOutputStream) {
        zos.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { it.copyTo(zos, 32 * 1024) }
        zos.closeEntry()
    }
}

/**
 * AES-256-GCM authenticated encryption engine with PBKDF2-HMAC-SHA256 key derivation and unique 96-bit IVs.
 * Versioned file format: [MAGIC:4 ("APXV")][VERSION:1 (1)][SALT:16][IV:12][GCM_CIPHERTEXT+TAG]
 */
class SecureVaultEngine(
    private val vaultRoot: File,
    private val dao: ApexDao
) {
    companion object {
        private val MAGIC = byteArrayOf('A'.code.toByte(), 'P'.code.toByte(), 'X'.code.toByte(), 'V'.code.toByte())
        private const val FORMAT_VERSION: Byte = 1
        private const val SALT_LEN = 16
        private const val IV_LEN = 12
        private const val GCM_TAG_BITS = 128
        private const val PBKDF2_ITERATIONS = 100_000
    }

    private val random = SecureRandom()

    fun createPinHashAndSalt(passphrase: String): Pair<String, String> {
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val derived = deriveKeyBytes(passphrase, salt)
        val hash = MessageDigest.getInstance("SHA-256").digest(derived)
        return hash.toHex() to salt.toHex()
    }

    fun verifyPassphrase(passphrase: String, expectedHashHex: String, saltHex: String): Boolean {
        if (expectedHashHex.isBlank() || saltHex.isBlank()) return false
        val salt = hexToBytes(saltHex) ?: return false
        val derived = deriveKeyBytes(passphrase, salt)
        val actualHash = MessageDigest.getInstance("SHA-256").digest(derived)
        val expectedBytes = hexToBytes(expectedHashHex) ?: return false
        return MessageDigest.isEqual(actualHash, expectedBytes)
    }

    suspend fun importAndEncrypt(
        sourceFile: File,
        passphrase: String,
        folderName: String = "Root",
        deleteOriginalAfterVerify: Boolean = false
    ): Result<VaultItemEntity> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceFile.exists() && sourceFile.isFile) { "Source file not found" }
            if (!vaultRoot.exists()) vaultRoot.mkdirs()

            val vaultId = UUID.randomUUID().toString()
            val encryptedFile = File(vaultRoot, "$vaultId.apxv")
            val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
            val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }
            val key = SecretKeySpec(deriveKeyBytes(passphrase, salt), "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))

            val plaintext = sourceFile.readBytes()
            val ciphertext = cipher.doFinal(plaintext)

            FileOutputStream(encryptedFile).use { out ->
                out.write(MAGIC)
                out.write(byteArrayOf(FORMAT_VERSION))
                out.write(salt)
                out.write(iv)
                out.write(ciphertext)
                out.flush()
            }

            // Verify round-trip decryption before allowing any original deletion
            val verifiedBytes = decryptBytes(encryptedFile, passphrase).getOrThrow()
            require(verifiedBytes.size == plaintext.size) { "Vault encryption verification failed" }

            if (deleteOriginalAfterVerify) {
                sourceFile.delete()
            }

            val ext = sourceFile.extension.lowercase()
            val entity = VaultItemEntity(
                vaultFileName = encryptedFile.name,
                encryptedFilePath = encryptedFile.absolutePath,
                originalName = sourceFile.name,
                originalSizeBytes = sourceFile.length(),
                mimeType = com.example.core.storage.FormatUtils.detectMimeType(ext),
                folderName = folderName
            )
            dao.insertVaultItem(entity)
            entity
        }
    }

    suspend fun exportDecrypted(
        item: VaultItemEntity,
        passphrase: String,
        destinationDir: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val encryptedFile = File(item.encryptedFilePath)
            val plain = decryptBytes(encryptedFile, passphrase).getOrThrow()
            destinationDir.mkdirs()
            var target = File(destinationDir, item.originalName)
            if (target.exists()) {
                target = File(destinationDir, "restored_${System.currentTimeMillis()}_${item.originalName}")
            }
            target.writeBytes(plain)
            target
        }
    }

    suspend fun decryptPreviewText(item: VaultItemEntity, passphrase: String): Result<String> =
        withContext(Dispatchers.IO) {
            decryptBytes(File(item.encryptedFilePath), passphrase).map { bytes ->
                String(bytes.take(64 * 1024).toByteArray(), Charsets.UTF_8)
            }
        }

    suspend fun deleteVaultItem(item: VaultItemEntity) = withContext(Dispatchers.IO) {
        File(item.encryptedFilePath).delete()
        dao.deleteVaultItem(item.id)
    }

    fun decryptBytes(encryptedFile: File, passphrase: String): Result<ByteArray> = runCatching {
        val raw = encryptedFile.readBytes()
        require(raw.size > 4 + 1 + SALT_LEN + IV_LEN) { "Corrupted vault container" }
        require(raw.sliceArray(0 until 4).contentEquals(MAGIC)) { "Invalid Apex Vault signature" }
        val version = raw[4]
        require(version == FORMAT_VERSION) { "Unsupported vault container version: $version" }

        val salt = raw.sliceArray(5 until 5 + SALT_LEN)
        val iv = raw.sliceArray(5 + SALT_LEN until 5 + SALT_LEN + IV_LEN)
        val ciphertext = raw.sliceArray(5 + SALT_LEN + IV_LEN until raw.size)

        val key = SecretKeySpec(deriveKeyBytes(passphrase, salt), "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.doFinal(ciphertext)
    }

    private fun deriveKeyBytes(passphrase: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}
