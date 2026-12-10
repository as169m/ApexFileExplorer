package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.storage.FileCategory
import com.example.core.storage.FileProviderType
import com.example.core.storage.FormatUtils
import com.example.core.storage.StorageVolumeInfo
import com.example.engine.TransferState
import com.example.ui.components.StorageUsageRing
import com.example.ui.theme.ApexThemeCatalog
import com.example.ui.theme.LocalApexTheme
import com.example.ui.viewmodel.ApexViewModel

@Composable
fun OnboardingScreen(
    viewModel: ApexViewModel,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val theme = LocalApexTheme.current
    var step by remember { mutableIntStateOf(0) }
    val hasAllFiles = viewModel.storageManager.hasAllFilesAccess()

    val safPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.addAuthorizedSafTree(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "APEX SETUP  ${step + 1}/4",
                style = MaterialTheme.typography.labelMedium,
                color = theme.primary
            )
            TextButton(
                onClick = {
                    viewModel.completeOnboarding()
                    onFinish()
                },
                modifier = Modifier.testTag("onboarding_skip")
            ) {
                Text("Skip")
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            when (step) {
                0 -> {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Brush.linearGradient(listOf(theme.primary, theme.secondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("Apex File Explorer", style = MaterialTheme.typography.displaySmall, color = theme.onBackground)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Engineered for everyday users, power users, and software developers. Dual-pane exploration, multi-tab sessions, AES-256-GCM vault, treemap storage analysis, and offline developer tools.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = theme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))
                    Surface(
                        color = theme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("100% Offline-First & Private", style = MaterialTheme.typography.titleSmall, color = theme.terminalAccent)
                            Text("Zero ads, zero cloud tracking, and safe verify-before-delete transfers.", style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
                        }
                    }
                }
                1 -> {
                    Text("Storage Access Setup", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Apex respects Android Scoped Storage. Your Apex Workspace is ready immediately, and you can optionally grant All Files Access or pick specific SD/USB/user folders via SAF.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = theme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                if (hasAllFiles) "All Files Access: Granted" else "All Files Access: Optional (Restricted Mode Active)",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (hasAllFiles) theme.success else theme.folderAccent
                            )
                            OutlinedButton(
                                onClick = {
                                    runCatching { context.startActivity(viewModel.storageManager.createAllFilesAccessIntent()) }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Configure All Files Access")
                            }
                            OutlinedButton(
                                onClick = { safPicker.launch(null) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Authorize Folder / SD Card via SAF")
                            }
                        }
                    }
                }
                2 -> {
                    Text("Choose Your Theme", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Switch anytime from 20 built-in developer & executive themes.", style = MaterialTheme.typography.bodyMedium, color = theme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    val previewThemes = ApexThemeCatalog.allThemes.take(8)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        previewThemes.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { preset ->
                                    val active = prefs.activeThemeId == preset.id
                                    Surface(
                                        color = preset.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(
                                                width = if (active) 2.dp else 1.dp,
                                                color = if (active) preset.primary else preset.onSurfaceVariant.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { viewModel.setTheme(preset.id) }
                                    ) {
                                        Row(
                                            Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(Modifier.size(16.dp).clip(CircleShape).background(preset.primary))
                                            Text(preset.name, color = preset.onBackground, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    Text("Safety & Defaults", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(12.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingToggleRow(
                                title = "Enable Recycle Bin (30 days)",
                                subtitle = "Recover accidentally deleted local files safely",
                                checked = prefs.recycleBinEnabled,
                                onCheckedChange = { viewModel.setRecycleBinEnabled(it) }
                            )
                            SettingToggleRow(
                                title = "Show Hidden Dotfiles",
                                subtitle = "Display .env, .git, and hidden config files",
                                checked = prefs.showHiddenFiles,
                                onCheckedChange = { viewModel.setShowHiddenFiles(it) }
                            )
                            SettingToggleRow(
                                title = "Compact Density",
                                subtitle = "Fit more files per screen like desktop explorers",
                                checked = prefs.compactDensity,
                                onCheckedChange = { viewModel.setCompactDensity(it) }
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 0) {
                OutlinedButton(onClick = { step-- }) { Text("Back") }
            } else {
                Spacer(Modifier.width(1.dp))
            }
            Button(
                onClick = {
                    if (step < 3) step++ else {
                        viewModel.completeOnboarding()
                        onFinish()
                    }
                },
                modifier = Modifier.testTag("onboarding_next")
            ) {
                Text(if (step < 3) "Continue" else "Launch Apex")
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun DashboardScreen(
    viewModel: ApexViewModel,
    onOpenExplorerPath: (String, FileProviderType) -> Unit,
    onOpenCategorySearch: (FileCategory) -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val context = LocalContext.current
    val theme = LocalApexTheme.current
    val volumes by viewModel.volumes.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recents by viewModel.recentFiles.collectAsStateWithLifecycle()
    val recycleItems by viewModel.recycleBinItems.collectAsStateWithLifecycle()
    val transfers by viewModel.activeTransfers.collectAsStateWithLifecycle()
    val report by viewModel.storageReport.collectAsStateWithLifecycle()

    val safLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.addAuthorizedSafTree(uri)
        }
    }

    val primaryVol = volumes.firstOrNull()
    val usedFraction = if (primaryVol != null && primaryVol.totalBytes > 0) {
        (primaryVol.usedBytes.toFloat() / primaryVol.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0.12f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Hero Storage Overview Card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("APEX FILES", style = MaterialTheme.typography.labelMedium, color = theme.primary)
                    Text("Storage Command", style = MaterialTheme.typography.headlineMedium, color = theme.onBackground)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = theme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { onOpenRoute("terminal") }
                            .testTag("dash_terminal_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Terminal, contentDescription = "Terminal", tint = theme.terminalAccent)
                        }
                    }
                    Surface(
                        color = theme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { onOpenRoute("vault") }
                            .testTag("dash_vault_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Lock, contentDescription = "Secure Vault", tint = theme.primary)
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = theme.surface.copy(alpha = 0.92f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, theme.primary.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .clickable { onOpenRoute("storage") }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StorageUsageRing(
                        usedFraction = usedFraction,
                        usedLabel = FormatUtils.formatBytes(primaryVol?.usedBytes ?: 0L),
                        totalLabel = FormatUtils.formatBytes(primaryVol?.totalBytes ?: 0L)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Device & Workspace", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Free: ${FormatUtils.formatBytes(primaryVol?.freeBytes ?: 0L)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.success
                        )
                        Text(
                            "Indexed: ${report?.scannedFiles ?: 0} files • ${report?.scannedFolders ?: 0} folders",
                            style = MaterialTheme.typography.bodySmall,
                            color = theme.onSurfaceVariant
                        )
                        Text(
                            "Trash: ${recycleItems.size} items (${FormatUtils.formatBytes(recycleItems.sumOf { it.sizeBytes })})",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.folderAccent
                        )
                    }
                }
            }
        }

        // Active Transfers Banner
        val runningTransfers = transfers.filter { it.state == TransferState.RUNNING }
        if (runningTransfers.isNotEmpty()) {
            item {
                val job = runningTransfers.first()
                Card(colors = CardDefaults.cardColors(containerColor = theme.elevatedSurface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${job.operationType}: ${job.currentFile}", style = MaterialTheme.typography.titleSmall)
                        LinearProgressIndicator(progress = { job.progress }, modifier = Modifier.fillMaxWidth())
                        Text(
                            "${FormatUtils.formatBytes(job.bytesTransferred)} / ${FormatUtils.formatBytes(job.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionPill("Workspace", Icons.Default.Folder, theme.folderAccent) {
                        onOpenExplorerPath(viewModel.storageManager.workspaceRoot.absolutePath, FileProviderType.LOCAL)
                    }
                }
                item {
                    QuickActionPill("Add SAF Drive", Icons.Default.CreateNewFolder, theme.primary) {
                        safLauncher.launch(null)
                    }
                }
                item {
                    QuickActionPill("Analyzer", Icons.Default.PieChart, theme.secondary) {
                        onOpenRoute("storage")
                    }
                }
                item {
                    QuickActionPill("Wi-Fi Share", Icons.Default.Wifi, theme.terminalAccent) {
                        onOpenRoute("network")
                    }
                }
                item {
                    QuickActionPill("Recycle Bin", Icons.Default.DeleteOutline, Color(0xFFF97316)) {
                        onOpenRoute("recycle_bin")
                    }
                }
                item {
                    QuickActionPill("Vault", Icons.Default.Security, Color(0xFFEC4899)) {
                        onOpenRoute("vault")
                    }
                }
            }
        }

        // Storage Volumes
        item {
            Text("Storage Volumes", style = MaterialTheme.typography.titleMedium)
        }
        items(volumes, key = { it.id }) { volume ->
            VolumeCard(volume = volume) {
                onOpenExplorerPath(volume.rootPath, volume.providerType)
            }
        }

        // Quick Access Categories
        item {
            Text("Quick Categories", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            val cats = listOf(
                Triple(FileCategory.IMAGES, Icons.Default.Image, Color(0xFFEC4899)),
                Triple(FileCategory.VIDEOS, Icons.Default.VideoFile, Color(0xFF8B5CF6)),
                Triple(FileCategory.AUDIO, Icons.Default.AudioFile, Color(0xFF14B8A6)),
                Triple(FileCategory.DOCUMENTS, Icons.Default.Description, Color(0xFF38BDF8)),
                Triple(FileCategory.CODE, Icons.Default.Code, theme.terminalAccent),
                Triple(FileCategory.ARCHIVES, Icons.Default.FolderZip, Color(0xFFF97316)),
                Triple(FileCategory.APK, Icons.Default.Android, Color(0xFF22C55E)),
                Triple(FileCategory.DOWNLOADS, Icons.Default.Download, theme.folderAccent)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cats.chunked(4).forEach { rowItems ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { (cat, icon, tint) ->
                            Surface(
                                color = theme.surface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        if (cat == FileCategory.DOWNLOADS) {
                                            onOpenExplorerPath(viewModel.storageManager.getQuickDirectoryPath("Downloads"), FileProviderType.LOCAL)
                                        } else {
                                            onOpenCategorySearch(cat)
                                        }
                                    }
                                    .padding(vertical = 2.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(tint.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(icon, contentDescription = cat.label, tint = tint, modifier = Modifier.size(20.dp))
                                    }
                                    Text(cat.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Favorites
        if (favorites.isNotEmpty()) {
            item {
                Text("Pinned Favorites", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(favorites, key = { it.id }) { fav ->
                        FilterChip(
                            selected = true,
                            onClick = {
                                if (fav.isDirectory) {
                                    val pType = runCatching { FileProviderType.valueOf(fav.providerType) }.getOrDefault(FileProviderType.LOCAL)
                                    onOpenExplorerPath(fav.path, pType)
                                } else {
                                    viewModel.setActiveViewerFile(fav.path)
                                    onOpenRoute("code_editor")
                                }
                            },
                            label = { Text(fav.name, maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }
        }

        // Recent Files
        if (recents.isNotEmpty()) {
            item {
                Text("Recently Accessed", style = MaterialTheme.typography.titleMedium)
            }
            items(recents.take(6), key = { it.id }) { rec ->
                Surface(
                    color = theme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.setActiveViewerFile(rec.path)
                            val ext = rec.name.substringAfterLast('.', "").lowercase()
                            when (ext) {
                                "png", "jpg", "jpeg", "webp", "gif" -> onOpenRoute("image_viewer")
                                "pdf" -> onOpenRoute("pdf_viewer")
                                "zip" -> {
                                    viewModel.openArchive(rec.path)
                                    onOpenRoute("archive_explorer")
                                }
                                else -> onOpenRoute("code_editor")
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(rec.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${FormatUtils.formatBytes(rec.sizeBytes)} • ${FormatUtils.formatDate(rec.accessedAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = theme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun VolumeCard(
    volume: StorageVolumeInfo,
    onClick: () -> Unit
) {
    val theme = LocalApexTheme.current
    val frac = if (volume.totalBytes > 0) (volume.usedBytes.toFloat() / volume.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    Surface(
        color = theme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("volume_${volume.id}")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Storage, contentDescription = volume.label, tint = theme.primary)
                }
                Column(Modifier.weight(1f)) {
                    Text(volume.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(volume.description, style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    volume.providerType.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (volume.isAccessible) theme.terminalAccent else theme.folderAccent
                )
            }
            if (volume.totalBytes > 0L) {
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                    color = theme.primary,
                    trackColor = theme.elevatedSurface
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Used: ${FormatUtils.formatBytes(volume.usedBytes)}", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                    Text("Free: ${FormatUtils.formatBytes(volume.freeBytes)}", style = MaterialTheme.typography.labelSmall, color = theme.primary)
                }
            }
        }
    }
}
