package com.notch.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotchDao {

    @Query("SELECT * FROM children WHERE deletedAtEpochMs IS NULL ORDER BY birthDateIso DESC, name ASC")
    fun observeActiveChildren(): Flow<List<ChildEntity>>

    @Query("SELECT * FROM entries WHERE deletedAtEpochMs IS NULL ORDER BY dateIso DESC, createdAtEpochMs DESC")
    fun observeAllActiveEntries(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE childId = :childId AND deletedAtEpochMs IS NULL ORDER BY dateIso DESC, createdAtEpochMs DESC")
    fun observeEntriesForChild(childId: String): Flow<List<EntryEntity>>

    @Query("SELECT * FROM children WHERE id = :childId LIMIT 1")
    suspend fun getChildById(childId: String): ChildEntity?

    @Query("SELECT * FROM entries WHERE id = :entryId LIMIT 1")
    suspend fun getEntryById(entryId: String): EntryEntity?

    @Query("SELECT * FROM children")
    suspend fun getAllChildrenIncludingDeleted(): List<ChildEntity>

    @Query("SELECT * FROM entries")
    suspend fun getAllEntriesIncludingDeleted(): List<EntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChild(child: ChildEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChildren(children: List<ChildEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: EntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(entries: List<EntryEntity>)

    @Transaction
    suspend fun applyMergedState(children: List<ChildEntity>, entries: List<EntryEntity>) {
        upsertChildren(children)
        upsertEntries(entries)
    }
}
