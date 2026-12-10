package com.example.ui.screens

import android.content.Intent
import android.os.Build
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.storage.FormatUtils
import com.example.ui.theme.ApexThemeCatalog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalApexTheme
import com.example.ui.viewmodel.ApexViewModel
import kotlinx.coroutines.launch
import java.io.File

// --- Secure Encrypted Vault Screen ---

@Composable
fun SecureVaultScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val unlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()

    val isConfigured = prefs.vaultPinHash.isNotEmpty()
    var pinInput by remember { mutableStateOf("") }
    var previewContent by remember { mutableStateOf<Pair<String, String>?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Column {
                    Text("Secure AES-256-GCM Vault", style = MaterialTheme.typography.titleMedium)
                    Text("PBKDF2-HMAC-SHA256 • Unique 96-bit Nonces", style = MaterialTheme.typography.labelSmall, color = theme.primary)
                }
            }
            if (unlocked) {
                IconButton(onClick = { viewModel.lockVault() }) {
                    Icon(Icons.Default.Lock, contentDescription = "Lock Vault", tint = theme.folderAccent)
                }
            }
        }

        if (!unlocked) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Security, contentDescription = null, tint = theme.primary, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    if (isConfigured) "Unlock Encrypted Vault" else "Create Vault Passphrase",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Files imported into Apex Vault are authenticated-encrypted locally using AES-256-GCM. Keys are never stored in plaintext.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it },
                    label = { Text(if (isConfigured) "Enter PIN / Passphrase" else "New PIN / Passphrase (min 4 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vault_pin_input")
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (isConfigured) viewModel.unlockVault(pinInput) else viewModel.setupVaultPin(pinInput)
                        pinInput = ""
                    },
                    modifier = Modifier.fillMaxWidth().testTag("vault_unlock_btn")
                ) {
                    Icon(Icons.Default.LockOpen, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isConfigured) "Unlock Vault" else "Initialize AES-256 Vault")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Quick Encrypt Sample Document", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "You can encrypt any file via the 3-dot menu in File Explorer, or test AES-256-GCM encryption on release_notes_v2.txt right now. Note: Secure physical erasure cannot be guaranteed on flash storage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.onSurfaceVariant
                            )
                            Button(onClick = {
                                val sample = File(viewModel.storageManager.workspaceRoot, "Documents/release_notes_v2.txt")
                                if (sample.exists()) viewModel.importFileIntoVault(sample.absolutePath, false)
                            }) {
                                Text("Encrypt Sample File into Vault")
                            }
                        }
                    }
                }
                if (vaultItems.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            Text("Vault is empty. Import sensitive files from Explorer.", color = theme.onSurfaceVariant)
                        }
                    }
                }
                items(vaultItems, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.originalName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Encrypted container • ${FormatUtils.formatBytes(item.originalSizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.success
                                )
                            }
                            Row {
                                IconButton(onClick = {
                                    scope.launch {
                                        val txt = viewModel.previewVaultText(item)
                                        previewContent = item.originalName to txt
                                    }
                                }) { Icon(Icons.Default.Visibility, contentDescription = "Decrypt preview", tint = theme.primary) }
                                IconButton(onClick = { viewModel.exportFromVault(item) }) {
                                    Icon(Icons.Default.Download, contentDescription = "Export decrypted", tint = theme.success)
                                }
                                IconButton(onClick = { viewModel.deleteVaultItem(item) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete from vault", tint = theme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewContent?.let { (name, text) ->
        AlertDialog(
            onDismissRequest = { previewContent = null },
            title = { Text("Decrypted Preview: $name") },
            text = { Text(text.take(2000), fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.bodySmall) },
            confirmButton = { Button(onClick = { previewContent = null }) { Text("Close") } }
        )
    }
}

// --- Network & Wireless Transfer Screen ---

@Composable
fun NetworkWirelessScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val wireless by viewModel.wirelessState.collectAsStateWithLifecycle()
    val servers by viewModel.networkServers.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var shareDir by remember { mutableStateOf(viewModel.storageManager.workspaceRoot.absolutePath) }
    var showAddServer by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                Text("Wireless & Remote Network", style = MaterialTheme.typography.titleMedium)
            }
            if (tab == 1) {
                IconButton(onClick = { showAddServer = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add server", tint = theme.primary)
                }
            }
        }
        TabRow(selectedTabIndex = tab, containerColor = theme.surface) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Wi-Fi Server") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Remote Servers") })
        }

        if (tab == 0) {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Wifi, contentDescription = null, tint = if (wireless.isRunning) theme.terminalAccent else theme.onSurfaceVariant)
                                Text(
                                    if (wireless.isRunning) "Local LAN Server Active" else "Local LAN Server Stopped (Default)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                "Shares ONLY the selected folder on your local Wi-Fi network using a random session token. Unencrypted local HTTP — use only on trusted LANs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = shareDir,
                                onValueChange = { shareDir = it },
                                label = { Text("Restricted Shared Folder") },
                                singleLine = true,
                                enabled = !wireless.isRunning,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (wireless.isRunning) {
                                Surface(color = Color(0xFF060A10), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Open in PC/Phone Browser:", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                                        Text(wireless.url, fontFamily = JetBrainsMonoFamily, color = theme.terminalAccent, style = MaterialTheme.typography.bodyMedium)
                                        Text("Session Token: ${wireless.token}", fontFamily = JetBrainsMonoFamily, color = theme.primary, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                Button(onClick = { viewModel.wirelessServer.stop() }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Stop Wireless Server")
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.wirelessServer.start(shareDir) },
                                    modifier = Modifier.fillMaxWidth().testTag("start_wifi_server_btn")
                                ) {
                                    Text("Start Token-Protected Server")
                                }
                            }
                        }
                    }
                }
                item { Text("Connection Audit Log", style = MaterialTheme.typography.titleSmall) }
                items(wireless.clientLogs) { line ->
                    Text("• $line", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Remote Protocol Profiles", style = MaterialTheme.typography.titleSmall)
                            Text("Configure SFTP, SMB3, WebDAV (TLS), FTPS, or HTTPS file endpoints. Unencrypted protocols display a security warning.", style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
                        }
                    }
                }
                if (servers.isEmpty()) {
                    item {
                        OutlinedButton(onClick = { showAddServer = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Add Remote Server Profile")
                        }
                    }
                }
                items(servers, key = { it.id }) { srv ->
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${srv.name} [${srv.protocol}]", style = MaterialTheme.typography.titleSmall)
                                Text("${srv.username}@${srv.host}:${srv.port}${srv.remotePath}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily)
                                Text(
                                    if (srv.encrypted) "Encrypted transport" else "Warning: Unencrypted protocol",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (srv.encrypted) theme.success else theme.error
                                )
                            }
                            IconButton(onClick = { viewModel.deleteNetworkServer(srv.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete server", tint = theme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddServer) {
        var name by remember { mutableStateOf("Home NAS") }
        var proto by remember { mutableStateOf("SFTP") }
        var host by remember { mutableStateOf("192.168.1.100") }
        var port by remember { mutableStateOf("22") }
        var user by remember { mutableStateOf("admin") }
        var path by remember { mutableStateOf("/") }
        AlertDialog(
            onDismissRequest = { showAddServer = false },
            title = { Text("Add Network Server") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Label") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("SFTP", "SMB3", "WEBDAV_TLS", "FTPS", "HTTP")) { p ->
                            FilterChip(selected = proto == p, onClick = {
                                proto = p
                                port = when (p) { "SFTP" -> "22"; "SMB3" -> "445"; "WEBDAV_TLS" -> "443"; "FTPS" -> "990"; else -> "80" }
                            }, label = { Text(p) })
                        }
                    }
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host / IP") }, singleLine = true)
                    OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, singleLine = true)
                    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(value = path, onValueChange = { path = it }, label = { Text("Remote Path") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveNetworkServer(name, proto, host, port.toIntOrNull() ?: 22, user, path)
                    showAddServer = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddServer = false }) { Text("Cancel") } }
        )
    }
}

