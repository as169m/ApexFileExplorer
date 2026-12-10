package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.storage.ConflictStrategy
import com.example.core.storage.FileCategory
import com.example.core.storage.FileNode
import com.example.core.storage.FormatUtils
import com.example.engine.FolderSizeEntry
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalApexTheme
import com.example.ui.viewmodel.FilePropertiesState
import com.example.ui.viewmodel.PendingPasteConflict

/**
 * Ambient wallpaper backdrop rendered with subtle Canvas patterns so text contrast always stays crisp.
 */
@Composable
fun ApexWallpaperBackdrop(
    style: String,
    opacity: Float,
    modifier: Modifier = Modifier
) {
    val theme = LocalApexTheme.current
    Canvas(modifier = modifier.fillMaxSize().background(theme.background)) {
        if (style == "NONE" || opacity <= 0.01f) return@Canvas
        when (style) {
            "CIRCUIT_GRID" -> {
                val step = 56f
                val gridColor = theme.primary.copy(alpha = opacity * 0.28f)
                var x = 0f
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(theme.primary.copy(alpha = opacity * 0.35f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.12f),
                        radius = size.minDimension * 0.65f
                    ),
                    radius = size.minDimension * 0.65f,
                    center = Offset(size.width * 0.85f, size.height * 0.12f)
                )
            }
            "RADIAL_GLOW" -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            theme.primary.copy(alpha = opacity * 0.45f),
                            theme.secondary.copy(alpha = opacity * 0.25f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.2f, size.height * 0.15f),
                        radius = size.maxDimension * 0.85f
                    )
                )
            }
            "MATRIX_RAIN" -> {
                val colWidth = 36f
                var x = 18f
                var i = 0
                while (x < size.width) {
                    val h = ((i * 73) % 240 + 80).toFloat()
                    val yStart = ((i * 119) % size.height.toInt().coerceAtLeast(1)).toFloat()
                    drawLine(
                        color = theme.terminalAccent.copy(alpha = opacity * 0.45f),
                        start = Offset(x, yStart),
                        end = Offset(x, (yStart + h).coerceAtMost(size.height)),
                        strokeWidth = 2.5f
                    )
                    x += colWidth
                    i++
                }
            }
            "TERMINAL_SCAN" -> {
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        color = theme.terminalAccent.copy(alpha = opacity * 0.18f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5f
                    )
                    y += 12f
                }
            }
        }
    }
}

