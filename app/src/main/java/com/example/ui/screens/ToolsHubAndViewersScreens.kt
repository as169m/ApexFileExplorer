package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.storage.FormatUtils
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalApexTheme
import com.example.ui.viewmodel.ApexViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

data class ToolHubEntry(
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun ToolsHubScreen(
    viewModel: ApexViewModel,
    onOpenRoute: (String) -> Unit
) {
    val theme = LocalApexTheme.current
    val tools = remember(theme) {
        listOf(
            ToolHubEntry("Code Editor", "Syntax highlight, search & save", "code_editor", Icons.Default.Code, theme.primary),
            ToolHubEntry("Terminal Console", "ls, cd, tree, sha256, cat, du", "terminal", Icons.Default.Terminal, theme.terminalAccent),
            ToolHubEntry("Secure Vault", "AES-256-GCM encrypted files", "vault", Icons.Default.Lock, Color(0xFFEC4899)),
            ToolHubEntry("Dev Toolbox", "JSON, XML, Base64, Hash, Tree", "dev_tools", Icons.Default.Build, theme.secondary),
            ToolHubEntry("Wi-Fi & Network", "LAN HTTP server & remotes", "network", Icons.Default.Wifi, Color(0xFF14B8A6)),
            ToolHubEntry("Compare & Sync", "Text diff & folder sync dry-run", "compare_sync", Icons.AutoMirrored.Filled.CompareArrows, Color(0xFF38BDF8)),
            ToolHubEntry("Batch Rename", "Regex, case, numbering preview", "batch_rename", Icons.Default.DriveFileRenameOutline, theme.folderAccent),
            ToolHubEntry("Archive Manager", "Browse, verify & safe ZIP extract", "archive_explorer", Icons.Default.FolderZip, Color(0xFFF97316)),
            ToolHubEntry("Hex Viewer", "Paged binary & ASCII inspector", "hex_viewer", Icons.Default.Memory, Color(0xFFA855F7)),
            ToolHubEntry("Workspaces & APK", "Project detector & APK parser", "workspaces_apk", Icons.Default.Android, Color(0xFF22C55E)),
            ToolHubEntry("Auto-Org & Backup", "Rules, backups & activity log", "org_backup", Icons.Default.AutoFixHigh, Color(0xFFEAB308)),
            ToolHubEntry("Recycle Bin", "Restore deleted local files", "recycle_bin", Icons.Default.DeleteOutline, Color(0xFFFB7185)),
            ToolHubEntry("20-Theme Studio", "Themes, wallpapers & layout", "settings_studio", Icons.Default.Palette, theme.primary),
            ToolHubEntry("Diagnostics", "Permissions matrix & health", "settings_studio", Icons.Default.Settings, Color(0xFF94A3B8))
        )
    }

    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Apex Pro Tools & Utilities", style = MaterialTheme.typography.headlineSmall)
        Text("All utilities run 100% locally on-device with zero telemetry.", style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(tools) { item ->
                Surface(
                    color = theme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .border(1.dp, item.accent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .clickable {
                            if (item.route == "batch_rename") viewModel.prepareBatchRenameFromActiveTab()
                            if (item.route == "workspaces_apk") viewModel.refreshWorkspacesAndApks()
                            if (item.route == "archive_explorer" && viewModel.activeArchivePath.value == null) {
                                val sampleZip = File(viewModel.storageManager.workspaceRoot, "Archives/apex_starter_bundle.zip")
                                if (sampleZip.exists()) viewModel.openArchive(sampleZip.absolutePath)
                            }
                            if (item.route == "code_editor" && viewModel.activeViewerPath.value == null) {
                                val sampleKt = File(viewModel.storageManager.workspaceRoot, "Projects/Android-Native/app/src/MainController.kt")
                                if (sampleKt.exists()) viewModel.setActiveViewerFile(sampleKt.absolutePath)
                            }
                            if (item.route == "hex_viewer" && viewModel.activeViewerPath.value == null) {
                                val samplePng = File(viewModel.storageManager.workspaceRoot, "Pictures/apex_blueprint_card.png")
                                if (samplePng.exists()) viewModel.setActiveViewerFile(samplePng.absolutePath)
                            }
                            onOpenRoute(item.route)
                        }
                        .testTag("tool_${item.route}")
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(item.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(item.icon, contentDescription = item.title, tint = item.accent)
                        }
                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(item.subtitle, style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant, maxLines = 2)
                    }
                }
            }
        }
    }
}

