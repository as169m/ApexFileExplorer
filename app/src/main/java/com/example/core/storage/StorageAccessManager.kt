package com.example.core.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.core.database.AuthorizedFolderEntity
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class StorageAccessManager(private val context: Context) {

    val workspaceRoot: File by lazy {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        File(base, "ApexWorkspace").apply { if (!exists()) mkdirs() }
    }

    val trashRoot: File by lazy {
        File(context.filesDir, ".apex_trash").apply { if (!exists()) mkdirs() }
    }

    val vaultRoot: File by lazy {
        File(context.filesDir, ".apex_vault").apply { if (!exists()) mkdirs() }
    }

    val backupRoot: File by lazy {
        File(workspaceRoot, "Backups").apply { if (!exists()) mkdirs() }
    }

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            Environment.getExternalStorageDirectory().canWrite()
        }
    }

    fun createAllFilesAccessIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    fun getPrimaryBrowseRoot(): String {
        val ext = Environment.getExternalStorageDirectory()
        return if (hasAllFilesAccess() && ext.exists() && ext.canRead()) {
            ext.absolutePath
        } else {
            workspaceRoot.absolutePath
        }
    }

    fun getStorageVolumes(authorizedSafFolders: List<AuthorizedFolderEntity>): List<StorageVolumeInfo> {
        val volumes = mutableListOf<StorageVolumeInfo>()

        // 1. Primary Internal Storage (via StatFs)
        val extDir = Environment.getExternalStorageDirectory()
        val extStats = safeStatFs(extDir)
        val hasAllFiles = hasAllFilesAccess()
        volumes.add(
            StorageVolumeInfo(
                id = "internal_storage",
                label = "Internal Shared Storage",
                rootPath = if (hasAllFiles) extDir.absolutePath else workspaceRoot.absolutePath,
                providerType = FileProviderType.LOCAL,
                totalBytes = extStats.first,
                usedBytes = extStats.second,
                freeBytes = extStats.third,
                isAccessible = hasAllFiles,
                description = if (hasAllFiles) extDir.absolutePath else "Grant All Files Access or use Workspace"
            )
        )

        // 2. Apex App Workspace (Always 100% accessible offline with full R/W)
        val wsStats = safeStatFs(workspaceRoot)
        volumes.add(
            StorageVolumeInfo(
                id = "apex_workspace",
                label = "Apex Workspace",
                rootPath = workspaceRoot.absolutePath,
                providerType = FileProviderType.LOCAL,
                totalBytes = wsStats.first,
                usedBytes = wsStats.second,
                freeBytes = wsStats.third,
                isAccessible = true,
                description = "Full read/write local workspace"
            )
        )

        // 3. SAF Authorized Folders (SD Cards, USB OTG, User Directories)
        authorizedSafFolders.forEach { saf ->
            volumes.add(
                StorageVolumeInfo(
                    id = "saf_${saf.id}",
                    label = saf.displayName,
                    rootPath = saf.uriString,
                    providerType = FileProviderType.SAF,
                    totalBytes = 0L,
                    usedBytes = 0L,
                    freeBytes = 0L,
                    isAccessible = true,
                    description = "Authorized via Storage Access Framework"
                )
            )
        }

        return volumes
    }

    fun getQuickDirectoryPath(folderName: String): String {
        val root = File(getPrimaryBrowseRoot())
        val candidate = File(root, folderName)
        if (!candidate.exists() && root.canWrite()) {
            candidate.mkdirs()
        }
        return if (candidate.exists() && candidate.canRead()) {
            candidate.absolutePath
        } else {
            File(workspaceRoot, folderName).apply { mkdirs() }.absolutePath
        }
    }

    fun getShareUri(file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun getAndroidStorageMatrix(): List<PermissionMatrixRow> = listOf(
        PermissionMatrixRow(
            androidVersion = "Android 14 – 16",
            apiRange = "API 34 – 36",
            primaryAccess = "SAF DocumentTree + Optional MANAGE_EXTERNAL_STORAGE",
            notes = "Scoped storage enforced; Android/data & Android/obb remain restricted by OS."
        ),
        PermissionMatrixRow(
            androidVersion = "Android 13",
            apiRange = "API 33",
            primaryAccess = "SAF DocumentTree + Photo Picker + Optional All Files",
            notes = "Zero-permission Photo Picker for media; SAF for SD/USB & user folders."
        ),
        PermissionMatrixRow(
            androidVersion = "Android 11 – 12",
            apiRange = "API 30 – 32",
            primaryAccess = "Scoped Storage + Optional MANAGE_EXTERNAL_STORAGE",
            notes = "Full filesystem browsing requires user consent in Special App Access."
        ),
        PermissionMatrixRow(
            androidVersion = "Android 10",
            apiRange = "API 29",
            primaryAccess = "Scoped Storage + SAF + App Workspace",
            notes = "App-specific workspace always available without runtime permissions."
        )
    )

    private fun safeStatFs(dir: File): Triple<Long, Long, Long> {
        return try {
            val stat = StatFs(dir.absolutePath)
            val total = stat.totalBytes
            val free = stat.availableBytes
            Triple(total, (total - free).coerceAtLeast(0L), free)
        } catch (_: Throwable) {
            Triple(0L, 0L, 0L)
        }
    }

    /**
     * Initializes real files in the app-scoped ApexWorkspace on very first launch so users can
     * immediately experience file navigation, editing, PDF rendering, image viewing, ZIP browsing,
     * duplicate detection, diffing, terminal commands, and developer workspace analysis.
     */
    fun ensureWorkspaceBootstrapped() {
        val marker = File(workspaceRoot, ".apex_initialized")
        if (marker.exists()) return

        val dirs = listOf(
            "Documents",
            "Downloads",
            "Pictures",
            "Music",
            "Archives",
            "Backups",
            "Projects/Android-Native/app/src",
            "Projects/React-Dashboard/src",
            "Projects/PHP-Backend/config",
            "Projects/Python-Tools"
        )
        dirs.forEach { File(workspaceRoot, it).mkdirs() }

        // Developer project files
        File(workspaceRoot, "Projects/Android-Native/build.gradle.kts").writeText(
            """
            plugins {
                id("com.android.application")
                id("org.jetbrains.kotlin.android")
            }

            android {
                namespace = "com.apex.sample"
                compileSdk = 36
                defaultConfig {
                    applicationId = "com.apex.sample"
                    minSdk = 29
                    targetSdk = 36
                }
            }
            """.trimIndent()
        )
        File(workspaceRoot, "Projects/Android-Native/app/src/MainController.kt").writeText(
            """
            package com.apex.sample

            class MainController {
                fun calculateThroughput(bytes: Long, durationMs: Long): Double {
                    if (durationMs <= 0L) return 0.0
                    return (bytes.toDouble() / 1_048_576.0) / (durationMs / 1000.0)
                }
            }
            """.trimIndent()
        )
        File(workspaceRoot, "Projects/Android-Native/README.md").writeText(
            "# Android Native Workspace\n\nProduction Kotlin + Jetpack Compose module.\n\n- Min SDK: 29\n- Architecture: Clean MVVM\n- Offline-first storage\n"
        )

        File(workspaceRoot, "Projects/React-Dashboard/package.json").writeText(
            """
            {
              "name": "apex-react-dashboard",
              "version": "2.4.0",
              "private": true,
              "scripts": {
                "dev": "vite",
                "build": "tsc && vite build"
              },
              "dependencies": {
                "react": "^19.0.0",
                "react-dom": "^19.0.0"
              }
            }
            """.trimIndent()
        )
        File(workspaceRoot, "Projects/React-Dashboard/src/App.tsx").writeText(
            """
            import React from 'react';

            export function DashboardMetrics({ files }: { files: number }) {
              return (
                <section className="metrics-grid">
                  <h2>Indexed Files: {files}</h2>
                </section>
              );
            }
            """.trimIndent()
        )

        File(workspaceRoot, "Projects/PHP-Backend/composer.json").writeText(
            """{"name":"apex/php-backend","type":"project","require":{"php":">=8.3"}}"""
        )
        File(workspaceRoot, "Projects/PHP-Backend/config/settings.xml").writeText(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <configuration>
                <environment>production</environment>
                <cache enabled="true" ttl="3600" />
                <logging level="INFO" format="json" />
            </configuration>
            """.trimIndent()
        )

        File(workspaceRoot, "Projects/Python-Tools/requirements.txt").writeText("numpy>=2.0\npandas>=2.2\n")
        File(workspaceRoot, "Projects/Python-Tools/analyzer.py").writeText(
            """
            import hashlib
            from pathlib import Path

            def sha256_file(path: Path) -> str:
                h = hashlib.sha256()
                with path.open("rb") as f:
                    for chunk in iter(lambda: f.read(65536), b""):
                        h.update(chunk)
                return h.hexdigest()
            """.trimIndent()
        )

        // Documents & comparison samples
        val reportV1 = File(workspaceRoot, "Documents/release_notes_v1.txt")
        reportV1.writeText(
            "Apex File Explorer - Release Notes v1.0\n" +
                "Engine: LocalFileSystemProvider\n" +
                "Security: AES-256-GCM Vault\n" +
                "Archive: ZIP Safe Extractor\n" +
                "Status: Beta\n"
        )
        val reportV2 = File(workspaceRoot, "Documents/release_notes_v2.txt")
        reportV2.writeText(
            "Apex File Explorer - Release Notes v2.0\n" +
                "Engine: Local + SAF Unified Provider\n" +
                "Security: AES-256-GCM Vault + Zip Slip Guard\n" +
                "Archive: ZIP Safe Extractor + Integrity Check\n" +
                "Terminal: Built-in Command Console\n" +
                "Status: Production Ready\n"
        )
        File(workspaceRoot, "Documents/inventory.csv").writeText(
            "id,module,language,status\n1,FileEngine,Kotlin,Active\n2,VaultCrypto,Kotlin,Verified\n3,TreemapUI,Compose,Active\n4,WirelessHTTP,Kotlin,Ready\n"
        )

        // Intentional duplicate pair in Downloads & Documents to demonstrate real SHA-256 duplicate finder
        val dupPayload = "APEX_STORAGE_AUDIT_SNAPSHOT_2026\n".repeat(120)
        File(workspaceRoot, "Downloads/audit_snapshot_2026.log").writeText(dupPayload)
        File(workspaceRoot, "Documents/audit_snapshot_copy.log").writeText(dupPayload)
        File(workspaceRoot, "Downloads/server_config.json").writeText(
            """{"host":"192.168.1.40","port":8443,"tls":true,"maxConcurrency":4,"features":["sync","checksum","vault"]}"""
        )

        // Real generated PNG image in Pictures for Coil image viewer
        createSamplePng(File(workspaceRoot, "Pictures/apex_blueprint_card.png"))

        // Real generated PDF in Documents for Android PdfRenderer
        createSamplePdf(File(workspaceRoot, "Documents/Apex_Architecture_Brief.pdf"))

        // Real ZIP archive in Archives for Archive Explorer
        createSampleZip(
            File(workspaceRoot, "Archives/apex_starter_bundle.zip"),
            listOf(reportV1, reportV2, File(workspaceRoot, "Documents/inventory.csv"))
        )

        marker.writeText("initialized=${System.currentTimeMillis()}")
    }

    private fun createSamplePng(target: File) {
        runCatching {
            val bmp = Bitmap.createBitmap(640, 400, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.parseColor("#080C14"))
            val gridPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                strokeWidth = 2f
            }
            for (x in 0..640 step 40) canvas.drawLine(x.toFloat(), 0f, x.toFloat(), 400f, gridPaint)
            for (y in 0..400 step 40) canvas.drawLine(0f, y.toFloat(), 640f, y.toFloat(), gridPaint)

            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00D9FF")
                style = Paint.Style.STROKE
                strokeWidth = 6f
            }
            canvas.drawRoundRect(48f, 48f, 592f, 352f, 24f, 24f, accentPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8FAFC")
                textSize = 42f
                isFakeBoldText = true
            }
            canvas.drawText("APEX FILE EXPLORER", 96f, 175f, titlePaint)
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00FF41")
                textSize = 24f
            }
            canvas.drawText("AES-256-GCM • SAF • TREEMAP • DEV TOOLS", 96f, 230f, subPaint)

            FileOutputStream(target).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bmp.recycle()
        }
    }

    private fun createSamplePdf(target: File) {
        runCatching {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 24f
                isFakeBoldText = true
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = 13f
            }
            canvas.drawText("Apex File Explorer - System Architecture", 48f, 76f, headerPaint)
            val lines = listOf(
                "1. Unified Storage Layer: LocalFileSystemProvider + SAF DocumentTree.",
                "2. Safe File Operations: Streaming copy, verify-before-delete cross-storage move.",
                "3. Conflict Resolution: Replace, Skip, Keep Both, Newer, Larger.",
                "4. Staged Duplicate Finder: File size -> 8KB partial hash -> full SHA-256.",
                "5. Archive Security: Canonical path Zip Slip protection and entry size guards.",
                "6. Secure Vault: AES-256-GCM with PBKDF2-HMAC-SHA256 key derivation.",
                "7. Developer Edition: Syntax editor, Hex viewer, Diff, JSON/XML, Terminal.",
                "8. Offline-First Privacy: Zero ads, zero telemetry, zero mandatory cloud."
            )
            var y = 132f
            lines.forEach { line ->
                canvas.drawText(line, 48f, y, bodyPaint)
                y += 32f
            }
            doc.finishPage(page)
            FileOutputStream(target).use { out -> doc.writeTo(out) }
            doc.close()
        }
    }

    private fun createSampleZip(zipFile: File, files: List<File>) {
        runCatching {
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                files.filter { it.exists() }.forEach { f ->
                    zos.putNextEntry(ZipEntry(f.name))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
    }
}