// --- Developer Workspaces & APK Inspector ---

@Composable
fun WorkspacesAndApkScreen(
    viewModel: ApexViewModel,
    onOpenFolder: (String) -> Unit,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val workspaces by viewModel.workspaces.collectAsStateWithLifecycle()
    val apks by viewModel.apkList.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Workspaces & APK Inspector", style = MaterialTheme.typography.titleMedium)
        }
        TabRow(selectedTabIndex = tab, containerColor = theme.surface) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Workspaces (${workspaces.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("APKs (${apks.size})") })
        }

        if (tab == 0) {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(workspaces, key = { it.path }) { ws ->
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface), modifier = Modifier.fillMaxWidth().clickable { onOpenFolder(ws.path) }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ws.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(ws.projectType, style = MaterialTheme.typography.labelMedium, color = theme.primary)
                            }
                            Text(
                                "${ws.fileCount} files • ${FormatUtils.formatBytes(ws.totalSizeBytes)} • Markers: ${ws.markersFound.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = theme.onSurfaceVariant
                            )
                            if (ws.heavyBuildDirs.isNotEmpty()) {
                                Text("Build dirs detected: ${ws.heavyBuildDirs.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = theme.folderAccent)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onOpenFolder(ws.path) }) { Text("Open Folder") }
                                OutlinedButton(onClick = { viewModel.createWorkspaceBackup(ws.path, ws.name) }) { Text("Backup ZIP") }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (apks.isEmpty()) {
                    item {
                        Text("No .apk files found in current storage root. Place APK files in Downloads or Workspace to inspect package ID, SDK targets, permissions, and SHA-256.", color = theme.onSurfaceVariant)
                    }
                }
                items(apks, key = { it.filePath }) { apk ->
                    Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${apk.appLabel} (${apk.versionName})", style = MaterialTheme.typography.titleSmall)
                            Text("Package: ${apk.packageName}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, color = theme.primary)
                            Text("Min SDK: ${apk.minSdk} • Target SDK: ${apk.targetSdk} • Size: ${FormatUtils.formatBytes(apk.fileSizeBytes)}", style = MaterialTheme.typography.labelSmall)
                            Text("Permissions: ${apk.permissions.size} declared", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                            Text("SHA-256: ${apk.sha256.take(32)}…", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily)
                        }
                    }
                }
            }
        }
    }
}