// --- Built-In Syntax-Highlighted Code Editor ---

private class SyntaxHighlightTransformation(
    private val keywordColor: Color,
    private val stringColor: Color,
    private val commentColor: Color,
    private val numberColor: Color
) : VisualTransformation {
    private val keywords = Regex("\\b(package|import|class|object|interface|fun|val|var|if|else|when|for|while|return|true|false|null|private|public|suspend|data|const|function|export|def|from|async|await|SELECT|FROM|WHERE)\\b")
    private val strings = Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'")
    private val comments = Regex("//[^\\n]*|#[^\\n]*")
    private val numbers = Regex("\\b[0-9]+(?:\\.[0-9]+)?\\b")

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val highlighted = buildAnnotatedString {
            append(raw)
            keywords.findAll(raw).forEach { m -> addStyle(SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1) }
            numbers.findAll(raw).forEach { m -> addStyle(SpanStyle(color = numberColor), m.range.first, m.range.last + 1) }
            strings.findAll(raw).forEach { m -> addStyle(SpanStyle(color = stringColor), m.range.first, m.range.last + 1) }
            comments.findAll(raw).forEach { m -> addStyle(SpanStyle(color = commentColor), m.range.first, m.range.last + 1) }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

@Composable
fun CodeEditorScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val activePath by viewModel.activeViewerPath.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val file = remember(activePath) {
        val candidate = activePath?.let { File(it) }
        if (candidate != null && candidate.exists() && candidate.isFile) candidate
        else File(viewModel.storageManager.workspaceRoot, "Projects/Android-Native/app/src/MainController.kt")
    }

    var content by remember(file.absolutePath) { mutableStateOf("") }
    var undoStack by remember(file.absolutePath) { mutableStateOf<List<String>>(emptyList()) }
    var isDirty by remember(file.absolutePath) { mutableStateOf(false) }
    var readOnly by remember { mutableStateOf(false) }
    var searchTerm by remember { mutableStateOf("") }
    var replaceTerm by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var truncatedWarning by remember { mutableStateOf(false) }

    LaunchedEffect(file.absolutePath) {
        withContext(Dispatchers.IO) {
            if (file.exists()) {
                val maxRead = 256 * 1024 // Memory-safe cap (256 KB)
                truncatedWarning = file.length() > maxRead
                content = file.inputStream().use { ins ->
                    val bytes = ByteArray(minOf(file.length().toInt(), maxRead))
                    val r = ins.read(bytes).coerceAtLeast(0)
                    String(bytes, 0, r, Charsets.UTF_8)
                }
                readOnly = truncatedWarning
            }
        }
    }

    val editorThemes = listOf("VS_CODE_DARK", "DRACULA", "TOKYO_NIGHT", "MATRIX_GREEN", "NORD")
    val (bgColor, kwColor, strColor, cmtColor, numColor) = when (prefs.editorTheme) {
        "DRACULA" -> listOf(Color(0xFF282A36), Color(0xFFFF79C6), Color(0xFFF1FA8C), Color(0xFF6272A4), Color(0xFFBD93F9))
        "TOKYO_NIGHT" -> listOf(Color(0xFF1A1B26), Color(0xFFBB9AF7), Color(0xFF9ECE6A), Color(0xFF565F89), Color(0xFFFF9E64))
        "MATRIX_GREEN" -> listOf(Color(0xFF040D06), Color(0xFF00FF41), Color(0xFF86EFAC), Color(0xFF166534), Color(0xFF4ADE80))
        "NORD" -> listOf(Color(0xFF2E3440), Color(0xFF81A1C1), Color(0xFFA3BE8C), Color(0xFF616E88), Color(0xFFB48EAD))
        else -> listOf(Color(0xFF1E1E1E), Color(0xFF569CD6), Color(0xFFCE9178), Color(0xFF6A9955), Color(0xFFB5CEA8))
    }

    val syntaxTransform = remember(prefs.editorTheme) {
        SyntaxHighlightTransformation(kwColor, strColor, cmtColor, numColor)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text(
                    "${file.name}${if (isDirty) " •" else ""}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${content.lines().size} lines • ${FormatUtils.formatBytes(file.length())}${if (readOnly) " • READ ONLY" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    val prev = undoStack.lastOrNull() ?: return@IconButton
                    undoStack = undoStack.dropLast(1)
                    content = prev
                    isDirty = true
                },
                enabled = undoStack.isNotEmpty()
            ) { Icon(Icons.Default.Undo, contentDescription = "Undo") }
            IconButton(onClick = { showSearchBar = !showSearchBar }) {
                Icon(Icons.Default.Code, contentDescription = "Search & Replace")
            }
            IconButton(
                onClick = {
                    if (!readOnly) {
                        runCatching { file.writeText(content) }
                            .onSuccess {
                                isDirty = false
                                viewModel.showMessage("Saved ${file.name}")
                            }
                            .onFailure { viewModel.showMessage("Save failed: ${it.message}") }
                    }
                },
                enabled = !readOnly && isDirty,
                modifier = Modifier.testTag("code_save_btn")
            ) { Icon(Icons.Default.Save, contentDescription = "Save file", tint = if (isDirty) theme.success else theme.onSurfaceVariant) }
        }

        // Editor theme switcher chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            editorThemes.forEach { tName ->
                FilterChip(
                    selected = prefs.editorTheme == tName,
                    onClick = { viewModel.setEditorTheme(tName) },
                    label = { Text(tName.replace("_", " "), style = MaterialTheme.typography.labelSmall) }
                )
            }
            FilterChip(
                selected = readOnly,
                onClick = { if (!truncatedWarning) readOnly = !readOnly },
                label = { Text(if (readOnly) "Read-Only" else "Editable", style = MaterialTheme.typography.labelSmall) }
            )
        }

        if (showSearchBar) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchTerm,
                    onValueChange = { searchTerm = it },
                    placeholder = { Text("Find") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = replaceTerm,
                    onValueChange = { replaceTerm = it },
                    placeholder = { Text("Replace") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (searchTerm.isNotEmpty() && !readOnly) {
                        undoStack = (undoStack + content).takeLast(15)
                        content = content.replace(searchTerm, replaceTerm)
                        isDirty = true
                    }
                }) { Text("All") }
            }
        }

        if (truncatedWarning) {
            Text(
                "Large file preview capped at 256 KB for memory safety (Read-Only).",
                style = MaterialTheme.typography.labelSmall,
                color = theme.folderAccent,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        val linesCount = remember(content) { content.lines().size.coerceAtLeast(1) }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(bgColor)
                .verticalScroll(rememberScrollState())
                .padding(8.dp)
        ) {
            // Line numbers gutter
            Column(
                modifier = Modifier.padding(end = 10.dp),
                horizontalAlignment = Alignment.End
            ) {
                for (i in 1..linesCount) {
                    Text(
                        "$i",
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = Color(0xFF64748B)
                        )
                    )
                }
            }
            BasicTextField(
                value = content,
                onValueChange = { updated ->
                    if (!readOnly) {
                        if (kotlin.math.abs(updated.length - content.length) > 1 || updated.endsWith("\n")) {
                            undoStack = (undoStack + content).takeLast(15)
                        }
                        content = updated
                        isDirty = true
                    }
                },
                readOnly = readOnly,
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = Color(0xFFE2E8F0)
                ),
                cursorBrush = SolidColor(theme.primary),
                visualTransformation = syntaxTransform,
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()).testTag("code_editor_field")
            )
        }
    }
}

