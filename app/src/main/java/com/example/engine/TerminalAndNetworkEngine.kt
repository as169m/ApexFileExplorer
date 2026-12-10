package com.example.engine

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.StatFs
import com.example.core.database.OrganizationRuleEntity
import com.example.core.storage.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

// --- Terminal Interface Engine ---

data class TerminalExecutionResult(
    val newWorkingDir: String,
    val output: String,
    val clearConsole: Boolean = false
)

/**
 * Application-defined file command console operating strictly through authorized local filesystem APIs.
 * Distinct from a system shell; never executes arbitrary shell scripts or accesses restricted OS directories.
 */
class TerminalEngine(private val devTools: DeveloperToolsEngine) {

    suspend fun execute(commandLine: String, currentDirPath: String): TerminalExecutionResult =
        withContext(Dispatchers.IO) {
            val trimmed = commandLine.trim()
            if (trimmed.isEmpty()) return@withContext TerminalExecutionResult(currentDirPath, "")
            val parts = splitArgs(trimmed)
            val cmd = parts.first().lowercase(Locale.US)
            val args = parts.drop(1)
            val cwd = File(currentDirPath)

            when (cmd) {
                "clear" -> TerminalExecutionResult(currentDirPath, "", clearConsole = true)
                "help" -> TerminalExecutionResult(
                    currentDirPath,
                    """
                    Apex Console (Sandboxed File Commands — Not a System Shell)
                    ls [-a]              List directory contents
                    cd <dir>             Change directory (supports ..)
                    pwd                  Print current directory
                    tree [depth]         Print directory tree
                    mkdir <name>         Create folder
                    touch <name>         Create empty file
                    cp <src> <dst>       Copy file
                    mv <src> <dst>       Move or rename file
                    rm -f <file>         Delete file (requires -f confirmation)
                    find <pattern>       Search files by wildcard
                    du                   Directory disk usage summary
                    df                   Storage volume free space
                    cat <file>           Display text file (up to 32KB)
                    head <file> [n]      Show first n lines (default 15)
                    tail <file> [n]      Show last n lines (default 15)
                    sha256 <file>        Compute SHA-256 file checksum
                    clear                Clear console output
                    """.trimIndent()
                )
                "pwd" -> TerminalExecutionResult(currentDirPath, cwd.absolutePath)
                "ls" -> {
                    val showAll = args.contains("-a") || args.contains("-la")
                    val target = args.firstOrNull { !it.startsWith("-") }?.let { resolvePath(cwd, it) } ?: cwd
                    if (!target.exists() || !target.canRead()) {
                        TerminalExecutionResult(currentDirPath, "ls: cannot access '${target.name}': Permission denied or not found")
                    } else {
                        val items = (target.listFiles() ?: emptyArray())
                            .filter { showAll || !it.name.startsWith(".") }
                            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase(Locale.US) })
                        val lines = items.joinToString("\n") { f ->
                            val type = if (f.isDirectory) "d" else "-"
                            val perms = "${if (f.canRead()) "r" else "-"}${if (f.canWrite()) "w" else "-"}"
                            val size = if (f.isDirectory) "<DIR>".padStart(10) else FormatUtils.formatBytes(f.length()).padStart(10)
                            "$type$perms  $size  ${f.name}${if (f.isDirectory) "/" else ""}"
                        }.ifEmpty { "(empty directory)" }
                        TerminalExecutionResult(currentDirPath, lines)
                    }
                }
                "cd" -> {
                    val destArg = args.firstOrNull() ?: return@withContext TerminalExecutionResult(currentDirPath, cwd.absolutePath)
                    val target = resolvePath(cwd, destArg)
                    if (target.exists() && target.isDirectory && target.canRead()) {
                        TerminalExecutionResult(target.canonicalPath, target.canonicalPath)
                    } else {
                        TerminalExecutionResult(currentDirPath, "cd: directory unavailable: $destArg")
                    }
                }
                "tree" -> {
                    val depth = args.firstOrNull()?.toIntOrNull()?.coerceIn(1, 5) ?: 3
                    val out = devTools.generateDirectoryTree(cwd.absolutePath, maxDepth = depth, includeSizes = true)
                    TerminalExecutionResult(currentDirPath, out)
                }
                "mkdir" -> {
                    val name = args.firstOrNull() ?: return@withContext TerminalExecutionResult(currentDirPath, "usage: mkdir <folder>")
                    if (!FormatUtils.isValidFileName(name)) return@withContext TerminalExecutionResult(currentDirPath, "mkdir: invalid folder name")
                    val target = File(cwd, name)
                    val ok = target.mkdirs()
                    TerminalExecutionResult(currentDirPath, if (ok) "Created directory: ${target.name}/" else "mkdir: failed or already exists")
                }
                "touch" -> {
                    val name = args.firstOrNull() ?: return@withContext TerminalExecutionResult(currentDirPath, "usage: touch <filename>")
                    if (!FormatUtils.isValidFileName(name)) return@withContext TerminalExecutionResult(currentDirPath, "touch: invalid filename")
                    val target = File(cwd, name)
                    val ok = runCatching { if (target.exists()) target.setLastModified(System.currentTimeMillis()) else target.createNewFile() }.getOrDefault(false)
                    TerminalExecutionResult(currentDirPath, if (ok) "Updated: ${target.name}" else "touch: unable to write file")
                }
                "cp", "mv" -> {
                    if (args.size < 2) return@withContext TerminalExecutionResult(currentDirPath, "usage: $cmd <source> <destination>")
                    val src = resolvePath(cwd, args[0])
                    var dst = resolvePath(cwd, args[1])
                    if (!src.exists()) return@withContext TerminalExecutionResult(currentDirPath, "$cmd: source not found: ${args[0]}")
                    if (dst.exists() && dst.isDirectory) dst = File(dst, src.name)
                    val res = runCatching {
                        if (cmd == "cp") {
                            src.copyRecursively(dst, overwrite = false)
                            "Copied ${src.name} -> ${dst.path}"
                        } else {
                            if (src.renameTo(dst)) "Moved ${src.name} -> ${dst.path}"
                            else {
                                src.copyRecursively(dst, overwrite = false)
                                src.deleteRecursively()
                                "Moved ${src.name} -> ${dst.path}"
                            }
                        }
                    }.getOrElse { "$cmd failed: ${it.message}" }
                    TerminalExecutionResult(currentDirPath, res)
                }
                "rm" -> {
                    val force = args.contains("-f")
                    val targetArg = args.firstOrNull { !it.startsWith("-") }
                        ?: return@withContext TerminalExecutionResult(currentDirPath, "usage: rm -f <file>")
                    if (!force) {
                        return@withContext TerminalExecutionResult(
                            currentDirPath,
                            "Destructive command confirmation required: re-run as 'rm -f $targetArg'"
                        )
                    }
                    val target = resolvePath(cwd, targetArg)
                    if (!target.exists()) return@withContext TerminalExecutionResult(currentDirPath, "rm: not found: $targetArg")
                    val ok = target.deleteRecursively()
                    TerminalExecutionResult(currentDirPath, if (ok) "Deleted: ${target.name}" else "rm: failed")
                }
                "find" -> {
                    val pattern = args.firstOrNull() ?: "*"
                    val regex = Regex(
                        "^" + Regex.escape(pattern).replace("\\*", ".*").replace("\\?", ".") + "$",
                        RegexOption.IGNORE_CASE
                    )
                    val hits = cwd.walkTopDown().maxDepth(5).filter { regex.matches(it.name) }.take(60).toList()
                    val out = hits.joinToString("\n") { it.relativeTo(cwd).path }.ifEmpty { "No matches for '$pattern'" }
                    TerminalExecutionResult(currentDirPath, out)
                }
                "du" -> {
                    val children = cwd.listFiles() ?: emptyArray()
                    val rows = children.map { f ->
                        val size = if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                        f.name to size
                    }.sortedByDescending { it.second }
                    val out = rows.joinToString("\n") { (n, s) -> "${FormatUtils.formatBytes(s).padStart(10)}  $n" }
                        .ifEmpty { "0 B  (empty)" }
                    TerminalExecutionResult(currentDirPath, out)
                }
                "df" -> {
                    val stat = StatFs(cwd.absolutePath)
                    val total = stat.totalBytes
                    val free = stat.availableBytes
                    val used = (total - free).coerceAtLeast(0L)
                    val pct = if (total > 0) ((used * 100) / total) else 0
                    TerminalExecutionResult(
                        currentDirPath,
                        "Filesystem: ${cwd.absolutePath}\nTotal: ${FormatUtils.formatBytes(total)}\nUsed:  ${FormatUtils.formatBytes(used)} ($pct%)\nFree:  ${FormatUtils.formatBytes(free)}"
                    )
                }
                "cat" -> {
                    val target = args.firstOrNull()?.let { resolvePath(cwd, it) }
                        ?: return@withContext TerminalExecutionResult(currentDirPath, "usage: cat <file>")
                    if (!target.exists() || !target.isFile) return@withContext TerminalExecutionResult(currentDirPath, "cat: file not found")
                    val bytes = FileInputStream(target).use { ins ->
                        val buf = ByteArray(32 * 1024)
                        val read = ins.read(buf).coerceAtLeast(0)
                        buf.copyOf(read)
                    }
                    val suffix = if (target.length() > 32 * 1024) "\n... [truncated at 32 KB]" else ""
                    TerminalExecutionResult(currentDirPath, String(bytes, Charsets.UTF_8) + suffix)
                }
                "head", "tail" -> {
                    val target = args.firstOrNull()?.let { resolvePath(cwd, it) }
                        ?: return@withContext TerminalExecutionResult(currentDirPath, "usage: $cmd <file> [lines]")
                    val count = args.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 200) ?: 15
                    if (!target.exists() || !target.isFile) return@withContext TerminalExecutionResult(currentDirPath, "$cmd: file not found")
                    val lines = target.readLines()
                    val slice = if (cmd == "head") lines.take(count) else lines.takeLast(count)
                    TerminalExecutionResult(currentDirPath, slice.joinToString("\n"))
                }
                "sha256" -> {
                    val target = args.firstOrNull()?.let { resolvePath(cwd, it) }
                        ?: return@withContext TerminalExecutionResult(currentDirPath, "usage: sha256 <file>")
                    if (!target.exists() || !target.isFile) return@withContext TerminalExecutionResult(currentDirPath, "sha256: file not found")
                    val hashes = devTools.hashFile(target).getOrNull()
                    TerminalExecutionResult(currentDirPath, hashes?.let { "${it.sha256}  ${target.name}" } ?: "sha256: error reading file")
                }
                else -> TerminalExecutionResult(currentDirPath, "Unknown command '$cmd'. Type 'help' for supported Apex file commands.")
            }
        }

    private fun resolvePath(cwd: File, input: String): File {
        val raw = if (input.startsWith("/")) File(input) else File(cwd, input)
        return runCatching { raw.canonicalFile }.getOrDefault(raw)
    }

    private fun splitArgs(cmd: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var quote = false
        for (c in cmd) {
            when {
                c == '"' -> quote = !quote
                c.isWhitespace() && !quote -> {
                    if (sb.isNotEmpty()) {
                        out.add(sb.toString())
                        sb.clear()
                    }
                }
                else -> sb.append(c)
            }
        }
        if (sb.isNotEmpty()) out.add(sb.toString())
        return out
    }
}

