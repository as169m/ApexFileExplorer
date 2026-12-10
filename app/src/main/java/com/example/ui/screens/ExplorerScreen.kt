package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.storage.FileCategory
import com.example.core.storage.FileNode
import com.example.core.storage.FileProviderType
import com.example.core.storage.FormatUtils
import com.example.core.storage.SortDirection
import com.example.core.storage.SortOption
import com.example.core.storage.ViewMode
import com.example.engine.ClipboardMode
import com.example.ui.components.ConflictResolutionDialog
import com.example.ui.components.CreateItemDialog
import com.example.ui.components.FilePropertiesDialog
import com.example.ui.components.FileTypeIconBadge
import com.example.ui.components.RenameItemDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalApexTheme
import com.example.ui.viewmodel.ApexViewModel
import com.example.ui.viewmodel.ExplorerTabState
import java.io.File

@Composable
fun ExplorerScreen(
    viewModel: ApexViewModel,
    onOpenRoute: (String) -> Unit
) {
    val context = LocalContext.current
    val theme = LocalApexTheme.current
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeIdx by viewModel.activeTabIndex.collectAsStateWithLifecycle()
    val dualPane by viewModel.dualPaneEnabled.collectAsStateWithLifecycle()
    val dualHorizontal by viewModel.dualPaneHorizontal.collectAsStateWithLifecycle()
    val secondaryPane by viewModel.secondaryPane.collectAsStateWithLifecycle()
    val clipboard by viewModel.clipboardEntries.collectAsStateWithLifecycle()
    val conflict by viewModel.pendingConflict.collectAsStateWithLifecycle()
    val properties by viewModel.fileProperties.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val activeTab = tabs.getOrNull(activeIdx) ?: return

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileNode?>(null) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showGoToPathDialog by remember { mutableStateOf(false) }
    var showZipDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun openFileSmart(node: FileNode) {
        if (node.isDirectory) {
            viewModel.openPathInActiveTab(node.path, node.providerType)
            return
        }
        viewModel.recordFileAccess(node)
        viewModel.setActiveViewerFile(node.path)
        when {
            node.extension == "zip" -> {
                viewModel.openArchive(node.path)
                onOpenRoute("archive_explorer")
            }
            node.extension == "pdf" -> onOpenRoute("pdf_viewer")
            node.category == FileCategory.IMAGES -> onOpenRoute("image_viewer")
            node.category == FileCategory.AUDIO || node.category == FileCategory.VIDEOS -> onOpenRoute("media_player")
            FormatUtils.isTextEditable(node.extension) -> onOpenRoute("code_editor")
            else -> onOpenRoute("hex_viewer")
        }
    }

    fun shareFile(node: FileNode) {
        if (node.isDirectory || node.providerType != FileProviderType.LOCAL) {
            viewModel.showMessage("Select a local file to share via FileProvider")
            return
        }
        runCatching {
            val uri = viewModel.storageManager.getShareUri(File(node.path))
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = node.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${node.name}"))
        }.onFailure { viewModel.showMessage("Share error: ${it.message}") }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Multi-Tab Browser Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(tabs, key = { _, t -> t.id }) { idx, tab ->
                val isSelected = idx == activeIdx
                Surface(
                    color = if (isSelected) theme.primary.copy(alpha = 0.2f) else theme.elevatedSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (isSelected) theme.primary else theme.onSurfaceVariant.copy(alpha = 0.2f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { viewModel.selectTab(idx) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (tab.isPinned) {
                            Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = theme.folderAccent, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            tab.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) theme.primary else theme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!tab.isPinned && tabs.size > 1) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close tab",
                                tint = theme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp).clickable { viewModel.closeTab(idx) }
                            )
                        }
                    }
                }
            }
            item {
                IconButton(
                    onClick = { viewModel.addNewTab() },
                    modifier = Modifier.size(34.dp).testTag("add_tab_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "New tab", tint = theme.primary)
                }
            }
        }

        // 2. Navigation & Action Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface.copy(alpha = 0.85f))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.navigateBackInActiveTab() }, enabled = activeTab.backStack.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            IconButton(onClick = { viewModel.navigateForwardInActiveTab() }, enabled = activeTab.forwardStack.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
            }
            IconButton(onClick = { viewModel.navigateUpInActiveTab() }) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Parent directory")
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { viewModel.toggleDualPane() },
                modifier = Modifier.testTag("toggle_dual_pane_btn")
            ) {
                Icon(
                    Icons.Default.Splitscreen,
                    contentDescription = "Toggle Dual Pane",
                    tint = if (dualPane) theme.primary else theme.onSurfaceVariant
                )
            }
            IconButton(onClick = {
                val nextMode = when (activeTab.viewMode) {
                    ViewMode.DETAILED_LIST -> ViewMode.ICON_GRID
                    ViewMode.ICON_GRID -> ViewMode.COMPACT_LIST
                    ViewMode.COMPACT_LIST -> ViewMode.DEVELOPER_LIST
                    ViewMode.DEVELOPER_LIST -> ViewMode.DETAILED_LIST
                }
                viewModel.updateActiveTabViewMode(nextMode)
            }) {
                Icon(
                    if (activeTab.viewMode == ViewMode.ICON_GRID) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                    contentDescription = "Switch layout"
                )
            }
            IconButton(onClick = { showSortDialog = true }) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
            }
            IconButton(onClick = { showCreateFolderDialog = true }, modifier = Modifier.testTag("new_folder_btn")) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = "New folder", tint = theme.folderAccent)
            }
            IconButton(onClick = { showCreateFileDialog = true }, modifier = Modifier.testTag("new_file_btn")) {
                Icon(Icons.Default.NoteAdd, contentDescription = "New file", tint = theme.primary)
            }
        }

        // 3. Interactive Breadcrumbs Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.elevatedSurface.copy(alpha = 0.65f))
                .clickable { showGoToPathDialog = true }
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (activeTab.providerType == FileProviderType.SAF) {
                Text("SAF:// ${activeTab.title}", style = MaterialTheme.typography.labelMedium, color = theme.primary)
            } else {
                val segments = activeTab.currentPath.split("/").filter { it.isNotEmpty() }
                segments.forEachIndexed { idx, seg ->
                    val segPath = "/" + segments.take(idx + 1).joinToString("/")
                    Text(
                        text = seg,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (idx == segments.lastIndex) theme.primary else theme.onSurfaceVariant,
                        modifier = Modifier.clickable { viewModel.openPathInActiveTab(segPath) }
                    )
                    if (idx < segments.lastIndex) {
                        Text("/", style = MaterialTheme.typography.labelMedium, color = theme.onSurfaceVariant)
                    }
                }
            }
        }

        // 4. Contextual Multi-Select Action Bar OR Clipboard Paste Banner
        if (activeTab.selectedPaths.isNotEmpty()) {
            Surface(color = theme.primary.copy(alpha = 0.16f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "${activeTab.selectedPaths.size} selected",
                        style = MaterialTheme.typography.labelLarge,
                        color = theme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(onClick = { viewModel.copySelectionToClipboard(ClipboardMode.COPY) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                    }
                    IconButton(onClick = { viewModel.copySelectionToClipboard(ClipboardMode.CUT) }) {
                        Icon(Icons.Default.ContentCut, contentDescription = "Cut")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = theme.error)
                    }
                    IconButton(onClick = { showZipDialog = true }) {
                        Icon(Icons.Default.FolderZip, contentDescription = "Compress to ZIP")
                    }
                    IconButton(onClick = {
                        viewModel.prepareBatchRenameFromActiveTab()
                        onOpenRoute("batch_rename")
                    }) {
                        Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Batch Rename")
                    }
                    IconButton(onClick = { viewModel.selectAllInActiveTab() }) {
                        Icon(Icons.Default.SelectAll, contentDescription = "Select all")
                    }
                    IconButton(onClick = { viewModel.clearSelectionInActiveTab() }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear selection")
                    }
                }
            }
        } else if (clipboard.isNotEmpty()) {
            Surface(color = theme.secondary.copy(alpha = 0.18f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Clipboard: ${clipboard.size} item(s) [${clipboard.first().mode.name}]",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { viewModel.pasteClipboardIntoActiveTab() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Paste Here")
                        }
                        IconButton(onClick = { viewModel.clipboardManager.clear() }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear clipboard")
                        }
                    }
                }
            }
        }

        // 5. File Listing Area (Single Pane or Dual Pane)
        if (dualPane) {
            if (dualHorizontal) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        PaneListing(
                            tab = activeTab,
                            compact = true,
                            onItemClick = { openFileSmart(it) },
                            onItemLongClick = { viewModel.toggleSelectFile(it.path) },
                            onRename = { renameTarget = it },
                            onProperties = { viewModel.openFileProperties(it) },
                            onFavorite = { viewModel.toggleFavorite(it) },
                            onShare = { shareFile(it) },
                            onVaultImport = { viewModel.importFileIntoVault(it.path, false) },
                            onOpenHex = {
                                viewModel.setActiveViewerFile(it.path)
                                onOpenRoute("hex_viewer")
                            }
                        )
                    }
                    Box(Modifier.width(2.dp).fillMaxSize().background(theme.primary.copy(alpha = 0.4f)))
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        SecondaryPanePanel(viewModel, secondaryPane)
                    }
                }
            } else {
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        PaneListing(
                            tab = activeTab,
                            compact = true,
                            onItemClick = { openFileSmart(it) },
                            onItemLongClick = { viewModel.toggleSelectFile(it.path) },
                            onRename = { renameTarget = it },
                            onProperties = { viewModel.openFileProperties(it) },
                            onFavorite = { viewModel.toggleFavorite(it) },
                            onShare = { shareFile(it) },
                            onVaultImport = { viewModel.importFileIntoVault(it.path, false) },
                            onOpenHex = {
                                viewModel.setActiveViewerFile(it.path)
                                onOpenRoute("hex_viewer")
                            }
                        )
                    }
                    // Dual-Pane Transfer Action Divider
                    Surface(color = theme.elevatedSurface, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("DUAL PANE", style = MaterialTheme.typography.labelSmall, color = theme.primary)
                            OutlinedButton(
                                onClick = { viewModel.transferBetweenPanes(true, false) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("Copy ↓") }
                            OutlinedButton(
                                onClick = { viewModel.transferBetweenPanes(true, true) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("Move ↓") }
                            OutlinedButton(
                                onClick = { viewModel.transferBetweenPanes(false, false) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("↑ Copy") }
                            IconButton(onClick = { viewModel.swapPanes() }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.SwapVert, contentDescription = "Swap panels", tint = theme.primary)
                            }
                            IconButton(onClick = { viewModel.toggleDualPaneOrientation() }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.CompareArrows, contentDescription = "Toggle horizontal/vertical split")
                            }
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        SecondaryPanePanel(viewModel, secondaryPane)
                    }
                }
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                PaneListing(
                    tab = activeTab,
                    compact = prefs.compactDensity,
                    onItemClick = { openFileSmart(it) },
                    onItemLongClick = { viewModel.toggleSelectFile(it.path) },
                    onRename = { renameTarget = it },
                    onProperties = { viewModel.openFileProperties(it) },
                    onFavorite = { viewModel.toggleFavorite(it) },
                    onShare = { shareFile(it) },
                    onVaultImport = { viewModel.importFileIntoVault(it.path, false) },
                    onOpenHex = {
                        viewModel.setActiveViewerFile(it.path)
                        onOpenRoute("hex_viewer")
                    }
                )
            }
        }
    }

    // Dialogs
    if (showCreateFolderDialog) {
        CreateItemDialog(
            isDirectory = true,
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = {
                viewModel.createNewItem(it, true)
                showCreateFolderDialog = false
            }
        )
    }
    if (showCreateFileDialog) {
        CreateItemDialog(
            isDirectory = false,
            onDismiss = { showCreateFileDialog = false },
            onConfirm = {
                viewModel.createNewItem(it, false)
                showCreateFileDialog = false
            }
        )
    }
    renameTarget?.let { target ->
        RenameItemDialog(
            initialName = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                viewModel.renameItem(target, newName)
                renameTarget = null
            }
        )
    }
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${activeTab.selectedPaths.size} item(s)?") },
            text = {
                Text(
                    if (prefs.recycleBinEnabled) "Selected items will be moved safely to the Recycle Bin."
                    else "Recycle Bin is disabled. Selected items will be permanently deleted."
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteItems(activeTab.selectedPaths.toList())
                    showDeleteConfirm = false
                }) { Text(if (prefs.recycleBinEnabled) "Move to Trash" else "Delete Permanently") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
    if (showSortDialog) {
        AlertDialog(
            onDismissRequest = { showSortDialog = false },
            title = { Text("Sort & Display") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SortOption.entries.forEach { opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val dir = if (activeTab.sortOption == opt && activeTab.sortDirection == SortDirection.ASCENDING)
                                        SortDirection.DESCENDING else SortDirection.ASCENDING
                                    viewModel.updateActiveTabSort(opt, dir)
                                    showSortDialog = false
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(opt.label)
                            if (activeTab.sortOption == opt) {
                                Text(
                                    if (activeTab.sortDirection == SortDirection.ASCENDING) "ASC" else "DESC",
                                    color = theme.primary,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSortDialog = false }) { Text("Done") } }
        )
    }
    if (showGoToPathDialog) {
        var typedPath by remember { mutableStateOf(activeTab.currentPath) }
        AlertDialog(
            onDismissRequest = { showGoToPathDialog = false },
            title = { Text("Go to Directory Path") },
            text = {
                OutlinedTextField(
                    value = typedPath,
                    onValueChange = { typedPath = it },
                    label = { Text("Directory path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.openPathInActiveTab(typedPath.trim())
                    showGoToPathDialog = false
                }) { Text("Open") }
            },
            dismissButton = { TextButton(onClick = { showGoToPathDialog = false }) { Text("Cancel") } }
        )
    }
    if (showZipDialog) {
        var zipName by remember { mutableStateOf("archive_${System.currentTimeMillis() / 1000}.zip") }
        AlertDialog(
            onDismissRequest = { showZipDialog = false },
            title = { Text("Compress to ZIP") },
            text = {
                OutlinedTextField(
                    value = zipName,
                    onValueChange = { zipName = it },
                    label = { Text("Archive filename") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.compressSelectionToZip(zipName.trim())
                    showZipDialog = false
                }) { Text("Create ZIP") }
            },
            dismissButton = { TextButton(onClick = { showZipDialog = false }) { Text("Cancel") } }
        )
    }
    conflict?.let {
        ConflictResolutionDialog(
            conflict = it,
            onResolve = { strategy -> viewModel.resolveConflictAndProceed(strategy) },
            onDismiss = { viewModel.dismissConflict() }
        )
    }
    properties?.let {
        FilePropertiesDialog(state = it, onDismiss = { viewModel.closeFileProperties() })
    }
}

@Composable
private fun SecondaryPanePanel(
    viewModel: ApexViewModel,
    pane: ExplorerTabState
) {
    val theme = LocalApexTheme.current
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.surface)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Panel B: ${pane.currentPath.substringAfterLast('/')}",
                style = MaterialTheme.typography.labelMedium,
                color = theme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    File(pane.currentPath).parentFile?.let {
                        if (it.canRead()) viewModel.refreshSecondaryPane(it.absolutePath)
                    }
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = "Secondary up", modifier = Modifier.size(18.dp))
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(pane.files, key = { it.id }) { node ->
                val selected = node.path in pane.selectedPaths
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) theme.secondary.copy(alpha = 0.2f) else theme.surface.copy(alpha = 0.7f))
                        .clickable {
                            if (node.isDirectory) viewModel.refreshSecondaryPane(node.path)
                            else viewModel.toggleSelectSecondary(node.path)
                        }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FileTypeIconBadge(node, size = 32.dp)
                    Column(Modifier.weight(1f)) {
                        Text(node.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (node.isDirectory) "${node.childCount ?: 0} items" else FormatUtils.formatBytes(node.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.onSurfaceVariant
                        )
                    }
                    if (selected) Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = theme.secondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PaneListing(
    tab: ExplorerTabState,
    compact: Boolean,
    onItemClick: (FileNode) -> Unit,
    onItemLongClick: (FileNode) -> Unit,
    onRename: (FileNode) -> Unit,
    onProperties: (FileNode) -> Unit,
    onFavorite: (FileNode) -> Unit,
    onShare: (FileNode) -> Unit,
    onVaultImport: (FileNode) -> Unit,
    onOpenHex: (FileNode) -> Unit
) {
    val theme = LocalApexTheme.current
    if (tab.isLoading) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    if (tab.error != null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(tab.error, color = theme.error, style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    if (tab.files.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This folder is empty", style = MaterialTheme.typography.titleMedium)
                Text("Use the toolbar above to create a file or folder.", style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
            }
        }
        return
    }

    if (tab.viewMode == ViewMode.ICON_GRID) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tab.files, key = { it.id }) { node ->
                val isSelected = node.path in tab.selectedPaths
                Surface(
                    color = if (isSelected) theme.primary.copy(alpha = 0.22f) else theme.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (isSelected) theme.primary else theme.onSurfaceVariant.copy(alpha = 0.14f),
                            RoundedCornerShape(14.dp)
                        )
                        .combinedClickable(
                            onClick = { if (tab.selectedPaths.isNotEmpty()) onItemLongClick(node) else onItemClick(node) },
                            onLongClick = { onItemLongClick(node) }
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FileTypeIconBadge(node, size = 48.dp)
                        Text(node.name, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (node.isDirectory) "${node.childCount ?: 0} items" else FormatUtils.formatBytes(node.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = theme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    } else {
        val isDevMode = tab.viewMode == ViewMode.DEVELOPER_LIST
        val isCompactRow = compact || tab.viewMode == ViewMode.COMPACT_LIST
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactRow) 4.dp else 8.dp)
        ) {
            items(tab.files, key = { it.id }) { node ->
                val isSelected = node.path in tab.selectedPaths
                var menuOpen by remember { mutableStateOf(false) }
                Surface(
                    color = if (isSelected) theme.primary.copy(alpha = 0.2f) else theme.surface.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(if (isCompactRow) 10.dp else 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isSelected) theme.primary else theme.onSurfaceVariant.copy(alpha = 0.12f),
                            RoundedCornerShape(if (isCompactRow) 10.dp else 14.dp)
                        )
                        .combinedClickable(
                            onClick = { if (tab.selectedPaths.isNotEmpty()) onItemLongClick(node) else onItemClick(node) },
                            onLongClick = { onItemLongClick(node) }
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = if (isCompactRow) 8.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FileTypeIconBadge(node, size = if (isCompactRow) 34.dp else 42.dp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = node.name,
                                style = if (isDevMode) MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily)
                                else MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = if (node.isDirectory) {
                                "${node.childCount ?: 0} items • ${FormatUtils.formatDate(node.lastModified)}"
                            } else {
                                "${FormatUtils.formatBytes(node.sizeBytes)} • ${node.extension.uppercase().ifEmpty { "FILE" }} • ${FormatUtils.formatDate(node.lastModified)}"
                            }
                            Text(
                                text = if (isDevMode) "${if (node.canRead) "r" else "-"}${if (node.canWrite) "w" else "-"}  $meta" else meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDevMode) theme.terminalAccent else theme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = theme.primary)
                        } else {
                            Box {
                                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Item options", tint = theme.onSurfaceVariant)
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Properties & Checksums") },
                                        leadingIcon = { Icon(Icons.Default.Info, null) },
                                        onClick = { menuOpen = false; onProperties(node) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                                        onClick = { menuOpen = false; onRename(node) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Toggle Favorite") },
                                        leadingIcon = { Icon(Icons.Default.Star, null) },
                                        onClick = { menuOpen = false; onFavorite(node) }
                                    )
                                    if (!node.isDirectory) {
                                        DropdownMenuItem(
                                            text = { Text("Inspect in Hex Viewer") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null) },
                                            onClick = { menuOpen = false; onOpenHex(node) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Encrypt to Secure Vault") },
                                            leadingIcon = { Icon(Icons.Default.Lock, null) },
                                            onClick = { menuOpen = false; onVaultImport(node) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Share") },
                                            leadingIcon = { Icon(Icons.Default.Share, null) },
                                            onClick = { menuOpen = false; onShare(node) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
