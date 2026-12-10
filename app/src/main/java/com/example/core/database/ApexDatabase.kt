package com.example.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ApexDao {
    // Favorites
    @Query("SELECT * FROM favorite_items ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(item: FavoriteEntity)

    @Query("DELETE FROM favorite_items WHERE path = :path")
    suspend fun deleteFavoriteByPath(path: String)

    // Tags
    @Query("SELECT * FROM file_tags ORDER BY name ASC")
    fun observeTags(): Flow<List<FileTagEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: FileTagEntity): Long

    @Query("SELECT * FROM file_tag_mappings")
    fun observeTagMappings(): Flow<List<FileTagMappingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun mapTag(mapping: FileTagMappingEntity)

    @Query("DELETE FROM file_tag_mappings WHERE filePath = :path AND tagId = :tagId")
    suspend fun unmapTag(path: String, tagId: Long)

    // Recents
    @Query("SELECT * FROM recent_files ORDER BY accessedAt DESC LIMIT 40")
    fun observeRecentFiles(): Flow<List<RecentFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentFile(item: RecentFileEntity)

    @Query("DELETE FROM recent_files")
    suspend fun clearRecents()

    // Recycle Bin
    @Query("SELECT * FROM recycle_bin_items ORDER BY deletedAt DESC")
    fun observeRecycleBin(): Flow<List<RecycleBinEntity>>

    @Query("SELECT * FROM recycle_bin_items")
    suspend fun getAllRecycleBinItems(): List<RecycleBinEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecycleBinItem(item: RecycleBinEntity): Long

    @Query("DELETE FROM recycle_bin_items WHERE id = :id")
    suspend fun deleteRecycleBinItem(id: Long)

    @Query("DELETE FROM recycle_bin_items")
    suspend fun clearRecycleBinTable()

    // File Activity History
    @Query("SELECT * FROM file_activity_history ORDER BY timestamp DESC LIMIT 200")
    fun observeActivityHistory(): Flow<List<FileActivityEntity>>

    @Insert
    suspend fun insertActivity(entry: FileActivityEntity)

    @Query("DELETE FROM file_activity_history")
    suspend fun clearActivityHistory()

    // Saved Searches
    @Query("SELECT * FROM saved_searches ORDER BY createdAt DESC")
    fun observeSavedSearches(): Flow<List<SavedSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedSearch(item: SavedSearchEntity)

    @Query("DELETE FROM saved_searches WHERE id = :id")
    suspend fun deleteSavedSearch(id: Long)

    // Network Connections
    @Query("SELECT * FROM network_connections ORDER BY name ASC")
    fun observeNetworkServers(): Flow<List<NetworkServerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNetworkServer(server: NetworkServerEntity)

    @Query("DELETE FROM network_connections WHERE id = :id")
    suspend fun deleteNetworkServer(id: Long)

    // Smart Organization Rules
    @Query("SELECT * FROM organization_rules ORDER BY id ASC")
    fun observeOrganizationRules(): Flow<List<OrganizationRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrganizationRule(rule: OrganizationRuleEntity)

    @Query("DELETE FROM organization_rules WHERE id = :id")
    suspend fun deleteOrganizationRule(id: Long)

    // Vault Items
    @Query("SELECT * FROM vault_items ORDER BY importedAt DESC")
    fun observeVaultItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items")
    suspend fun getAllVaultItems(): List<VaultItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultItem(item: VaultItemEntity)

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteVaultItem(id: Long)

    // Authorized SAF Directories
    @Query("SELECT * FROM authorized_directories ORDER BY grantedAt DESC")
    fun observeAuthorizedFolders(): Flow<List<AuthorizedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuthorizedFolder(folder: AuthorizedFolderEntity)

    @Query("DELETE FROM authorized_directories WHERE uriString = :uriString")
    suspend fun deleteAuthorizedFolder(uriString: String)

    // Explorer Tabs
    @Query("SELECT * FROM explorer_tabs ORDER BY sortOrder ASC")
    suspend fun getSavedTabs(): List<ExplorerTabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTabs(tabs: List<ExplorerTabEntity>)

    @Query("DELETE FROM explorer_tabs")
    suspend fun clearTabs()
}

@Database(
    entities = [
        FavoriteEntity::class,
        FileTagEntity::class,
        FileTagMappingEntity::class,
        RecentFileEntity::class,
        RecycleBinEntity::class,
        FileActivityEntity::class,
        SavedSearchEntity::class,
        NetworkServerEntity::class,
        OrganizationRuleEntity::class,
        VaultItemEntity::class,
        AuthorizedFolderEntity::class,
        ExplorerTabEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ApexDatabase : RoomDatabase() {
    abstract fun apexDao(): ApexDao

    companion object {
        @Volatile
        private var INSTANCE: ApexDatabase? = null

        fun getInstance(context: Context): ApexDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApexDatabase::class.java,
                    "apex_file_explorer.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
