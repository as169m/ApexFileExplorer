package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.storage.FileCategory
import com.example.core.storage.FileNode
import com.example.core.storage.FormatUtils
import com.example.ui.components.FileTypeIconBadge
import com.example.ui.components.StorageTreemapView
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalApexTheme
import com.example.ui.viewmodel.ApexViewModel

@Composable
fun SearchScreen(
    viewModel: ApexViewModel,
    onOpenFile: (FileNode) -> Unit
) {
    val theme = LocalApexTheme.current
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val results by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val savedSearches by viewModel.savedSearches.collectAsStateWithLifecycle()

    var inputText by remember(query) { mutableStateOf(query) }
    var selectedCategory by remember { mutableStateOf<FileCategory?>(null) }
    var includeHidden by remember { mutableStateOf(false) }

    val syntaxSnippets = listOf(
        "ext:kt", "ext:json", "ext:pdf", "size:>1KB", "modified:today", "content:\"Apex\"", "regex:.*\\.log$"
    )

    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Global File Search", style = MaterialTheme.typography.headlineSmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Search name, ext:kt, size:>1MB, content:\"foo\"") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (inputText.isNotEmpty()) {
                        IconButton(onClick = { inputText = ""; viewModel.runSearch("", selectedCategory, includeHidden) }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("global_search_input")
            )
            Button(
                onClick = { viewModel.runSearch(inputText, selectedCategory, includeHidden) },
                modifier = Modifier.height(54.dp).testTag("global_search_btn")
            ) { Text("Find") }
        }

        // Developer Syntax Quick Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(syntaxSnippets) { snippet ->
                Surface(
                    color = theme.elevatedSurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        inputText = if (inputText.isBlank()) snippet else "$inputText $snippet"
                        viewModel.runSearch(inputText, selectedCategory, includeHidden)
                    }
                ) {
                    Text(
                        snippet,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = theme.terminalAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (inputText.isNotBlank()) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.saveCurrentSearch(inputText) },
                        label = { Text("Save") },
                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }

        // Category Filter Row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null; viewModel.runSearch(inputText, null, includeHidden) },
                    label = { Text("All") }
                )
            }
            items(listOf(FileCategory.CODE, FileCategory.DOCUMENTS, FileCategory.IMAGES, FileCategory.ARCHIVES, FileCategory.APK)) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat; viewModel.runSearch(inputText, cat, includeHidden) },
                    label = { Text(cat.label) }
                )
            }
            item {
                FilterChip(
                    selected = includeHidden,
                    onClick = { includeHidden = !includeHidden; viewModel.runSearch(inputText, selectedCategory, includeHidden) },
                    label = { Text("Hidden") }
                )
            }
        }

        if (savedSearches.isNotEmpty() && results.isEmpty() && !isSearching) {
            Text("Saved Searches", style = MaterialTheme.typography.labelLarge, color = theme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(savedSearches, key = { it.id }) { s ->
                    FilterChip(
                        selected = true,
                        onClick = { inputText = s.query; viewModel.runSearch(s.query, selectedCategory, includeHidden) },
                        label = { Text(s.label) },
                        trailingIcon = {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Delete saved search",
                                modifier = Modifier.size(16.dp).clickable { viewModel.deleteSavedSearch(s.id) }
                            )
                        }
                    )
                }
            }
        }

        if (isSearching) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        Text(
            "${results.size} result(s)",
            style = MaterialTheme.typography.labelMedium,
            color = theme.onSurfaceVariant
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(results, key = { it.id }) { node ->
                Surface(
                    color = theme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenFile(node) }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FileTypeIconBadge(node, size = 38.dp)
                        Column(Modifier.weight(1f)) {
                            Text(node.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${FormatUtils.formatBytes(node.sizeBytes)} • ${node.displayLocation}",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StorageScreen(
    viewModel: ApexViewModel,
    onOpenFolder: (String) -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val theme = LocalApexTheme.current
    val report by viewModel.storageReport.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzingStorage.collectAsStateWithLifecycle()
    val duplicates by viewModel.duplicateGroups.collectAsStateWithLifecycle()
    val isScanningDups by viewModel.isScanningDuplicates.collectAsStateWithLifecycle()
    val recycleItems by viewModel.recycleBinItems.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Treemap", "Duplicates", "Cleanup")

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Storage Analyzer", style = MaterialTheme.typography.headlineSmall)
                Text(
                    report?.let { "${it.scannedFiles} files • ${FormatUtils.formatBytes(it.totalAccessibleBytes)} accessible" }
                        ?: "Tap refresh to scan",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onOpenRoute("recycle_bin") },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Trash (${recycleItems.size})")
                }
                IconButton(onClick = {
                    viewModel.runStorageAnalysis()
                    if (selectedTab == 1) viewModel.scanDuplicates()
                }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Rescan storage", tint = theme.primary)
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab, containerColor = theme.surface) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = {
                        selectedTab = idx
                        if (idx == 1 && duplicates.isEmpty()) viewModel.scanDuplicates()
                    },
                    text = { Text(label) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                if (isAnalyzing) LinearProgressIndicator(Modifier.fillMaxWidth())
                val rep = report
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (rep != null) {
                        item {
                            Text("Interactive Folder Treemap", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            StorageTreemapView(
                                folders = rep.topFolders,
                                onFolderClick = { onOpenFolder(it.path) }
                            )
                            if (rep.incompleteScan) {
                                Text(
                                    "Note: Some protected system directories were skipped due to Android scoped storage.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.folderAccent,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }

                        item {
                            Text("Distribution by Category", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            val total = rep.totalAccessibleBytes.coerceAtLeast(1L).toFloat()
                            Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    rep.categoryBreakdown.forEach { cat ->
                                        val frac = (cat.sizeBytes / total).coerceIn(0f, 1f)
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${cat.category.label} (${cat.fileCount})", style = MaterialTheme.typography.bodySmall)
                                                Text(FormatUtils.formatBytes(cat.sizeBytes), style = MaterialTheme.typography.labelMedium, color = theme.primary)
                                            }
                                            LinearProgressIndicator(
                                                progress = { frac },
                                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item { Text("Largest Accessible Files", style = MaterialTheme.typography.titleMedium) }
                        items(rep.largestFiles.take(15), key = { it.id }) { file ->
                            Surface(color = theme.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FileTypeIconBadge(file, size = 36.dp)
                                    Column(Modifier.weight(1f)) {
                                        Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(file.displayLocation, style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(FormatUtils.formatBytes(file.sizeBytes), style = MaterialTheme.typography.labelMedium, color = theme.primary)
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (isScanningDups) LinearProgressIndicator(Modifier.fillMaxWidth())
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Staged SHA-256 Duplicate Finder", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Size grouping → 8KB partial hash → full SHA-256 verification. Savings: ${FormatUtils.formatBytes(duplicates.sumOf { it.potentialSavingsBytes })}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = theme.onSurfaceVariant
                                    )
                                }
                                Button(onClick = { viewModel.scanDuplicates() }, modifier = Modifier.testTag("scan_duplicates_btn")) {
                                    Text("Scan")
                                }
                            }
                        }
                    }
                    if (duplicates.isEmpty() && !isScanningDups) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("No exact duplicate files detected.", color = theme.onSurfaceVariant)
                            }
                        }
                    }
                    items(duplicates, key = { it.sha256 }) { group ->
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "${group.files.size} exact copies • ${FormatUtils.formatBytes(group.fileSize)} each",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = theme.folderAccent
                                    )
                                    Text(
                                        "Save ${FormatUtils.formatBytes(group.potentialSavingsBytes)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = theme.success
                                    )
                                }
                                Text(
                                    "SHA-256: ${group.sha256.take(24)}…",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = theme.onSurfaceVariant
                                )
                                group.files.forEachIndexed { i, f ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${if (i == 0) "[Keep Newest] " else ""}${f.name}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal
                                            )
                                            Text(f.displayLocation, style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (i > 0) {
                                            IconButton(onClick = {
                                                viewModel.deleteItems(listOf(f.path))
                                                viewModel.scanDuplicates()
                                            }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remove duplicate", tint = theme.error)
                                            }
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val extras = group.files.drop(1).map { it.path }
                                        viewModel.deleteItems(extras)
                                        viewModel.scanDuplicates()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.FileCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Keep Newest, Move ${group.files.size - 1} Extra(s) to Trash")
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val groups = report?.cleanupGroups.orEmpty()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Honest Storage Cleanup Assistant", style = MaterialTheme.typography.titleSmall, color = theme.primary)
                                Text(
                                    "Reviews accessible empty folders, logs/temp artifacts, APK installers, archives, and large files. Personal files are never deleted automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = theme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (groups.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("Workspace looks clean!", color = theme.success)
                            }
                        }
                    }
                    items(groups, key = { it.id }) { grp ->
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${grp.title} (${grp.items.size})", style = MaterialTheme.typography.titleSmall)
                                        Text(grp.description, style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
                                    }
                                    Text(FormatUtils.formatBytes(grp.recoverableBytes), style = MaterialTheme.typography.labelLarge, color = theme.folderAccent)
                                }
                                grp.items.take(4).forEach { f ->
                                    Text("• ${f.name} (${FormatUtils.formatBytes(f.sizeBytes)})", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.deleteItems(grp.items.map { it.path })
                                        viewModel.runStorageAnalysis()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Move ${grp.items.size} Item(s) to Recycle Bin")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecycleBinScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val items by viewModel.recycleBinItems.collectAsStateWithLifecycle()
    var confirmEmpty by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text("Recycle Bin", style = MaterialTheme.typography.titleMedium)
                    Text("${items.size} item(s) • ${FormatUtils.formatBytes(items.sumOf { it.sizeBytes })}", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                }
            }
            if (items.isNotEmpty()) {
                TextButton(onClick = { confirmEmpty = true }) {
                    Text("Empty Bin", color = theme.error)
                }
            }
        }

        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Recycle Bin is empty.", color = theme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.fileName, style = MaterialTheme.typography.titleSmall)
                                Text("Origin: ${item.originalPath}", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${FormatUtils.formatBytes(item.sizeBytes)} • Deleted ${FormatUtils.formatDate(item.deletedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.folderAccent
                                )
                            }
                            Row {
                                IconButton(onClick = { viewModel.restoreRecycleItem(item) }) {
                                    Icon(Icons.Default.RestoreFromTrash, contentDescription = "Restore", tint = theme.success)
                                }
                                IconButton(onClick = { viewModel.permanentlyDeleteRecycleItem(item) }) {
                                    Icon(Icons.Default.DeleteForever, contentDescription = "Delete permanently", tint = theme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Empty Recycle Bin?") },
            text = { Text("All ${items.size} trashed items will be permanently removed and cannot be recovered.") },
            confirmButton = {
                Button(onClick = { viewModel.emptyRecycleBin(); confirmEmpty = false }) { Text("Empty Permanently") }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancel") } }
        )
    }
}