// --- Local Wireless HTTP Transfer Server ---

data class WirelessServerState(
    val isRunning: Boolean = false,
    val url: String = "",
    val token: String = "",
    val sharedDirPath: String = "",
    val port: Int = 8088,
    val clientLogs: List<String> = emptyList()
)

/**
 * User-controlled local LAN HTTP transfer server.
 * Disabled by default, restricted to a single chosen folder with canonical path confinement,
 * and gated by a fresh random session token.
 */
class WirelessTransferServer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private val _state = MutableStateFlow(WirelessServerState())
    val state: StateFlow<WirelessServerState> = _state.asStateFlow()

    fun start(sharedDirectoryPath: String, requestedPort: Int = 8088) {
        if (_state.value.isRunning) return
        val dir = File(sharedDirectoryPath)
        if (!dir.exists() || !dir.isDirectory) return

        val token = ByteArray(4).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02X".format(it) }
        val ip = detectLocalIp() ?: "127.0.0.1"

        acceptJob = scope.launch {
            runCatching {
                val socket = ServerSocket(requestedPort)
                serverSocket = socket
                val url = "http://$ip:${socket.localPort}/?token=$token"
                _state.value = WirelessServerState(
                    isRunning = true,
                    url = url,
                    token = token,
                    sharedDirPath = dir.canonicalPath,
                    port = socket.localPort,
                    clientLogs = listOf("Server started on $url (LAN unencrypted HTTP — local network only)")
                )
                while (isActive && !socket.isClosed) {
                    val client = socket.accept()
                    launch { handleClient(client, dir.canonicalFile, token) }
                }
            }.onFailure { err ->
                if (_state.value.isRunning) {
                    appendLog("Server stopped: ${err.message}")
                }
                stop()
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _state.value = _state.value.copy(
            isRunning = false,
            clientLogs = (_state.value.clientLogs + "Server stopped.").takeLast(30)
        )
    }

    private fun handleClient(socket: Socket, sharedRoot: File, expectedToken: String) {
        socket.use { sock ->
            sock.soTimeout = 10_000
            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
            val out = sock.getOutputStream()
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val rawTarget = parts[1]
            val pathPart = rawTarget.substringBefore("?")
            val queryPart = rawTarget.substringAfter("?", "")
            val params = queryPart.split("&").mapNotNull {
                val idx = it.indexOf('=')
                if (idx > 0) it.substring(0, idx) to URLDecoder.decode(it.substring(idx + 1), "UTF-8") else null
            }.toMap()

            if (params["token"] != expectedToken) {
                appendLog("Rejected unauthorized client ${sock.inetAddress.hostAddress}")
                writeResponse(out, "403 Forbidden", "text/plain", "403 Forbidden: Invalid or missing Apex session token.".toByteArray())
                return
            }

            if (pathPart.startsWith("/download/")) {
                val requestedName = URLDecoder.decode(pathPart.removePrefix("/download/"), "UTF-8")
                val target = File(sharedRoot, requestedName).canonicalFile
                if (!target.path.startsWith(sharedRoot.path + File.separator) || !target.isFile) {
                    writeResponse(out, "404 Not Found", "text/plain", "File not found".toByteArray())
                    return
                }
                appendLog("Download '${target.name}' -> ${sock.inetAddress.hostAddress}")
                val header = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: application/octet-stream\r\n")
                    append("Content-Disposition: attachment; filename=\"${target.name.replace("\"", "")}\"\r\n")
                    append("Content-Length: ${target.length()}\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(header.toByteArray())
                BufferedInputStream(FileInputStream(target)).use { it.copyTo(out, 32 * 1024) }
                out.flush()
            } else {
                appendLog("Index viewed by ${sock.inetAddress.hostAddress}")
                val files = (sharedRoot.listFiles() ?: emptyArray())
                    .filter { it.isFile && !it.name.startsWith(".") }
                    .sortedBy { it.name.lowercase(Locale.US) }
                val rows = files.joinToString("") { f ->
                    val safeName = f.name.replace("<", "&lt;").replace(">", "&gt;")
                    val href = "/download/${java.net.URLEncoder.encode(f.name, "UTF-8")}?token=$expectedToken"
                    "<tr><td><a href=\"$href\">$safeName</a></td><td>${FormatUtils.formatBytes(f.length())}</td></tr>"
                }
                val html = """
                    <!doctype html><html><head><meta charset="utf-8"><title>Apex Wireless Transfer</title>
                    <style>body{background:#080C14;color:#F8FAFC;font-family:sans-serif;padding:24px;}
                    a{color:#00D9FF;text-decoration:none;}table{width:100%;border-collapse:collapse;}
                    td,th{padding:10px;border-bottom:1px solid #1E293B;text-align:left;}</style></head>
                    <body><h2>Apex Wireless Transfer</h2><p>Shared folder: ${sharedRoot.name}</p>
                    <table><tr><th>File</th><th>Size</th></tr>$rows</table></body></html>
                """.trimIndent()
                writeResponse(out, "200 OK", "text/html; charset=utf-8", html.toByteArray(Charsets.UTF_8))
            }
        }
    }

    private fun writeResponse(out: OutputStream, status: String, contentType: String, body: ByteArray) {
        val header = "HTTP/1.1 $status\r\nContent-Type: $contentType\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray())
        out.write(body)
        out.flush()
    }

    private fun appendLog(entry: String) {
        _state.value = _state.value.copy(clientLogs = (_state.value.clientLogs + entry).takeLast(30))
    }

    private fun detectLocalIp(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
    }.getOrNull()
}