// --- Paged Hex & Binary Viewer ---

@Composable
fun HexViewerScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val activePath by viewModel.activeViewerPath.collectAsStateWithLifecycle()
    val file = remember(activePath) {
        val f = activePath?.let { File(it) }
        if (f != null && f.exists() && f.isFile) f
        else File(viewModel.storageManager.workspaceRoot, "Pictures/apex_blueprint_card.png")
    }

    val pageSize = 512L
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageBytes by remember { mutableStateOf(ByteArray(0)) }
    val totalPages = remember(file.length()) { ((file.length() + pageSize - 1) / pageSize).toInt().coerceAtLeast(1) }

    LaunchedEffect(file.absolutePath, pageIndex) {
        pageBytes = withContext(Dispatchers.IO) {
            runCatching {
                RandomAccessFile(file, "r").use { raf ->
                    val offset = pageIndex * pageSize
                    raf.seek(offset)
                    val buf = ByteArray(pageSize.toInt())
                    val read = raf.read(buf).coerceAtLeast(0)
                    buf.copyOf(read)
                }
            }.getOrDefault(ByteArray(0))
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text("Hex Viewer: ${file.name}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${FormatUtils.formatBytes(file.length())} • Page ${pageIndex + 1}/$totalPages (512 B/page)",
                        style = MaterialTheme.typography.labelSmall,
                        color = theme.onSurfaceVariant
                    )
                }
            }
            Row {
                IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous page")
                }
                IconButton(onClick = { if (pageIndex < totalPages - 1) pageIndex++ }, enabled = pageIndex < totalPages - 1) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next page")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().background(Color(0xFF060A10)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val rows = (pageBytes.size + 7) / 8
            items(rows) { row ->
                val start = row * 8
                val end = minOf(start + 8, pageBytes.size)
                val absOffset = pageIndex * pageSize + start
                val hexPart = (start until end).joinToString(" ") { "%02X".format(pageBytes[it]) }.padEnd(23, ' ')
                val asciiPart = (start until end).map { b ->
                    val c = b.toInt() and 0xFF
                    if (c in 32..126) c.toChar() else '.'
                }.joinToString("")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("%08X".format(absOffset), fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = theme.primary)
                    Text(hexPart, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = Color(0xFFE2E8F0))
                    Text(asciiPart, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = theme.terminalAccent)
                }
            }
        }
    }
}

