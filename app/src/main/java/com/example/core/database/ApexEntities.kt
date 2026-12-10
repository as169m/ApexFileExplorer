package com.example.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "favorite_items",
    indices = [Index(value = ["path"], unique = true)]
)
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val providerType: String = "LOCAL",
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "file_tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class FileTagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long
)

@Entity(
    tableName = "file_tag_mappings",
    primaryKeys = ["filePath", "tagId"],
    indices = [Index(value = ["tagId"])]
)
data class FileTagMappingEntity(
    val filePath: String,
    val tagId: Long,
    val taggedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recent_files",
    indices = [Index(value = ["path"], unique = true)]
)
data class RecentFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val accessedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recycle_bin_items")
data class RecycleBinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalPath: String,
    val trashPath: String,
    val fileName: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val deletedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long
)

@Entity(tableName = "file_activity_history")
data class FileActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operationType: String,
    val sourcePath: String,
    val destinationPath: String?,
    val fileCount: Int,
    val totalBytes: Long,
    val status: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "saved_searches",
    indices = [Index(value = ["query"], unique = true)]
)
data class SavedSearchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val query: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "network_connections")
data class NetworkServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val protocol: String, // WEBDAV, HTTPS, HTTP, SFTP, SMB, FTPS
    val host: String,
    val port: Int,
    val username: String,
    val remotePath: String,
    val encrypted: Boolean,
    val lastConnectedAt: Long? = null
)

@Entity(tableName = "organization_rules")
data class OrganizationRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceFolder: String,
    val destinationFolder: String,
    val extensionsCsv: String,
    val minSizeBytes: Long = 0L,
    val actionType: String = "MOVE", // MOVE, COPY
    val enabled: Boolean = true
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vaultFileName: String,
    val encryptedFilePath: String,
    val originalName: String,
    val originalSizeBytes: Long,
    val mimeType: String,
    val folderName: String = "Root",
    val importedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "authorized_directories",
    indices = [Index(value = ["uriString"], unique = true)]
)
data class AuthorizedFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uriString: String,
    val displayName: String,
    val grantedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "explorer_tabs")
data class ExplorerTabEntity(
    @PrimaryKey val tabId: String,
    val title: String,
    val path: String,
    val providerType: String,
    val isPinned: Boolean = false,
    val sortOrder: Int = 0
)