@Composable
fun FileTypeIconBadge(
    node: FileNode,
    size: Dp = 40.dp
) {
    val theme = LocalApexTheme.current
    val (icon, tint) = remember(node.isDirectory, node.extension, node.category, theme) {
        resolveFileIconAndTint(node, theme.folderAccent, theme.primary, theme.secondary, theme.terminalAccent)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (node.isDirectory) "Folder" else "${node.extension} file",
            tint = tint,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

fun resolveFileIconAndTint(
    node: FileNode,
    folderColor: Color,
    primary: Color,
    secondary: Color,
    terminalAccent: Color
): Pair<ImageVector, Color> {
    if (node.isDirectory) return Icons.Default.Folder to folderColor
    if (node.extension == "pdf") return Icons.Default.PictureAsPdf to Color(0xFFEF4444)
    return when (node.category) {
        FileCategory.IMAGES -> Icons.Default.Image to Color(0xFFEC4899)
        FileCategory.VIDEOS -> Icons.Default.VideoFile to Color(0xFF8B5CF6)
        FileCategory.AUDIO -> Icons.Default.AudioFile to Color(0xFF14B8A6)
        FileCategory.ARCHIVES -> Icons.Default.FolderZip to Color(0xFFF97316)
        FileCategory.APK -> Icons.Default.Android to Color(0xFF22C55E)
        FileCategory.CODE -> when (node.extension) {
            "kt", "kts" -> Icons.Default.Code to Color(0xFFA855F7)
            "js", "jsx" -> Icons.Default.Code to Color(0xFFEAB308)
            "ts", "tsx" -> Icons.Default.Code to Color(0xFF38BDF8)
            "py" -> Icons.Default.Code to Color(0xFF22C55E)
            "json", "xml", "yaml", "yml" -> Icons.Default.Code to terminalAccent
            else -> Icons.Default.Code to primary
        }
        FileCategory.DOCUMENTS -> Icons.Default.Description to secondary
        else -> Icons.Default.InsertDriveFile to Color(0xFF94A3B8)
    }
}

@Composable
fun StorageUsageRing(
    usedFraction: Float,
    usedLabel: String,
    totalLabel: String,
    modifier: Modifier = Modifier
) {
    val theme = LocalApexTheme.current
    Box(modifier = modifier.size(112.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val stroke = 11.dp.toPx()
            drawArc(
                color = theme.elevatedSurface,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(theme.primary, theme.secondary, theme.terminalAccent)),
                startAngle = -90f,
                sweepAngle = (usedFraction.coerceIn(0f, 1f) * 360f).coerceAtLeast(8f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${(usedFraction * 100).toInt()}%",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = theme.onBackground
            )
            Text(
                text = usedLabel,
                style = MaterialTheme.typography.labelSmall,
                color = theme.primary,
                maxLines = 1
            )
            Text(
                text = "/ $totalLabel",
                style = MaterialTheme.typography.labelSmall,
                color = theme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/**
 * Interactive treemap grid visualization for Storage Analyzer.
 */
@Composable
fun StorageTreemapView(
    folders: List<FolderSizeEntry>,
    onFolderClick: (FolderSizeEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        Color(0xFF00D9FF),
        Color(0xFF7C3AED),
        Color(0xFFF59E0B),
        Color(0xFF22C55E),
        Color(0xFFEC4899),
        Color(0xFF3B82F6),
        Color(0xFF14B8A6),
        Color(0xFFF97316)
    )
    if (folders.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text("No accessible files found in scope", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val topItems = folders.take(6)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val row1 = topItems.take(2)
        val row2 = topItems.drop(2).take(4)

        Row(
            modifier = Modifier.fillMaxWidth().height(92.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            row1.forEachIndexed { idx, entry ->
                val weight = entry.fractionOfParent.coerceAtLeast(0.22f)
                val accent = palette[idx % palette.size]
                TreemapTile(entry, accent, Modifier.weight(weight).fillMaxSize()) { onFolderClick(entry) }
            }
        }
        if (row2.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(76.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row2.forEachIndexed { idx, entry ->
                    val weight = entry.fractionOfParent.coerceAtLeast(0.18f)
                    val accent = palette[(idx + 2) % palette.size]
                    TreemapTile(entry, accent, Modifier.weight(weight).fillMaxSize()) { onFolderClick(entry) }
                }
            }
        }
    }
}

@Composable
private fun TreemapTile(
    entry: FolderSizeEntry,
    accent: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.22f))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Column {
                Text(
                    text = FormatUtils.formatBytes(entry.sizeBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${(entry.fractionOfParent * 100).toInt()}% • ${entry.fileCount} files",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

// --- Core Dialogs ---

@Composable
fun CreateItemDialog(
    isDirectory: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDirectory) "New Folder" else "New File") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isDirectory) "Folder name" else "File name (e.g. notes.md)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_item_input")
                )
                if (name.isNotEmpty() && !FormatUtils.isValidFileName(name)) {
                    Text(
                        "Invalid characters: / \\ : * ? \" < > |",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = FormatUtils.isValidFileName(name.trim()),
                modifier = Modifier.testTag("confirm_create_item")
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun RenameItemDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Item") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("New name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("rename_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = FormatUtils.isValidFileName(name.trim()) && name.trim() != initialName
            ) { Text("Rename") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ConflictResolutionDialog(
    conflict: PendingPasteConflict,
    onResolve: (ConflictStrategy) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(ConflictStrategy.KEEP_BOTH) }
    val first = conflict.conflicts.firstOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("File Conflict (${conflict.conflicts.size} item(s))") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (first != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(first.sourceFile.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Incoming: ${FormatUtils.formatBytes(first.sourceFile.length())} • ${FormatUtils.formatDate(first.sourceFile.lastModified())}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Existing: ${FormatUtils.formatBytes(first.existingDestFile.length())} • ${FormatUtils.formatDate(first.existingDestFile.lastModified())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                ConflictStrategy.entries.forEach { strategy ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selected = strategy }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected == strategy, onClick = { selected = strategy })
                        Spacer(Modifier.width(8.dp))
                        Text(strategy.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onResolve(selected) }) { Text("Apply to All") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun FilePropertiesDialog(
    state: FilePropertiesState,
    onDismiss: () -> Unit
) {
    val node = state.node
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Properties & Metadata") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PropRow("Name", node.name)
                PropRow("Path / URI", node.contentUri ?: node.path)
                PropRow("Provider", node.providerType.name)
                PropRow("Type", if (node.isDirectory) "Directory" else "${node.category.label} (${node.mimeType})")
                PropRow("Size", if (node.isDirectory) "${node.childCount ?: 0} items" else FormatUtils.formatBytes(node.sizeBytes))
                PropRow("Modified", FormatUtils.formatDate(node.lastModified))
                PropRow("Access", "Read: ${if (node.canRead) "Yes" else "No"} • Write: ${if (node.canWrite) "Yes" else "No"}")

                if (!node.isDirectory) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    if (state.isCalculating) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("Computing checksums & file signature...", style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.signature?.let { sig ->
                            PropRow("Signature", sig.detectedSignature)
                            PropRow("Header Hex", sig.headerHex)
                            if (sig.extensionMismatch) {
                                Text(
                                    "Warning: File extension '.${sig.declaredExtension}' differs from detected binary signature!",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        state.checksums?.let { h ->
                            PropRow("SHA-256", h.sha256, mono = true)
                            PropRow("CRC32", h.crc32, mono = true)
                            PropRow("MD5 (Legacy)", h.md5Legacy, mono = true)
                            PropRow("SHA-1 (Legacy)", h.sha1Legacy, mono = true)
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun PropRow(label: String, value: String, mono: Boolean = false) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(
            value,
            style = if (mono) MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
            else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