// --- Built-In Image Viewer (Coil + Pinch/Pan/Rotate) ---

@Composable
fun ImageViewerScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val activePath by viewModel.activeViewerPath.collectAsStateWithLifecycle()
    val file = remember(activePath) {
        val f = activePath?.let { File(it) }
        if (f != null && f.exists()) f else File(viewModel.storageManager.workspaceRoot, "Pictures/apex_blueprint_card.png")
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var rotation by remember { mutableFloatStateOf(0f) }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(FormatUtils.formatBytes(file.length()), style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { rotation = (rotation + 90f) % 360f }) {
                Icon(Icons.Default.RotateRight, contentDescription = "Rotate 90 degrees")
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = file,
                contentDescription = file.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                        rotationZ = rotation
                    )
            )
        }
    }
}

// --- Built-In PDF Viewer (Real Android PdfRenderer) ---

@Composable
fun PdfViewerScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val activePath by viewModel.activeViewerPath.collectAsStateWithLifecycle()
    val file = remember(activePath) {
        val f = activePath?.let { File(it) }
        if (f != null && f.exists()) f else File(viewModel.storageManager.workspaceRoot, "Documents/Apex_Architecture_Brief.pdf")
    }

    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(file.absolutePath, pageIndex) {
        withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageCount = renderer.pageCount
                        if (renderer.pageCount > 0) {
                            val clamped = pageIndex.coerceIn(0, renderer.pageCount - 1)
                            renderer.openPage(clamped).use { page ->
                                val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                pageBitmap = bmp
                            }
                        }
                    }
                }
            }.onFailure { errorMsg = it.message }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Page ${if (pageCount > 0) pageIndex + 1 else 0} of $pageCount", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                }
            }
            Row {
                IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous page")
                }
                IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next page")
                }
            }
        }
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().background(Color(0xFF1E293B)).padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                errorMsg != null -> Text("PDF Error: $errorMsg", color = theme.error)
                pageBitmap != null -> Image(
                    bitmap = pageBitmap!!.asImageBitmap(),
                    contentDescription = "PDF Page ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                )
                else -> Text("Rendering PDF...", color = theme.onSurfaceVariant)
            }
        }
    }
}