// --- Smart File Organization Engine ---

data class OrganizationPreviewAction(
    val ruleName: String,
    val sourceFile: File,
    val destinationFile: File,
    val actionType: String
)

class SmartOrganizationEngine {
    suspend fun dryRun(rules: List<OrganizationRuleEntity>): List<OrganizationPreviewAction> =
        withContext(Dispatchers.IO) {
            val actions = mutableListOf<OrganizationPreviewAction>()
            for (rule in rules.filter { it.enabled }) {
                val srcDir = File(rule.sourceFolder)
                val dstDir = File(rule.destinationFolder)
                if (!srcDir.exists() || !srcDir.isDirectory) continue
                val exts = rule.extensionsCsv.split(",")
                    .map { it.trim().lowercase(Locale.US).removePrefix(".") }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val files = srcDir.listFiles()?.filter { it.isFile } ?: continue
                for (f in files) {
                    val extMatch = exts.isEmpty() || f.extension.lowercase(Locale.US) in exts
                    val sizeMatch = f.length() >= rule.minSizeBytes
                    if (extMatch && sizeMatch) {
                        actions.add(
                            OrganizationPreviewAction(
                                ruleName = rule.name,
                                sourceFile = f,
                                destinationFile = File(dstDir, f.name),
                                actionType = rule.actionType
                            )
                        )
                    }
                }
            }
            actions
        }