// --- Smart Organization, Backup & Activity History ---

@Composable
fun SmartOrgBackupHistoryScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val theme = LocalApexTheme.current
    val rules by viewModel.organizationRules.collectAsStateWithLifecycle()
    val preview by viewModel.orgPreview.collectAsStateWithLifecycle()
    val history by viewModel.activityHistory.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Automation, Backup & History", style = MaterialTheme.typography.titleMedium)
        }
        TabRow(selectedTabIndex = tab, containerColor = theme.surface) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Auto-Org") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Backup") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("History") })
        }

        when (tab) {
            0 -> {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.runOrganizationDryRun() }) { Text("Dry-Run Rules") }
                            if (preview.isNotEmpty()) {
                                OutlinedButton(onClick = { viewModel.executeOrganizationPreview() }) { Text("Execute (${preview.size})") }
                            }
                        }
                    }
                    items(rules, key = { it.id }) { rule ->
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(rule.name, style = MaterialTheme.typography.titleSmall)
                                Text("Extensions: ${rule.extensionsCsv} • Action: ${rule.actionType}", style = MaterialTheme.typography.labelSmall, color = theme.primary)
                                Text("${rule.sourceFolder.substringAfterLast('/')} → ${rule.destinationFolder.substringAfterLast('/')}", style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                            }
                        }
                    }
                    if (preview.isNotEmpty()) {
                        item { Text("Dry-Run Preview", style = MaterialTheme.typography.titleSmall, color = theme.terminalAccent) }
                        items(preview) { act ->
                            Text("• [${act.actionType}] ${act.sourceFile.name} → ${act.destinationFile.parentFile?.name}/", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            1 -> {
                val ws = viewModel.storageManager.workspaceRoot
                val existingBackups = remember(history) {
                    viewModel.storageManager.backupRoot.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty()
                }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Timestamped Archive Backups", style = MaterialTheme.typography.titleSmall)
                                Text("Create verified ZIP snapshots into Backups/ without overwriting previous backups.", style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { viewModel.createWorkspaceBackup(File(ws, "Documents").absolutePath, "Documents") }) {
                                        Icon(Icons.Default.Backup, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Backup Documents")
                                    }
                                    OutlinedButton(onClick = { viewModel.createWorkspaceBackup(File(ws, "Projects").absolutePath, "Projects") }) {
                                        Text("Backup Projects")
                                    }
                                }
                            }
                        }
                    }
                    items(existingBackups, key = { it.absolutePath }) { b ->
                        Surface(color = theme.surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(b.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(FormatUtils.formatBytes(b.length()), style = MaterialTheme.typography.labelSmall, color = theme.primary)
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (history.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { viewModel.clearActivityHistory() }) { Text("Clear History", color = theme.error) }
                            }
                        }
                    }
                    if (history.isEmpty()) {
                        item { Text("No file operations recorded yet.", color = theme.onSurfaceVariant) }
                    }
                    items(history, key = { it.id }) { h ->
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(h.operationType, style = MaterialTheme.typography.labelLarge, color = theme.primary)
                                    Text(FormatUtils.formatDate(h.timestamp), style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                                }
                                Text(h.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- 20-Theme Studio, Wallpaper Studio, Permissions Matrix & Diagnostics ---

@Composable
fun SettingsStudioScreen(
    viewModel: ApexViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalApexTheme.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val safFolders by viewModel.authorizedFolders.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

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

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(theme.surface).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Theme Studio & Diagnostics", style = MaterialTheme.typography.titleMedium)
        }
        TabRow(selectedTabIndex = tab, containerColor = theme.surface) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("20 Themes") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Wallpaper") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Diagnostics") })
        }

        when (tab) {
            0 -> {
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ApexThemeCatalog.allThemes, key = { it.id }) { preset ->
                        val active = prefs.activeThemeId == preset.id
                        Surface(
                            color = preset.surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) preset.primary else preset.onSurfaceVariant.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { viewModel.setTheme(preset.id) }
                                .testTag("theme_${preset.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.size(22.dp).clip(CircleShape).background(preset.primary))
                                    Box(Modifier.size(16.dp).clip(CircleShape).background(preset.secondary))
                                    Column {
                                        Text(preset.name, color = preset.onBackground, style = MaterialTheme.typography.titleSmall)
                                        Text(preset.category, color = preset.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (active) Text("ACTIVE", color = preset.primary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
            1 -> {
                val styles = listOf("CIRCUIT_GRID", "RADIAL_GLOW", "MATRIX_RAIN", "TERMINAL_SCAN", "NONE")
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Background Canvas Pattern", style = MaterialTheme.typography.titleSmall)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(styles) { st ->
                                        FilterChip(
                                            selected = prefs.wallpaperStyle == st,
                                            onClick = { viewModel.setWallpaper(st, prefs.wallpaperOpacity) },
                                            label = { Text(st.replace("_", " ")) }
                                        )
                                    }
                                }
                                Text("Overlay Intensity: ${(prefs.wallpaperOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = prefs.wallpaperOpacity,
                                    onValueChange = { viewModel.setWallpaper(prefs.wallpaperStyle, it) },
                                    valueRange = 0f..0.65f
                                )
                            }
                        }
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SettingToggleRow("Show Hidden Files", "Display files starting with '.'", prefs.showHiddenFiles) { viewModel.setShowHiddenFiles(it) }
                                SettingToggleRow("Recycle Bin", "Stage deletions for ${prefs.recycleBinRetentionDays} days", prefs.recycleBinEnabled) { viewModel.setRecycleBinEnabled(it) }
                                SettingToggleRow("Compact List Density", "Tighter rows for power browsing", prefs.compactDensity) { viewModel.setCompactDensity(it) }
                                SettingToggleRow("Private Browsing", "Pause recents & operation history", prefs.privateBrowsingMode) { viewModel.setPrivateBrowsing(it) }
                            }
                        }
                    }
                }
            }
            else -> {
                val hasAllFiles = viewModel.storageManager.hasAllFilesAccess()
                val matrix = remember { viewModel.storageManager.getAndroidStorageMatrix() }
                LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("System Diagnostics", style = MaterialTheme.typography.titleSmall, color = theme.primary)
                                Text("Android OS: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", style = MaterialTheme.typography.bodySmall)
                                Text("Storage Mode: ${if (hasAllFiles) "Full Device + SAF" else "Scoped Workspace + SAF"}", style = MaterialTheme.typography.bodySmall)
                                Text("Authorized SAF Trees: ${safFolders.size}", style = MaterialTheme.typography.bodySmall)
                                Text("Database: Room SQLite v1 • Offline-First", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        runCatching { context.startActivity(viewModel.storageManager.createAllFilesAccessIntent()) }
                                    }) { Text("All Files Permission") }
                                    OutlinedButton(onClick = { safLauncher.launch(null) }) { Text("Add SAF Folder") }
                                }
                            }
                        }
                    }
                    item { Text("Android Storage Capability Matrix", style = MaterialTheme.typography.titleSmall) }
                    items(matrix) { row ->
                        Card(colors = CardDefaults.cardColors(containerColor = theme.surface)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${row.androidVersion} (${row.apiRange})", style = MaterialTheme.typography.titleSmall, color = theme.primary)
                                Text(row.primaryAccess, style = MaterialTheme.typography.bodySmall)
                                Text(row.notes, style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
