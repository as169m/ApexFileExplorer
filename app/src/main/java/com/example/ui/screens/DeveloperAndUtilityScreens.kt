package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.storage.FormatUtils
import com.example.engine.BatchRenameConfig
import com.example.engine.DiffType
import com.example.engine.RenameCaseMode
import com.example.engine.SyncActionType
import com.example.engine.SyncMode
import com.example.engine.TreeExportFormat
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalApexTheme
import com.example.ui.theme.RobotoMonoFamily
import com.example.ui.viewmodel.ApexViewModel
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DeveloperToolsScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val engine = viewModel.devToolsEngine

    var tabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("JSON", "XML", "Text", "Hash", "Tree Gen", "UUID/Time")

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Developer Toolbox", style = MaterialTheme.typography.titleMedium)
        }
        ScrollableTabRow(selectedTabIndex = tabIndex, containerColor = theme.surface, edgePadding = 8.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(selected = tabIndex == idx, onClick = { tabIndex = idx }, text = { Text(label) })
            }
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (tabIndex) {
                0 -> {
                    var jsonInput by remember { mutableStateOf("""{"app":"Apex","version":2,"offline":true,"modules":["vault","diff","tree"]}""") }
                    var jsonOut by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        label = { Text("JSON Input") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { jsonOut = engine.formatJson(jsonInput, false).getOrElse { "Error: ${it.message}" } }) { Text("Format & Validate") }
                        OutlinedButton(onClick = { jsonOut = engine.formatJson(jsonInput, true).getOrElse { "Error: ${it.message}" } }) { Text("Minify") }
                    }
                    if (jsonOut.isNotEmpty()) {
                        OutputCodeBox(jsonOut) {
                            clipboard.setText(AnnotatedString(jsonOut))
                            viewModel.showMessage("Copied JSON output")
                        }
                    }
                }
                1 -> {
                    var xmlInput by remember { mutableStateOf("""<config><env>prod</env><security xxe="disabled"/></config>""") }
                    var xmlOut by remember { mutableStateOf("") }
                    Text("XXE & external DTD resolution are strictly disabled for safe local parsing.", style = MaterialTheme.typography.labelSmall, color = theme.success)
                    OutlinedTextField(value = xmlInput, onValueChange = { xmlInput = it }, label = { Text("XML Input") }, minLines = 5, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { xmlOut = engine.formatXml(xmlInput, false).getOrElse { "XML Error: ${it.message}" } }) { Text("Format XML") }
                        OutlinedButton(onClick = { xmlOut = engine.formatXml(xmlInput, true).getOrElse { "XML Error: ${it.message}" } }) { Text("Minify") }
                    }
                    if (xmlOut.isNotEmpty()) {
                        OutputCodeBox(xmlOut) {
                            clipboard.setText(AnnotatedString(xmlOut))
                            viewModel.showMessage("Copied XML output")
                        }
                    }
                }
                2 -> {
                    var textIn by remember { mutableStateOf("Apex File Explorer\nKotlin Compose\nApex File Explorer") }
                    var textOut by remember { mutableStateOf("") }
                    OutlinedTextField(value = textIn, onValueChange = { textIn = it }, label = { Text("Text Input") }, minLines = 4, modifier = Modifier.fillMaxWidth())
                    Text(
                        "Chars: ${textIn.length} • Words: ${textIn.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size} • Lines: ${textIn.lines().size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { Button(onClick = { textOut = engine.base64Encode(textIn) }) { Text("Base64 Enc") } }
                        item { OutlinedButton(onClick = { textOut = engine.base64Decode(textIn).getOrElse { "Invalid Base64" } }) { Text("Base64 Dec") } }
                        item { OutlinedButton(onClick = { textOut = engine.urlEncode(textIn) }) { Text("URL Enc") } }
                        item { OutlinedButton(onClick = { textOut = engine.htmlEncode(textIn) }) { Text("HTML Esc") } }
                        item { OutlinedButton(onClick = { textOut = engine.removeDuplicateLines(textIn) }) { Text("Dedup Lines") } }
                        item { OutlinedButton(onClick = { textOut = engine.sortLines(textIn) }) { Text("Sort A-Z") } }
                    }
                    if (textOut.isNotEmpty()) {
                        OutputCodeBox(textOut) {
                            clipboard.setText(AnnotatedString(textOut))
                            viewModel.showMessage("Copied output")
                        }
                    }
                }
                3 -> {
                    var hashIn by remember { mutableStateOf("Apex File Explorer") }
                    var expected by remember { mutableStateOf("") }
                    val hashes = remember(hashIn) { engine.hashText(hashIn) }
                    OutlinedTextField(value = hashIn, onValueChange = { hashIn = it }, label = { Text("Input Text to Hash") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = expected, onValueChange = { expected = it }, label = { Text("Compare Expected Checksum (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (expected.isNotBlank()) {
                        val matches = expected.trim().equals(hashes.sha256, true) || expected.trim().equals(hashes.sha512, true) || expected.trim().equals(hashes.md5Legacy, true)
                        Text(
                            if (matches) "MATCH VERIFIED" else "NO MATCH",
                            color = if (matches) theme.success else theme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val block = """
                        SHA-256 (Recommended):
                        ${hashes.sha256}

                        SHA-512:
                        ${hashes.sha512}

                        CRC32:
                        ${hashes.crc32}

                        MD5 (Legacy integrity only — not cryptographic):
                        ${hashes.md5Legacy}

                        SHA-1 (Legacy integrity only — not cryptographic):
                        ${hashes.sha1Legacy}
                    """.trimIndent()
                    OutputCodeBox(block) {
                        clipboard.setText(AnnotatedString(hashes.sha256))
                        viewModel.showMessage("Copied SHA-256")
                    }
                }
                4 -> {
                    var treeRoot by remember { mutableStateOf(viewModel.storageManager.workspaceRoot.absolutePath) }
                    var format by remember { mutableStateOf(TreeExportFormat.PLAIN_TEXT) }
                    var includeSizes by remember { mutableStateOf(true) }
                    var excludeBuild by remember { mutableStateOf(true) }
                    var treeOut by remember { mutableStateOf("") }

                    LaunchedEffect(treeRoot, format, includeSizes, excludeBuild) {
                        treeOut = engine.generateDirectoryTree(
                            rootPath = treeRoot,
                            maxDepth = 4,
                            includeFiles = true,
                            includeSizes = includeSizes,
                            excludeBuildDirs = excludeBuild,
                            format = format
                        )
                    }
                    OutlinedTextField(value = treeRoot, onValueChange = { treeRoot = it }, label = { Text("Directory Path") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TreeExportFormat.entries) { fmt ->
                            FilterChip(selected = format == fmt, onClick = { format = fmt }, label = { Text(fmt.label) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeSizes, onCheckedChange = { includeSizes = it })
                        Text("Sizes", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(12.dp))
                        Checkbox(checked = excludeBuild, onCheckedChange = { excludeBuild = it })
                        Text("Ignore build/node_modules", style = MaterialTheme.typography.bodySmall)
                    }
                    OutputCodeBox(treeOut) {
                        clipboard.setText(AnnotatedString(treeOut))
                        viewModel.showMessage("Copied directory tree (${format.label})")
                    }
                }
                else -> {
                    var uuid by remember { mutableStateOf(engine.generateUuid()) }
                    var epochStr by remember { mutableStateOf((System.currentTimeMillis() / 1000L).toString()) }
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("UUID v4 Generator", style = MaterialTheme.typography.titleSmall)
                            Text(uuid, fontFamily = JetBrainsMonoFamily, color = theme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { uuid = engine.generateUuid() }) { Text("Generate New") }
                                OutlinedButton(onClick = {
                                    clipboard.setText(AnnotatedString(uuid))
                                    viewModel.showMessage("Copied UUID")
                                }) { Text("Copy") }
                            }
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Unix Timestamp Converter", style = MaterialTheme.typography.titleSmall)
                            OutlinedTextField(value = epochStr, onValueChange = { epochStr = it }, label = { Text("Epoch Seconds") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            val converted = epochStr.toLongOrNull()?.let { engine.convertUnixTimestamp(it) } ?: "Invalid timestamp"
                            Text(converted, fontFamily = JetBrainsMonoFamily, color = theme.terminalAccent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OutputCodeBox(text: String, onCopy: () -> Unit) {
    val theme = LocalApexTheme.current
    Surface(
        color = Color(0xFF060A10),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onCopy, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy output", tint = theme.primary, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                color = Color(0xFFE2E8F0),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            )
        }
    }
}

// --- Batch Rename Screen ---

@Composable
fun BatchRenameScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val targets by viewModel.batchRenameTargets.collectAsStateWithLifecycle()
    var config by remember { mutableStateOf(BatchRenameConfig(prefix = "Apex_", addNumbering = true)) }
    val previews = remember(targets, config) { viewModel.batchRenameEngine.buildPreview(targets, config) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Batch Rename (${targets.size} files)", style = MaterialTheme.typography.titleMedium)
            }
            Button(
                onClick = {
                    viewModel.executeBatchRename(previews)
                    onBack()
                },
                enabled = previews.any { it.originalName != it.proposedName && !it.hasConflict && !it.isInvalid }
            ) { Text("Apply") }
        }

        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = config.prefix, onValueChange = { config = config.copy(prefix = it) }, label = { Text("Prefix") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = config.suffix, onValueChange = { config = config.copy(suffix = it) }, label = { Text("Suffix") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = config.findText, onValueChange = { config = config.copy(findText = it) }, label = { Text("Find") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = config.replaceText, onValueChange = { config = config.copy(replaceText = it) }, label = { Text("Replace") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(RenameCaseMode.entries) { mode ->
                    FilterChip(selected = config.caseMode == mode, onClick = { config = config.copy(caseMode = mode) }, label = { Text(mode.label) })
                }
                item {
                    FilterChip(selected = config.addNumbering, onClick = { config = config.copy(addNumbering = !config.addNumbering) }, label = { Text("Numbering") })
                }
                item {
                    FilterChip(selected = config.useRegex, onClick = { config = config.copy(useRegex = !config.useRegex) }, label = { Text("Regex") })
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(previews, key = { it.sourcePath }) { item ->
                Surface(color = theme.surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.originalName, style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
                        Text(
                            "→ ${item.proposedName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = when {
                                item.hasConflict || item.isInvalid -> theme.error
                                item.originalName != item.proposedName -> theme.success
                                else -> theme.onBackground
                            }
                        )
                        if (item.hasConflict) Text("Conflict detected with existing or duplicate target name", style = MaterialTheme.typography.labelSmall, color = theme.error)
                        if (item.isInvalid) Text("Invalid filename characters", style = MaterialTheme.typography.labelSmall, color = theme.error)
                    }
                }
            }
        }
    }
}

// --- File Comparison & Folder Sync Screen ---

@Composable
fun CompareSyncScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val syncPlan by viewModel.syncPlan.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    val ws = viewModel.storageManager.workspaceRoot.absolutePath
    var leftPath by remember { mutableStateOf("$ws/Documents/release_notes_v1.txt") }
    var rightPath by remember { mutableStateOf("$ws/Documents/release_notes_v2.txt") }
    var ignoreWs by remember { mutableStateOf(false) }

    var srcFolder by remember { mutableStateOf("$ws/Documents") }
    var dstFolder by remember { mutableStateOf("$ws/Backups") }
    var syncMode by remember { mutableStateOf(SyncMode.UPDATE_NEWER) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Compare & Folder Sync", style = MaterialTheme.typography.titleMedium)
        }
        TabRow(selectedTabIndex = tab, containerColor = theme.surface) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("File Diff") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Folder Sync") })
        }

        if (tab == 0) {
            val leftText = remember(leftPath) { runCatching { File(leftPath).readText() }.getOrElse { "File not found: $leftPath" } }
            val rightText = remember(rightPath) { runCatching { File(rightPath).readText() }.getOrElse { "File not found: $rightPath" } }
            val diffLines = remember(leftText, rightText, ignoreWs) {
                viewModel.compareEngine.diffText(leftText, rightText, ignoreWhitespace = ignoreWs)
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = leftPath, onValueChange = { leftPath = it }, label = { Text("Left File") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = rightPath, onValueChange = { rightPath = it }, label = { Text("Right File") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FilterChip(selected = ignoreWs, onClick = { ignoreWs = !ignoreWs }, label = { Text("Ignore Whitespace") })
            }
            LazyColumn(
                modifier = Modifier.weight(1f).background(Color(0xFF060A10)).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(diffLines) { line ->
                    val bg = when (line.type) {
                        DiffType.ADDED -> Color(0xFF22C55E).copy(alpha = 0.2f)
                        DiffType.REMOVED -> Color(0xFFEF4444).copy(alpha = 0.2f)
                        DiffType.SAME -> Color.Transparent
                    }
                    val prefix = when (line.type) {
                        DiffType.ADDED -> "+"
                        DiffType.REMOVED -> "-"
                        DiffType.SAME -> " "
                    }
                    Text(
                        "$prefix ${line.content}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = Color(0xFFF8FAFC),
                        modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        } else {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = srcFolder, onValueChange = { srcFolder = it }, label = { Text("Source Folder") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dstFolder, onValueChange = { dstFolder = it }, label = { Text("Destination Folder") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SyncMode.entries) { m ->
                        FilterChip(selected = syncMode == m, onClick = { syncMode = m }, label = { Text(m.label) })
                    }
                }
                if (syncMode.destructive) {
                    Text("Warning: Mirror mode deletes destination files not present in source. Always inspect dry-run preview first.", color = theme.error, style = MaterialTheme.typography.labelSmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.buildFolderSyncPlan(srcFolder, dstFolder, syncMode) }) { Text("Dry-Run Preview") }
                    if (syncPlan.any { it.action != SyncActionType.IDENTICAL }) {
                        OutlinedButton(onClick = { viewModel.executeFolderSync() }) { Text("Execute Sync") }
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(syncPlan) { item ->
                    val badgeColor = when (item.action) {
                        SyncActionType.COPY_TO_DEST -> theme.primary
                        SyncActionType.COPY_TO_SOURCE -> theme.secondary
                        SyncActionType.DELETE_DEST -> theme.error
                        SyncActionType.IDENTICAL -> theme.onSurfaceVariant
                    }
                    Surface(color = theme.surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.relativePath, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(item.action.name, style = MaterialTheme.typography.labelSmall, color = badgeColor)
                        }
                    }
                }
            }
        }
    }
}

// --- Interactive Sandboxed Terminal Screen ---

@Composable
fun TerminalScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val clipboard = LocalClipboardManager.current
    val cwd by viewModel.terminalDir.collectAsStateWithLifecycle()
    val logs by viewModel.terminalLogs.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    val quickCmds = listOf("ls", "tree 2", "du", "df", "find *.kt", "help", "clear")

    Column(Modifier.fillMaxSize().background(Color(0xFF04080F))) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text("Apex File Console", style = MaterialTheme.typography.titleSmall, color = theme.terminalAccent)
                    Text("Sandboxed file API commands (not root shell)", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                }
            }
            IconButton(onClick = {
                val dump = logs.joinToString("\n") { "${it.prompt}$ ${it.command}\n${it.output}" }
                clipboard.setText(AnnotatedString(dump))
                viewModel.showMessage("Copied console output")
            }) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy console", tint = theme.primary)
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(quickCmds) { cmd ->
                Surface(
                    color = theme.elevatedSurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { viewModel.runTerminalCommand(cmd) }
                ) {
                    Text(cmd, fontFamily = RobotoMonoFamily, fontSize = 12.sp, color = theme.terminalAccent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(logs) { entry ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "apex:${entry.prompt}$ ${entry.command}",
                        fontFamily = RobotoMonoFamily,
                        fontSize = 12.sp,
                        color = theme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    if (entry.output.isNotEmpty()) {
                        Text(
                            entry.output,
                            fontFamily = RobotoMonoFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFDCFCE7)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("${File(cwd).name}$ enter command...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("terminal_input")
            )
            IconButton(
                onClick = {
                    if (input.isNotBlank()) {
                        viewModel.runTerminalCommand(input)
                        input = ""
                    }
                },
                modifier = Modifier.testTag("terminal_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Execute command", tint = theme.terminalAccent)
            }
        }
    }
}