    suspend fun execute(actions: List<OrganizationPreviewAction>): Int = withContext(Dispatchers.IO) {
        var moved = 0
        for (action in actions) {
            action.destinationFile.parentFile?.mkdirs()
            val target = if (action.destinationFile.exists()) {
                File(action.destinationFile.parentFile, "org_${System.currentTimeMillis()}_${action.destinationFile.name}")
            } else {
                action.destinationFile
            }
            val ok = runCatching {
                if (action.actionType == "COPY") {
                    action.sourceFile.copyTo(target, overwrite = false)
                    true
                } else {
                    if (!action.sourceFile.renameTo(target)) {
                        action.sourceFile.copyTo(target, overwrite = false)
                        if (target.exists() && target.length() == action.sourceFile.length()) {
                            action.sourceFile.delete()
                        }
                    }
                    true
                }
            }.getOrDefault(false)
            if (ok) moved++
        }
        moved
    }
}

// --- Developer Workspaces & APK Inspector ---

data class DeveloperWorkspaceInfo(
    val name: String,
    val path: String,
    val projectType: String,
    val markersFound: List<String>,
    val fileCount: Int,
    val totalSizeBytes: Long,
    val heavyBuildDirs: List<String>,
    val lastModified: Long
)

data class ApkMetadataInfo(
    val fileName: String,
    val filePath: String,
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val permissions: List<String>,
    val sha256: String,
    val fileSizeBytes: Long
)