// --- Built-In Audio/Media Player ---

@Composable
fun MediaPlayerScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val activePath by viewModel.activeViewerPath.collectAsStateWithLifecycle()
    val file = remember(activePath) { activePath?.let { File(it) } }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(1) }
    var statusText by remember { mutableStateOf("Ready") }

    val mediaPlayer = remember(file?.absolutePath) {
        MediaPlayer().apply {
            if (file != null && file.exists()) {
                runCatching {
                    setDataSource(file.absolutePath)
                    prepare()
                    durationMs = duration.coerceAtLeast(1)
                }.onFailure { statusText = "Unsupported media format: ${it.message}" }
            }
        }
    }

    DisposableEffect(mediaPlayer) {
        onDispose { runCatching { mediaPlayer.release() } }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            positionMs = runCatching { mediaPlayer.currentPosition }.getOrDefault(0)
            if (!runCatching { mediaPlayer.isPlaying }.getOrDefault(false)) isPlaying = false
            delay(300)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Apex Media Player", style = MaterialTheme.typography.titleMedium)
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(file?.name ?: "No media selected", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(statusText, style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
            Slider(
                value = positionMs.toFloat(),
                onValueChange = {
                    positionMs = it.toInt()
                    runCatching { mediaPlayer.seekTo(positionMs) }
                },
                valueRange = 0f..durationMs.toFloat()
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = {
                runCatching {
                    if (isPlaying) {
                        mediaPlayer.pause()
                        isPlaying = false
                    } else {
                        mediaPlayer.start()
                        isPlaying = true
                    }
                }
            }) {
                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isPlaying) "Pause" else "Play")
            }
        }
    }
}

// --- Archive Explorer Screen ---

@Composable
fun ArchiveExplorerScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val archivePath by viewModel.activeArchivePath.collectAsStateWithLifecycle()
    val entries by viewModel.archiveEntries.collectAsStateWithLifecycle()
    val integrity by viewModel.archiveIntegrity.collectAsStateWithLifecycle()

    val archiveFile = remember(archivePath) { archivePath?.let { File(it) } }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text("Archive Explorer", style = MaterialTheme.typography.titleMedium)
                Text(archiveFile?.name ?: "Select a ZIP file in Explorer", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
            }
        }

        if (archiveFile != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val destDir = File(archiveFile.parentFile ?: viewModel.storageManager.workspaceRoot, archiveFile.nameWithoutExtension)
                        viewModel.extractActiveArchive(destDir.absolutePath)
                    },
                    modifier = Modifier.weight(1f).testTag("extract_archive_btn")
                ) { Text("Extract Safely") }
                OutlinedButton(
                    onClick = { viewModel.verifyActiveArchive() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.VerifiedUser, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Integrity")
                }
            }

            integrity?.let { rep ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = theme.elevatedSurface),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (rep.isValid) "Integrity Verified (CRC32 + Zip Slip Safe)" else "Integrity Warnings Found",
                            color = if (rep.isValid) theme.success else theme.error,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "${rep.totalEntries} entries • Compressed: ${FormatUtils.formatBytes(rep.totalCompressedBytes)} → Uncompressed: ${FormatUtils.formatBytes(rep.totalUncompressedBytes)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        rep.warnings.forEach { w -> Text("• $w", color = theme.error, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(entries, key = { it.name }) { entry ->
                Surface(color = theme.surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.bodyMedium, fontFamily = JetBrainsMonoFamily)
                            Text(
                                "Uncompressed: ${FormatUtils.formatBytes(entry.uncompressedSize)} • Compressed: ${FormatUtils.formatBytes(entry.compressedSize)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.onSurfaceVariant
                            )
                        }
                        if (!entry.isDirectory && archiveFile != null) {
                            TextButton(onClick = {
                                val destDir = File(archiveFile.parentFile ?: viewModel.storageManager.workspaceRoot, "${archiveFile.nameWithoutExtension}_extracted")
                                viewModel.extractActiveArchive(destDir.absolutePath, setOf(entry.name))
                            }) { Text("Extract") }
                        }
                    }
                }
            }
        }
    }
}
