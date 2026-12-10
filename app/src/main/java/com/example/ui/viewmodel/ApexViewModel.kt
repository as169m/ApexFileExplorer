package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.database.ApexDatabase
import com.example.core.database.AppPreferences
import com.example.core.database.AppPreferencesStore
import com.example.core.database.AuthorizedFolderEntity
import com.example.core.database.ExplorerTabEntity
import com.example.core.database.FavoriteEntity
import com.example.core.database.FileActivityEntity
import com.example.core.database.FileTagEntity
import com.example.core.database.FileTagMappingEntity
import com.example.core.database.NetworkServerEntity
import com.example.core.database.OrganizationRuleEntity
import com.example.core.database.RecentFileEntity
import com.example.core.database.RecycleBinEntity
import com.example.core.database.SavedSearchEntity
import com.example.core.database.VaultItemEntity
import com.example.core.storage.ConflictStrategy
import com.example.core.storage.FileCategory
import com.example.core.storage.FileNode
import com.example.core.storage.FileProviderType
import com.example.core.storage.FormatUtils
import com.example.core.storage.LocalFileSystemProvider
import com.example.core.storage.SafFileSystemProvider
import com.example.core.storage.SortDirection
import com.example.core.storage.SortOption
import com.example.core.storage.StorageAccessManager
import com.example.core.storage.StorageVolumeInfo
import com.example.core.storage.ViewMode
import com.example.engine.ApkMetadataInfo
import com.example.engine.ArchiveEngine
import com.example.engine.ArchiveEntryInfo
import com.example.engine.ArchiveIntegrityReport
import com.example.engine.BatchRenameConfig
import com.example.engine.BatchRenameEngine
import com.example.engine.BatchRenamePreviewItem
import com.example.engine.ClipboardEntry
import com.example.engine.ClipboardMode
import com.example.engine.ConflictCandidate
import com.example.engine.DeveloperToolsEngine
import com.example.engine.DeveloperWorkspaceInfo
import com.example.engine.DuplicateFinderEngine
import com.example.engine.DuplicateGroup
import com.example.engine.FileChecksums
import com.example.engine.FileClipboardManager
import com.example.engine.FileCompareEngine
import com.example.engine.FileOperationManager
import com.example.engine.FileSearchEngine
import com.example.engine.OrganizationPreviewAction
import com.example.engine.SearchFilter
import com.example.engine.SecureVaultEngine
import com.example.engine.SignatureInspection
import com.example.engine.SmartOrganizationEngine
import com.example.engine.StorageAnalysisReport
import com.example.engine.StorageAnalyzerEngine
import com.example.engine.SyncMode
import com.example.engine.SyncPlanItem
import com.example.engine.TerminalEngine
import com.example.engine.TransferJob
import com.example.engine.WirelessServerState
import com.example.engine.WirelessTransferServer
import com.example.engine.WorkspaceAndApkEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class ExplorerTabState(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val currentPath: String,
    val providerType: FileProviderType = FileProviderType.LOCAL,
    val isPinned: Boolean = false,
    val backStack: List<String> = emptyList(),
    val forwardStack: List<String> = emptyList(),
    val files: List<FileNode> = emptyList(),
    val selectedPaths: Set<String> = emptySet(),
    val sortOption: SortOption = SortOption.NATURAL,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    val viewMode: ViewMode = ViewMode.DETAILED_LIST,
    val isLoading: Boolean = false,
    val error: String? = null
)

data class PendingPasteConflict(
    val sourcePaths: List<String>,
    val destinationPath: String,
    val isMove: Boolean,
    val conflicts: List<ConflictCandidate>
)

data class FilePropertiesState(
    val node: FileNode,
    val checksums: FileChecksums? = null,
    val signature: SignatureInspection? = null,
    val isCalculating: Boolean = false
)

data class TerminalEntry(
    val prompt: String,
    val command: String,
    val output: String
)

class ApexViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ApexDatabase.getInstance(application)
    val dao = database.apexDao()
    val preferencesStore = AppPreferencesStore(application)
    val storageManager = StorageAccessManager(application)
    val localProvider = LocalFileSystemProvider()
    val safProvider = SafFileSystemProvider(application)
    val clipboardManager = FileClipboardManager()
    val fileOperationManager = FileOperationManager(dao, storageManager.trashRoot)
    val searchEngine = FileSearchEngine(localProvider)
    val storageAnalyzer = StorageAnalyzerEngine(localProvider)
    val duplicateFinder = DuplicateFinderEngine(localProvider)
    val archiveEngine = ArchiveEngine()
    val vaultEngine = SecureVaultEngine(storageManager.vaultRoot, dao)
    val batchRenameEngine = BatchRenameEngine()
    val devToolsEngine = DeveloperToolsEngine()
    val compareEngine = FileCompareEngine()
    val terminalEngine = TerminalEngine(devToolsEngine)
    val wirelessServer = WirelessTransferServer()
    val organizationEngine = SmartOrganizationEngine()
    val workspaceAndApkEngine = WorkspaceAndApkEngine(application)

    // Persisted flows
    val preferences: StateFlow<AppPreferences> = preferencesStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())
    val favorites: StateFlow<List<FavoriteEntity>> = dao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tags: StateFlow<List<FileTagEntity>> = dao.observeTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tagMappings: StateFlow<List<FileTagMappingEntity>> = dao.observeTagMappings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recentFiles: StateFlow<List<RecentFileEntity>> = dao.observeRecentFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recycleBinItems: StateFlow<List<RecycleBinEntity>> = dao.observeRecycleBin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activityHistory: StateFlow<List<FileActivityEntity>> = dao.observeActivityHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val savedSearches: StateFlow<List<SavedSearchEntity>> = dao.observeSavedSearches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val networkServers: StateFlow<List<NetworkServerEntity>> = dao.observeNetworkServers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val organizationRules: StateFlow<List<OrganizationRuleEntity>> = dao.observeOrganizationRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val vaultItems: StateFlow<List<VaultItemEntity>> = dao.observeVaultItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val authorizedFolders: StateFlow<List<AuthorizedFolderEntity>> = dao.observeAuthorizedFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clipboardEntries: StateFlow<List<ClipboardEntry>> = clipboardManager.entries
    val activeTransfers: StateFlow<List<TransferJob>> = fileOperationManager.activeJobs
    val wirelessState: StateFlow<WirelessServerState> = wirelessServer.state

    // Volumes & Toast messages
    private val _volumes = MutableStateFlow<List<StorageVolumeInfo>>(emptyList())
    val volumes: StateFlow<List<StorageVolumeInfo>> = _volumes.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Multi-Tab + Dual-Pane Explorer
    private val _tabs = MutableStateFlow<List<ExplorerTabState>>(emptyList())
    val tabs: StateFlow<List<ExplorerTabState>> = _tabs.asStateFlow()

    private val _activeTabIndex = MutableStateFlow(0)
    val activeTabIndex: StateFlow<Int> = _activeTabIndex.asStateFlow()

    private val _closedTabHistory = MutableStateFlow<List<ExplorerTabState>>(emptyList())

    private val _dualPaneEnabled = MutableStateFlow(false)
    val dualPaneEnabled: StateFlow<Boolean> = _dualPaneEnabled.asStateFlow()

    private val _dualPaneHorizontal = MutableStateFlow(false) // false = stacked top/bottom on phones, true = side-by-side
    val dualPaneHorizontal: StateFlow<Boolean> = _dualPaneHorizontal.asStateFlow()

    private val _secondaryPane = MutableStateFlow(
        ExplorerTabState(title = "Documents", currentPath = storageManager.workspaceRoot.absolutePath)
    )
    val secondaryPane: StateFlow<ExplorerTabState> = _secondaryPane.asStateFlow()

    private val _pendingConflict = MutableStateFlow<PendingPasteConflict?>(null)
    val pendingConflict: StateFlow<PendingPasteConflict?> = _pendingConflict.asStateFlow()

    private val _fileProperties = MutableStateFlow<FilePropertiesState?>(null)
    val fileProperties: StateFlow<FilePropertiesState?> = _fileProperties.asStateFlow()

    // Search State
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    private val _searchResults = MutableStateFlow<List<FileNode>>(emptyList())
    val searchResults: StateFlow<List<FileNode>> = _searchResults.asStateFlow()
    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    // Storage Analyzer & Duplicates
    private val _storageReport = MutableStateFlow<StorageAnalysisReport?>(null)
    val storageReport: StateFlow<StorageAnalysisReport?> = _storageReport.asStateFlow()
    private val _isAnalyzingStorage = MutableStateFlow(false)
    val isAnalyzingStorage: StateFlow<Boolean> = _isAnalyzingStorage.asStateFlow()
    private val _duplicateGroups = MutableStateFlow<List<DuplicateGroup>>(emptyList())
    val duplicateGroups: StateFlow<List<DuplicateGroup>> = _duplicateGroups.asStateFlow()
    private val _isScanningDuplicates = MutableStateFlow(false)
    val isScanningDuplicates: StateFlow<Boolean> = _isScanningDuplicates.asStateFlow()

    // Archive Explorer
    private val _activeArchivePath = MutableStateFlow<String?>(null)
    val activeArchivePath: StateFlow<String?> = _activeArchivePath.asStateFlow()
    private val _archiveEntries = MutableStateFlow<List<ArchiveEntryInfo>>(emptyList())
    val archiveEntries: StateFlow<List<ArchiveEntryInfo>> = _archiveEntries.asStateFlow()
    private val _archiveIntegrity = MutableStateFlow<ArchiveIntegrityReport?>(null)
    val archiveIntegrity: StateFlow<ArchiveIntegrityReport?> = _archiveIntegrity.asStateFlow()

    // Secure Vault Session (passphrase held strictly in memory while unlocked)
    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()
    private var activeVaultPassphrase: String? = null

    // Terminal State
    private val _terminalDir = MutableStateFlow(storageManager.workspaceRoot.absolutePath)
    val terminalDir: StateFlow<String> = _terminalDir.asStateFlow()
    private val _terminalLogs = MutableStateFlow(
        listOf(
            TerminalEntry(
                prompt = "apex",
                command = "welcome",
                output = "Apex Sandboxed File Console ready. Type 'help' for supported commands."
            )
        )
    )
    val terminalLogs: StateFlow<List<TerminalEntry>> = _terminalLogs.asStateFlow()

    // Workspaces & APKs
    private val _workspaces = MutableStateFlow<List<DeveloperWorkspaceInfo>>(emptyList())
    val workspaces: StateFlow<List<DeveloperWorkspaceInfo>> = _workspaces.asStateFlow()
    private val _apkList = MutableStateFlow<List<ApkMetadataInfo>>(emptyList())
    val apkList: StateFlow<List<ApkMetadataInfo>> = _apkList.asStateFlow()

    // Smart Organization & Sync previews
    private val _orgPreview = MutableStateFlow<List<OrganizationPreviewAction>>(emptyList())
    val orgPreview: StateFlow<List<OrganizationPreviewAction>> = _orgPreview.asStateFlow()
    private val _syncPlan = MutableStateFlow<List<SyncPlanItem>>(emptyList())
    val syncPlan: StateFlow<List<SyncPlanItem>> = _syncPlan.asStateFlow()

    // Active Viewer / Editor File Paths
    private val _activeViewerPath = MutableStateFlow<String?>(null)
    val activeViewerPath: StateFlow<String?> = _activeViewerPath.asStateFlow()

    private val _batchRenameTargets = MutableStateFlow<List<FileNode>>(emptyList())
    val batchRenameTargets: StateFlow<List<FileNode>> = _batchRenameTargets.asStateFlow()

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                storageManager.ensureWorkspaceBootstrapped()
                seedDefaultsIfNeeded()
                fileOperationManager.purgeExpiredRecycleItems()
            }
            refreshVolumes()
            restoreOrInitTabs()
            refreshSecondaryPane(File(storageManager.workspaceRoot, "Documents").absolutePath)
            runStorageAnalysis(storageManager.workspaceRoot.absolutePath)
            refreshWorkspacesAndApks()
        }
    }

    private suspend fun seedDefaultsIfNeeded() {
        val existingTags = dao.observeTags().first()
        if (existingTags.isEmpty()) {
            listOf(
                FileTagEntity(name = "Important", colorHex = 0xFFEF4444),
                FileTagEntity(name = "Work", colorHex = 0xFF00D9FF),
                FileTagEntity(name = "Source Code", colorHex = 0xFF7C3AED),
                FileTagEntity(name = "Backup", colorHex = 0xFF22C55E),
                FileTagEntity(name = "Invoice", colorHex = 0xFFF59E0B)
            ).forEach { dao.insertTag(it) }
        }
        val existingRules = dao.observeOrganizationRules().first()
        if (existingRules.isEmpty()) {
            val ws = storageManager.workspaceRoot.absolutePath
            dao.upsertOrganizationRule(
                OrganizationRuleEntity(
                    name = "Sort PDFs & Logs from Downloads",
                    sourceFolder = "$ws/Downloads",
                    destinationFolder = "$ws/Documents",
                    extensionsCsv = "pdf,log",
                    actionType = "MOVE",
                    enabled = true
                )
            )
            dao.upsertOrganizationRule(
                OrganizationRuleEntity(
                    name = "Archive ZIPs to Archives",
                    sourceFolder = "$ws/Downloads",
                    destinationFolder = "$ws/Archives",
                    extensionsCsv = "zip,gz,tar",
                    actionType = "MOVE",
                    enabled = true
                )
            )
        }
    }

    fun showMessage(msg: String) {
        _statusBanner.value = msg
    }

    fun dismissMessage() {
        _statusBanner.value = null
    }

    fun refreshVolumes() {
        viewModelScope.launch {
            val safs = authorizedFolders.value
            _volumes.value = storageManager.getStorageVolumes(safs)
        }
    }

    fun addAuthorizedSafTree(uri: Uri) {
        viewModelScope.launch {
            val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrDefault("Authorized Folder")
            val label = docId.substringAfterLast(':').ifBlank { docId }
            dao.insertAuthorizedFolder(AuthorizedFolderEntity(uriString = uri.toString(), displayName = label))
            refreshVolumes()
            openPathInActiveTab(uri.toString(), FileProviderType.SAF)
            showMessage("Authorized folder '$label' added via SAF")
        }
    }

    fun removeAuthorizedSafTree(uriString: String) {
        viewModelScope.launch {
            dao.deleteAuthorizedFolder(uriString)
            refreshVolumes()
            showMessage("Removed SAF folder authorization")
        }
    }

    // --- Multi-Tab & Dual-Pane Navigation ---

    private suspend fun restoreOrInitTabs() {
        val saved = dao.getSavedTabs()
        val defaultRoot = storageManager.workspaceRoot.absolutePath
        val initialTabs = if (saved.isNotEmpty()) {
            saved.map { e ->
                val pType = runCatching { FileProviderType.valueOf(e.providerType) }.getOrDefault(FileProviderType.LOCAL)
                val validPath = if (pType == FileProviderType.LOCAL && !File(e.path).exists()) defaultRoot else e.path
                ExplorerTabState(id = e.tabId, title = e.title, currentPath = validPath, providerType = pType, isPinned = e.isPinned)
            }
        } else {
            listOf(
                ExplorerTabState(title = "Workspace", currentPath = defaultRoot),
                ExplorerTabState(title = "Projects", currentPath = File(defaultRoot, "Projects").absolutePath)
            )
        }
        _tabs.value = initialTabs
        _activeTabIndex.value = 0
        loadTabDirectory(0)
    }

    private fun persistTabs() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearTabs()
            val entities = _tabs.value.mapIndexed { idx, tab ->
                ExplorerTabEntity(
                    tabId = tab.id,
                    title = tab.title,
                    path = tab.currentPath,
                    providerType = tab.providerType.name,
                    isPinned = tab.isPinned,
                    sortOrder = idx
                )
            }
            dao.upsertTabs(entities)
        }
    }

    fun selectTab(index: Int) {
        if (index in _tabs.value.indices) {
            _activeTabIndex.value = index
            if (_tabs.value[index].files.isEmpty()) loadTabDirectory(index)
        }
    }

    fun addNewTab(path: String = storageManager.workspaceRoot.absolutePath, providerType: FileProviderType = FileProviderType.LOCAL) {
        val title = if (providerType == FileProviderType.SAF) "SAF Folder" else File(path).name.ifEmpty { "Root" }
        val newTab = ExplorerTabState(title = title, currentPath = path, providerType = providerType)
        _tabs.update { it + newTab }
        val newIndex = _tabs.value.lastIndex
        _activeTabIndex.value = newIndex
        loadTabDirectory(newIndex)
        persistTabs()
    }

    fun duplicateActiveTab() {
        val current = _tabs.value.getOrNull(_activeTabIndex.value) ?: return
        addNewTab(current.currentPath, current.providerType)
    }

    fun togglePinTab(index: Int) {
        _tabs.update { list ->
            list.mapIndexed { i, t -> if (i == index) t.copy(isPinned = !t.isPinned) else t }
        }
        persistTabs()
    }

    fun closeTab(index: Int) {
        val list = _tabs.value
        if (list.size <= 1 || index !in list.indices) return
        val target = list[index]
        if (target.isPinned) {
            showMessage("Unpin tab before closing")
            return
        }
        _closedTabHistory.update { (listOf(target) + it).take(10) }
        val updated = list.toMutableList().apply { removeAt(index) }
        _tabs.value = updated
        _activeTabIndex.value = _activeTabIndex.value.coerceAtMost(updated.lastIndex)
        loadTabDirectory(_activeTabIndex.value)
        persistTabs()
    }

    fun restoreClosedTab() {
        val last = _closedTabHistory.value.firstOrNull() ?: return
        _closedTabHistory.update { it.drop(1) }
        _tabs.update { it + last.copy(id = UUID.randomUUID().toString()) }
        _activeTabIndex.value = _tabs.value.lastIndex
        loadTabDirectory(_activeTabIndex.value)
        persistTabs()
    }

    fun openPathInActiveTab(path: String, providerType: FileProviderType = FileProviderType.LOCAL, pushHistory: Boolean = true) {
        val idx = _activeTabIndex.value
        val curr = _tabs.value.getOrNull(idx) ?: return
        val newTitle = if (providerType == FileProviderType.SAF) "SAF Folder" else File(path).name.ifEmpty { "/" }
        val updatedTab = curr.copy(
            title = newTitle,
            currentPath = path,
            providerType = providerType,
            backStack = if (pushHistory && curr.currentPath != path) curr.backStack + curr.currentPath else curr.backStack,
            forwardStack = if (pushHistory) emptyList() else curr.forwardStack,
            selectedPaths = emptySet()
        )
        _tabs.update { it.mapIndexed { i, t -> if (i == idx) updatedTab else t } }
        loadTabDirectory(idx)
        persistTabs()
    }

    fun navigateUpInActiveTab() {
        val tab = _tabs.value.getOrNull(_activeTabIndex.value) ?: return
        if (tab.providerType != FileProviderType.LOCAL) return
        val parent = File(tab.currentPath).parentFile ?: return
        if (parent.canRead()) {
            openPathInActiveTab(parent.absolutePath)
        } else {
            showMessage("Parent directory is restricted by Android scoped storage")
        }
    }

    fun navigateBackInActiveTab() {
        val idx = _activeTabIndex.value
        val tab = _tabs.value.getOrNull(idx) ?: return
        val prev = tab.backStack.lastOrNull() ?: return
        val updated = tab.copy(
            currentPath = prev,
            title = File(prev).name.ifEmpty { "/" },
            backStack = tab.backStack.dropLast(1),
            forwardStack = tab.forwardStack + tab.currentPath,
            selectedPaths = emptySet()
        )
        _tabs.update { it.mapIndexed { i, t -> if (i == idx) updated else t } }
        loadTabDirectory(idx)
    }

    fun navigateForwardInActiveTab() {
        val idx = _activeTabIndex.value
        val tab = _tabs.value.getOrNull(idx) ?: return
        val next = tab.forwardStack.lastOrNull() ?: return
        val updated = tab.copy(
            currentPath = next,
            title = File(next).name.ifEmpty { "/" },
            backStack = tab.backStack + tab.currentPath,
            forwardStack = tab.forwardStack.dropLast(1),
            selectedPaths = emptySet()
        )
        _tabs.update { it.mapIndexed { i, t -> if (i == idx) updated else t } }
        loadTabDirectory(idx)
    }

    fun loadTabDirectory(tabIndex: Int = _activeTabIndex.value) {
        val tab = _tabs.value.getOrNull(tabIndex) ?: return
        viewModelScope.launch {
            _tabs.update { list -> list.mapIndexed { i, t -> if (i == tabIndex) t.copy(isLoading = true, error = null) else t } }
            val prefs = preferences.value
            val result = withContext(Dispatchers.IO) {
                when (tab.providerType) {
                    FileProviderType.SAF -> safProvider.listChildren(tab.currentPath, prefs.showHiddenFiles)
                    else -> localProvider.listChildren(tab.currentPath, prefs.showHiddenFiles)
                }
            }
            _tabs.update { list ->
                list.mapIndexed { i, t ->
                    if (i != tabIndex) t
                    else result.fold(
                        onSuccess = { items ->
                            val sorted = localProvider.sortNodes(items, t.sortOption, t.sortDirection, prefs.foldersFirst)
                            t.copy(files = sorted, isLoading = false, error = null)
                        },
                        onFailure = { err ->
                            t.copy(isLoading = false, error = err.message ?: "Unable to read directory")
                        }
                    )
                }
            }
        }
    }

    fun updateActiveTabSort(option: SortOption, direction: SortDirection) {
        val idx = _activeTabIndex.value
        _tabs.update { list ->
            list.mapIndexed { i, t -> if (i == idx) t.copy(sortOption = option, sortDirection = direction) else t }
        }
        loadTabDirectory(idx)
    }

    fun updateActiveTabViewMode(mode: ViewMode) {
        val idx = _activeTabIndex.value
        _tabs.update { list -> list.mapIndexed { i, t -> if (i == idx) t.copy(viewMode = mode) else t } }
    }

    fun toggleSelectFile(path: String) {
        val idx = _activeTabIndex.value
        _tabs.update { list ->
            list.mapIndexed { i, t ->
                if (i != idx) t else {
                    val next = if (path in t.selectedPaths) t.selectedPaths - path else t.selectedPaths + path
                    t.copy(selectedPaths = next)
                }
            }
        }
    }

    fun selectAllInActiveTab() {
        val idx = _activeTabIndex.value
        _tabs.update { list ->
            list.mapIndexed { i, t -> if (i == idx) t.copy(selectedPaths = t.files.map { it.path }.toSet()) else t }
        }
    }

    fun invertSelectionInActiveTab() {
        val idx = _activeTabIndex.value
        _tabs.update { list ->
            list.mapIndexed { i, t ->
                if (i == idx) {
                    val all = t.files.map { it.path }.toSet()
                    t.copy(selectedPaths = all - t.selectedPaths)
                } else t
            }
        }
    }

    fun clearSelectionInActiveTab() {
        val idx = _activeTabIndex.value
        _tabs.update { list -> list.mapIndexed { i, t -> if (i == idx) t.copy(selectedPaths = emptySet()) else t } }
    }

    // --- Dual-Pane Controls ---

    fun toggleDualPane() {
        _dualPaneEnabled.update { !it }
    }

    fun toggleDualPaneOrientation() {
        _dualPaneHorizontal.update { !it }
    }

    fun swapPanes() {
        val idx = _activeTabIndex.value
        val primary = _tabs.value.getOrNull(idx) ?: return
        val secondary = _secondaryPane.value
        _tabs.update { list -> list.mapIndexed { i, t -> if (i == idx) secondary.copy(id = primary.id) else t } }
        _secondaryPane.value = primary
    }

    fun refreshSecondaryPane(path: String = _secondaryPane.value.currentPath) {
        viewModelScope.launch {
            val prefs = preferences.value
            val result = withContext(Dispatchers.IO) { localProvider.listChildren(path, prefs.showHiddenFiles) }
            _secondaryPane.update { pane ->
                result.fold(
                    onSuccess = { items ->
                        pane.copy(
                            title = File(path).name.ifEmpty { "/" },
                            currentPath = path,
                            files = localProvider.sortNodes(items, pane.sortOption, pane.sortDirection, prefs.foldersFirst),
                            selectedPaths = emptySet(),
                            error = null
                        )
                    },
                    onFailure = { pane.copy(error = it.message) }
                )
            }
        }
    }

    fun toggleSelectSecondary(path: String) {
        _secondaryPane.update { pane ->
            val next = if (path in pane.selectedPaths) pane.selectedPaths - path else pane.selectedPaths + path
            pane.copy(selectedPaths = next)
        }
    }

    fun transferBetweenPanes(fromPrimaryToSecondary: Boolean, isMove: Boolean) {
        val primary = _tabs.value.getOrNull(_activeTabIndex.value) ?: return
        val secondary = _secondaryPane.value
        val sources = if (fromPrimaryToSecondary) primary.selectedPaths.toList() else secondary.selectedPaths.toList()
        val dest = if (fromPrimaryToSecondary) secondary.currentPath else primary.currentPath
        if (sources.isEmpty()) {
            showMessage("Select files first to transfer between panels")
            return
        }
        initiateCopyOrMove(sources, dest, isMove)
    }

    // --- Core File Operations ---

    fun createNewItem(name: String, isDirectory: Boolean) {
        val tab = _tabs.value.getOrNull(_activeTabIndex.value) ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                if (tab.providerType == FileProviderType.SAF) {
                    if (isDirectory) safProvider.createDirectory(tab.currentPath, name)
                    else safProvider.createFile(tab.currentPath, name)
                } else {
                    if (isDirectory) localProvider.createDirectory(tab.currentPath, name)
                    else localProvider.createFile(tab.currentPath, name)
                }
            }
            res.onSuccess {
                loadTabDirectory()
                showMessage("Created ${if (isDirectory) "folder" else "file"} '$name'")
            }.onFailure {
                showMessage(it.message ?: "Creation failed")
            }
        }
    }

    fun renameItem(node: FileNode, newName: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                if (node.providerType == FileProviderType.SAF) safProvider.rename(node.path, newName)
                else localProvider.rename(node.path, newName)
            }
            res.onSuccess {
                loadTabDirectory()
                showMessage("Renamed to '$newName'")
            }.onFailure {
                showMessage(it.message ?: "Rename failed")
            }
        }
    }

    fun copySelectionToClipboard(mode: ClipboardMode) {
        val tab = _tabs.value.getOrNull(_activeTabIndex.value) ?: return
        val selectedNodes = tab.files.filter { it.path in tab.selectedPaths }
        if (selectedNodes.isEmpty()) return
        clipboardManager.setItems(selectedNodes, mode)
        clearSelectionInActiveTab()
        showMessage("${selectedNodes.size} item(s) added to clipboard (${mode.name})")
    }

    fun pasteClipboardIntoActiveTab() {
        val tab = _tabs.value.getOrNull(_activeTabIndex.value) ?: return
        val entries = clipboardEntries.value
        if (entries.isEmpty()) {
            showMessage("Clipboard is empty")
            return
        }
        val isMove = entries.first().mode == ClipboardMode.CUT
        val sources = entries.map { it.node.path }
        initiateCopyOrMove(sources, tab.currentPath, isMove, clearClipboardAfter = isMove)
    }

    fun initiateCopyOrMove(
        sourcePaths: List<String>,
        destinationPath: String,
        isMove: Boolean,
        clearClipboardAfter: Boolean = false
    ) {
        val conflicts = fileOperationManager.detectConflicts(sourcePaths, File(destinationPath))
        if (conflicts.isNotEmpty() && preferences.value.confirmBeforeOverwrite) {
            _pendingConflict.value = PendingPasteConflict(sourcePaths, destinationPath, isMove, conflicts)
            return
        }
        executeCopyOrMove(sourcePaths, destinationPath, isMove, ConflictStrategy.KEEP_BOTH, clearClipboardAfter)
    }

    fun resolveConflictAndProceed(strategy: ConflictStrategy) {
        val pending = _pendingConflict.value ?: return
        _pendingConflict.value = null
        executeCopyOrMove(pending.sourcePaths, pending.destinationPath, pending.isMove, strategy, pending.isMove)
    }

    fun dismissConflict() {
        _pendingConflict.value = null
    }

    private fun executeCopyOrMove(
        sourcePaths: List<String>,
        destinationPath: String,
        isMove: Boolean,
        strategy: ConflictStrategy,
        clearClipboardAfter: Boolean
    ) {
        viewModelScope.launch {
            val prefs = preferences.value
            val summary = fileOperationManager.copyOrMoveFiles(
                sourcePaths = sourcePaths,
                destinationDirPath = destinationPath,
                isMove = isMove,
                conflictStrategy = strategy,
                recordHistory = prefs.historyEnabled && !prefs.privateBrowsingMode
            )
            if (clearClipboardAfter && summary.failedMessages.isEmpty()) {
                clipboardManager.clear()
            }
            loadTabDirectory()
            refreshSecondaryPane()
            val msg = if (summary.failedMessages.isEmpty()) {
                "${if (isMove) "Moved" else "Copied"} ${summary.succeededCount} item(s) (${FormatUtils.formatBytes(summary.totalBytes)})"
            } else {
                summary.failedMessages.first()
            }
            showMessage(msg)
        }
    }

    fun deleteItems(paths: List<String>, permanentOverride: Boolean = false) {
        viewModelScope.launch {
            val prefs = preferences.value
            val useTrash = prefs.recycleBinEnabled && !permanentOverride
            val summary = fileOperationManager.deleteFiles(
                paths = paths,
                useRecycleBin = useTrash,
                retentionDays = prefs.recycleBinRetentionDays,
                recordHistory = prefs.historyEnabled && !prefs.privateBrowsingMode
            )
            clearSelectionInActiveTab()
            loadTabDirectory()
            refreshSecondaryPane()
            showMessage(
                if (useTrash) "Moved ${summary.succeededCount} item(s) to Recycle Bin"
                else "Permanently deleted ${summary.succeededCount} item(s)"
            )
        }
    }

    fun restoreRecycleItem(item: RecycleBinEntity) {
        viewModelScope.launch {
            fileOperationManager.restoreFromRecycleBin(item)
                .onSuccess {
                    loadTabDirectory()
                    showMessage("Restored '${item.fileName}'")
                }
                .onFailure { showMessage(it.message ?: "Restore failed") }
        }
    }

    fun permanentlyDeleteRecycleItem(item: RecycleBinEntity) {
        viewModelScope.launch {
            fileOperationManager.permanentlyDeleteRecycleItem(item)
            showMessage("Permanently removed '${item.fileName}'")
        }
    }

    fun emptyRecycleBin() {
        viewModelScope.launch {
            fileOperationManager.emptyRecycleBin()
            showMessage("Recycle Bin emptied")
        }
    }

    // --- Favorites, Recents, Properties, Tags ---

    fun toggleFavorite(node: FileNode) {
        viewModelScope.launch {
            val exists = favorites.value.any { it.path == node.path }
            if (exists) {
                dao.deleteFavoriteByPath(node.path)
                showMessage("Removed '${node.name}' from Favorites")
            } else {
                dao.insertFavorite(
                    FavoriteEntity(
                        path = node.path,
                        name = node.name,
                        isDirectory = node.isDirectory,
                        providerType = node.providerType.name
                    )
                )
                showMessage("Added '${node.name}' to Favorites")
            }
        }
    }

    fun recordFileAccess(node: FileNode) {
        if (node.isDirectory || preferences.value.privateBrowsingMode) return
        viewModelScope.launch {
            dao.upsertRecentFile(
                RecentFileEntity(
                    path = node.path,
                    name = node.name,
                    sizeBytes = node.sizeBytes,
                    mimeType = node.mimeType
                )
            )
        }
    }

    fun openFileProperties(node: FileNode) {
        _fileProperties.value = FilePropertiesState(node = node, isCalculating = !node.isDirectory)
        if (!node.isDirectory && node.providerType == FileProviderType.LOCAL) {
            viewModelScope.launch {
                val file = File(node.path)
                val hashes = devToolsEngine.hashFile(file).getOrNull()
                val sig = devToolsEngine.inspectFileSignature(file).getOrNull()
                _fileProperties.update { current ->
                    if (current?.node?.path == node.path) {
                        current.copy(checksums = hashes, signature = sig, isCalculating = false)
                    } else current
                }
            }
        }
    }

    fun closeFileProperties() {
        _fileProperties.value = null
    }

    fun toggleTagForFile(filePath: String, tagId: Long) {
        viewModelScope.launch {
            val mapped = tagMappings.value.any { it.filePath == filePath && it.tagId == tagId }
            if (mapped) dao.unmapTag(filePath, tagId) else dao.mapTag(FileTagMappingEntity(filePath, tagId))
        }
    }

    fun createTag(name: String, colorHex: Long) {
        if (name.isBlank()) return
        viewModelScope.launch { dao.insertTag(FileTagEntity(name = name.trim(), colorHex = colorHex)) }
    }

    // --- Search ---

    fun runSearch(query: String, category: FileCategory? = null, includeHidden: Boolean = false) {
        _searchQuery.value = query
        viewModelScope.launch {
            _isSearching.value = true
            val root = storageManager.getPrimaryBrowseRoot()
            val results = searchEngine.search(
                rawQuery = query,
                filter = SearchFilter(
                    rootPath = root,
                    includeSubfolders = true,
                    includeHidden = includeHidden,
                    category = category
                )
            )
            _searchResults.value = results
            _isSearching.value = false
        }
    }

    fun saveCurrentSearch(label: String) {
        val q = _searchQuery.value.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            dao.insertSavedSearch(SavedSearchEntity(label = label.ifBlank { q }, query = q))
            showMessage("Saved search '$label'")
        }
    }

    fun deleteSavedSearch(id: Long) {
        viewModelScope.launch { dao.deleteSavedSearch(id) }
    }

    // --- Storage Analyzer & Duplicate Finder ---

    fun runStorageAnalysis(rootPath: String = storageManager.getPrimaryBrowseRoot()) {
        viewModelScope.launch {
            _isAnalyzingStorage.value = true
            _storageReport.value = storageAnalyzer.analyze(rootPath, preferences.value.showHiddenFiles)
            _isAnalyzingStorage.value = false
        }
    }

    fun scanDuplicates(rootPath: String = storageManager.getPrimaryBrowseRoot()) {
        viewModelScope.launch {
            _isScanningDuplicates.value = true
            _duplicateGroups.value = duplicateFinder.findDuplicates(rootPath, preferences.value.showHiddenFiles)
            _isScanningDuplicates.value = false
        }
    }

    // --- Archive Manager ---

    fun openArchive(zipPath: String) {
        _activeArchivePath.value = zipPath
        _archiveIntegrity.value = null
        viewModelScope.launch {
            archiveEngine.listZipEntries(zipPath)
                .onSuccess { _archiveEntries.value = it }
                .onFailure { showMessage(it.message ?: "Unable to read archive") }
        }
    }

    fun compressSelectionToZip(zipName: String, level: Int = 6) {
        val tab = _tabs.value.getOrNull(_activeTabIndex.value) ?: return
        val targets = tab.selectedPaths.toList()
        if (targets.isEmpty()) return
        val finalName = if (zipName.endsWith(".zip", true)) zipName else "$zipName.zip"
        val destZip = File(tab.currentPath, finalName).absolutePath
        viewModelScope.launch {
            archiveEngine.createZip(targets, destZip, level)
                .onSuccess {
                    clearSelectionInActiveTab()
                    loadTabDirectory()
                    showMessage("Created archive '${it.name}'")
                }
                .onFailure { showMessage(it.message ?: "Compression failed") }
        }
    }

    fun extractActiveArchive(destinationDir: String, selectedEntries: Set<String>? = null) {
        val zipPath = _activeArchivePath.value ?: return
        viewModelScope.launch {
            archiveEngine.extractZipSafely(zipPath, destinationDir, selectedEntries)
                .onSuccess { count ->
                    loadTabDirectory()
                    showMessage("Safely extracted $count file(s)")
                }
                .onFailure { showMessage(it.message ?: "Extraction blocked or failed") }
        }
    }

    fun verifyActiveArchive() {
        val zipPath = _activeArchivePath.value ?: return
        viewModelScope.launch {
            _archiveIntegrity.value = archiveEngine.testIntegrity(zipPath)
        }
    }

    // --- Secure Vault ---

    fun setupVaultPin(pin: String) {
        if (pin.length < 4) {
            showMessage("Use at least 4 characters for vault passphrase")
            return
        }
        viewModelScope.launch {
            val (hash, salt) = vaultEngine.createPinHashAndSalt(pin)
            preferencesStore.setVaultCredentials(hash, salt)
            activeVaultPassphrase = pin
            _vaultUnlocked.value = true
            showMessage("AES-256-GCM Vault initialized and unlocked")
        }
    }

    fun unlockVault(pin: String): Boolean {
        val prefs = preferences.value
        val valid = vaultEngine.verifyPassphrase(pin, prefs.vaultPinHash, prefs.vaultPinSalt)
        if (valid) {
            activeVaultPassphrase = pin
            _vaultUnlocked.value = true
        } else {
            showMessage("Incorrect vault PIN/passphrase")
        }
        return valid
    }

    fun lockVault() {
        activeVaultPassphrase = null
        _vaultUnlocked.value = false
    }

    fun importFileIntoVault(filePath: String, deleteOriginal: Boolean) {
        val pass = activeVaultPassphrase
        if (pass == null) {
            showMessage("Unlock Secure Vault first")
            return
        }
        viewModelScope.launch {
            vaultEngine.importAndEncrypt(File(filePath), pass, deleteOriginalAfterVerify = deleteOriginal)
                .onSuccess {
                    loadTabDirectory()
                    showMessage("Encrypted '${it.originalName}' into Secure Vault")
                }
                .onFailure { showMessage(it.message ?: "Vault encryption failed") }
        }
    }

    fun exportFromVault(item: VaultItemEntity) {
        val pass = activeVaultPassphrase ?: return
        viewModelScope.launch {
            val dest = File(storageManager.workspaceRoot, "Documents")
            vaultEngine.exportDecrypted(item, pass, dest)
                .onSuccess {
                    loadTabDirectory()
                    showMessage("Decrypted to ${it.absolutePath}")
                }
                .onFailure { showMessage(it.message ?: "Decryption failed") }
        }
    }

    suspend fun previewVaultText(item: VaultItemEntity): String {
        val pass = activeVaultPassphrase ?: return "Vault locked"
        return vaultEngine.decryptPreviewText(item, pass).getOrElse { "Preview error: ${it.message}" }
    }

    fun deleteVaultItem(item: VaultItemEntity) {
        viewModelScope.launch {
            vaultEngine.deleteVaultItem(item)
            showMessage("Removed '${item.originalName}' from vault")
        }
    }

    // --- Batch Rename ---

    fun prepareBatchRenameFromActiveTab() {
        val tab = _tabs.value.getOrNull(_activeTabIndex.value) ?: return
        val targets = if (tab.selectedPaths.isNotEmpty()) {
            tab.files.filter { it.path in tab.selectedPaths }
        } else {
            tab.files.filter { !it.isDirectory }
        }
        _batchRenameTargets.value = targets
    }

    fun executeBatchRename(previews: List<BatchRenamePreviewItem>) {
        viewModelScope.launch {
            val (count, errors) = batchRenameEngine.execute(previews)
            loadTabDirectory()
            showMessage(
                if (errors.isEmpty()) "Batch renamed $count item(s)"
                else "Renamed $count; ${errors.size} skipped (${errors.first()})"
            )
        }
    }

    // --- Terminal ---

    fun runTerminalCommand(cmd: String) {
        viewModelScope.launch {
            val currentDir = _terminalDir.value
            val result = terminalEngine.execute(cmd, currentDir)
            _terminalDir.value = result.newWorkingDir
            if (result.clearConsole) {
                _terminalLogs.value = emptyList()
            } else {
                val shortPrompt = File(currentDir).name.ifEmpty { "/" }
                _terminalLogs.update { (it + TerminalEntry(shortPrompt, cmd, result.output)).takeLast(80) }
            }
            loadTabDirectory()
        }
    }

    // --- Workspaces, APKs, Smart Org, Backup, Sync, Network ---

    fun refreshWorkspacesAndApks() {
        viewModelScope.launch {
            val root = storageManager.workspaceRoot.absolutePath
            _workspaces.value = workspaceAndApkEngine.detectWorkspaces(root)
            _apkList.value = workspaceAndApkEngine.inspectApkFiles(storageManager.getPrimaryBrowseRoot())
        }
    }

    fun runOrganizationDryRun() {
        viewModelScope.launch {
            _orgPreview.value = organizationEngine.dryRun(organizationRules.value)
        }
    }

    fun executeOrganizationPreview() {
        val actions = _orgPreview.value
        if (actions.isEmpty()) return
        viewModelScope.launch {
            val moved = organizationEngine.execute(actions)
            _orgPreview.value = emptyList()
            loadTabDirectory()
            showMessage("Organized $moved file(s) safely")
        }
    }

    fun addOrganizationRule(name: String, src: String, dst: String, exts: String, actionType: String) {
        viewModelScope.launch {
            dao.upsertOrganizationRule(
                OrganizationRuleEntity(
                    name = name,
                    sourceFolder = src,
                    destinationFolder = dst,
                    extensionsCsv = exts,
                    actionType = actionType
                )
            )
            showMessage("Saved organization rule '$name'")
        }
    }

    fun deleteOrganizationRule(id: Long) {
        viewModelScope.launch { dao.deleteOrganizationRule(id) }
    }

    fun createWorkspaceBackup(sourceDirPath: String, label: String) {
        viewModelScope.launch {
            val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
            val safeLabel = label.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "backup" }
            val outZip = File(storageManager.backupRoot, "${safeLabel}_$stamp.zip")
            archiveEngine.createZip(listOf(sourceDirPath), outZip.absolutePath, 6)
                .onSuccess {
                    dao.insertActivity(
                        FileActivityEntity(
                            operationType = "BACKUP",
                            sourcePath = sourceDirPath,
                            destinationPath = it.absolutePath,
                            fileCount = 1,
                            totalBytes = it.length(),
                            status = "SUCCESS",
                            message = "Created verified backup ${it.name}"
                        )
                    )
                    loadTabDirectory()
                    showMessage("Backup saved: ${it.name} (${FormatUtils.formatBytes(it.length())})")
                }
                .onFailure { showMessage("Backup failed: ${it.message}") }
        }
    }

    fun buildFolderSyncPlan(srcPath: String, dstPath: String, mode: SyncMode) {
        viewModelScope.launch {
            _syncPlan.value = compareEngine.buildSyncPlan(srcPath, dstPath, mode)
        }
    }

    fun executeFolderSync() {
        val plan = _syncPlan.value
        if (plan.isEmpty()) return
        viewModelScope.launch {
            val msg = compareEngine.executeSyncPlan(plan)
            _syncPlan.value = emptyList()
            loadTabDirectory()
            showMessage(msg)
        }
    }

    fun saveNetworkServer(name: String, protocol: String, host: String, port: Int, user: String, path: String) {
        val encrypted = protocol in setOf("HTTPS", "WEBDAV_TLS", "SFTP", "FTPS", "SMB3")
        viewModelScope.launch {
            dao.upsertNetworkServer(
                NetworkServerEntity(
                    name = name,
                    protocol = protocol,
                    host = host,
                    port = port,
                    username = user,
                    remotePath = path,
                    encrypted = encrypted
                )
            )
            showMessage("Saved server '$name'")
        }
    }

    fun deleteNetworkServer(id: Long) {
        viewModelScope.launch { dao.deleteNetworkServer(id) }
    }

    fun setActiveViewerFile(path: String) {
        _activeViewerPath.value = path
    }

    // --- Preferences Updates ---

    fun completeOnboarding() {
        viewModelScope.launch { preferencesStore.setOnboardingCompleted(true) }
    }

    fun setTheme(themeId: String) {
        viewModelScope.launch { preferencesStore.setThemeId(themeId) }
    }

    fun setShowHiddenFiles(show: Boolean) {
        viewModelScope.launch {
            preferencesStore.setShowHiddenFiles(show)
            loadTabDirectory()
            refreshSecondaryPane()
        }
    }

    fun setRecycleBinEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setRecycleBinEnabled(enabled) }
    }

    fun setRecycleBinRetention(days: Int) {
        viewModelScope.launch { preferencesStore.setRecycleBinRetentionDays(days) }
    }

    fun setWallpaper(style: String, opacity: Float) {
        viewModelScope.launch { preferencesStore.setWallpaper(style, opacity) }
    }

    fun setCompactDensity(compact: Boolean) {
        viewModelScope.launch { preferencesStore.setCompactDensity(compact) }
    }

    fun setPerformanceMode(mode: String) {
        viewModelScope.launch { preferencesStore.setPerformanceMode(mode) }
    }

    fun setPrivateBrowsing(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setPrivateBrowsingMode(enabled) }
    }

    fun setEditorTheme(theme: String) {
        viewModelScope.launch { preferencesStore.setEditorTheme(theme) }
    }

    fun clearActivityHistory() {
        viewModelScope.launch {
            dao.clearActivityHistory()
            showMessage("Activity history cleared")
        }
    }

    override fun onCleared() {
        super.onCleared()
        wirelessServer.stop()
    }
}