class WorkspaceAndApkEngine(private val context: Context) {

    suspend fun detectWorkspaces(rootPath: String): List<DeveloperWorkspaceInfo> = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        if (!root.exists()) return@withContext emptyList()
        val found = mutableListOf<DeveloperWorkspaceInfo>()
        val heavyNames = setOf("node_modules", ".gradle", "build", "dist", ".next", ".cache", "__pycache__", ".venv", "vendor")

        val candidates = mutableListOf<File>()
        val projectsDir = File(root, "Projects")
        if (projectsDir.exists() && projectsDir.isDirectory) {
            candidates.addAll(projectsDir.listFiles()?.filter { it.isDirectory }.orEmpty())
        }
        root.listFiles()?.filter { it.isDirectory && it.name != "Projects" }?.let { candidates.addAll(it) }

        for (dir in candidates.distinctBy { it.absolutePath }) {
            val names = dir.list()?.toSet() ?: continue
            val markers = mutableListOf<String>()
            var type: String? = null

            if ("build.gradle.kts" in names || "build.gradle" in names || "AndroidManifest.xml" in names) {
                type = "Android / Kotlin"
                markers += listOf("build.gradle.kts", "build.gradle", "settings.gradle.kts").filter { it in names }
            }
            if ("package.json" in names) {
                type = type ?: "React / Node.js"
                markers += "package.json"
            }
            if ("composer.json" in names) {
                type = type ?: "PHP Backend"
                markers += "composer.json"
            }
            if ("requirements.txt" in names || "pyproject.toml" in names) {
                type = type ?: "Python"
                markers += listOf("requirements.txt", "pyproject.toml").filter { it in names }
            }
            if ("Dockerfile" in names || "docker-compose.yml" in names) {
                type = type ?: "Docker / DevOps"
                markers += listOf("Dockerfile", "docker-compose.yml").filter { it in names }
            }
            if (".git" in names) markers += ".git"
            if ("README.md" in names) markers += "README.md"

            if (type != null) {
                var fileCount = 0
                var size = 0L
                val heavy = mutableListOf<String>()
                dir.walkTopDown().maxDepth(4).forEach { f ->
                    if (f.isDirectory && f.name in heavyNames) heavy.add(f.name)
                    if (f.isFile) {
                        fileCount++
                        size += f.length()
                    }
                }
                found.add(
                    DeveloperWorkspaceInfo(
                        name = dir.name,
                        path = dir.absolutePath,
                        projectType = type,
                        markersFound = markers.distinct(),
                        fileCount = fileCount,
                        totalSizeBytes = size,
                        heavyBuildDirs = heavy.distinct(),
                        lastModified = dir.lastModified()
                    )
                )
            }
        }
        found.sortedByDescending { it.lastModified }
    }

    suspend fun inspectApkFiles(rootPath: String): List<ApkMetadataInfo> = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        if (!root.exists()) return@withContext emptyList()
        val pm = context.packageManager
        val apks = root.walkTopDown().maxDepth(5)
            .filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }
            .take(40)
            .toList()

        apks.map { file ->
            @Suppress("DEPRECATION")
            val info = runCatching {
                pm.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.GET_PERMISSIONS
                )
            }.getOrNull()

            val sha = runCatching {
                val md = MessageDigest.getInstance("SHA-256")
                FileInputStream(file).use { ins ->
                    val b = ByteArray(32 * 1024)
                    var r: Int
                    while (ins.read(b).also { r = it } != -1) md.update(b, 0, r)
                }
                md.digest().joinToString("") { "%02x".format(it) }
            }.getOrDefault("Unavailable")

            val versionCode = if (info != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
                else @Suppress("DEPRECATION") info.versionCode.toLong()
            } else 0L

            ApkMetadataInfo(
                fileName = file.name,
                filePath = file.absolutePath,
                packageName = info?.packageName ?: "Unable to parse APK manifest",
                appLabel = info?.applicationInfo?.let {
                    it.sourceDir = file.absolutePath
                    it.publicSourceDir = file.absolutePath
                    runCatching { pm.getApplicationLabel(it).toString() }.getOrDefault(file.nameWithoutExtension)
                } ?: file.nameWithoutExtension,
                versionName = info?.versionName ?: "—",
                versionCode = versionCode,
                minSdk = info?.applicationInfo?.minSdkVersion ?: 0,
                targetSdk = info?.applicationInfo?.targetSdkVersion ?: 0,
                permissions = info?.requestedPermissions?.toList().orEmpty(),
                sha256 = sha,
                fileSizeBytes = file.length()
            )
        }
    }
}
