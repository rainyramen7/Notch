package com.notch.app.data

import com.notch.app.data.local.NotchDao
import com.notch.app.data.model.BiologicalSex
import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import com.notch.app.data.model.UnitSystem
import com.notch.app.data.prefs.AppPreferences
import com.notch.app.data.prefs.UserSettings
import com.notch.app.domain.AlertCategory
import com.notch.app.domain.ChildSnapshot
import com.notch.app.domain.SnapshotBuilder
import com.notch.app.sync.GoogleSheetsSyncClient
import com.notch.app.sync.LocalBackupManager
import com.notch.app.sync.NotchJsonCodec
import com.notch.app.sync.SyncMerger
import com.notch.app.sync.toEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

sealed interface SyncState {
    data object NotConnected : SyncState
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Synced(val epochMs: Long, val summary: String) : SyncState
    data class Error(val message: String) : SyncState
}

data class ImportSummary(
    val childrenMerged: Int,
    val entriesMerged: Int,
    val backupFileName: String
)

class NotchRepository(
    private val dao: NotchDao,
    private val preferences: AppPreferences,
    private val backupManager: LocalBackupManager,
    private val sheetsClient: GoogleSheetsSyncClient
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var debouncedSyncJob: Job? = null

    private val _syncState = MutableStateFlow<SyncState>(SyncState.NotConnected)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _backupCount = MutableStateFlow(backupManager.backupCount())
    val backupCount: StateFlow<Int> = _backupCount.asStateFlow()

    val settingsFlow: Flow<UserSettings> = preferences.settingsFlow

    val snapshotsFlow: Flow<List<ChildSnapshot>> = combine(
        dao.observeActiveChildren(),
        dao.observeAllActiveEntries()
    ) { children, entries ->
        val entriesByChild = entries.groupBy { it.childId }
        val today = LocalDate.now()
        children.map { child ->
            SnapshotBuilder.build(child, entriesByChild[child.id].orEmpty(), today)
        }
    }

    fun observeEntriesForChild(childId: String): Flow<List<EntryEntity>> =
        dao.observeEntriesForChild(childId)

    init {
        repoScope.launch {
            val settings = preferences.settingsFlow.first()
            _syncState.value = if (settings.sheetConnected) {
                val last = settings.lastSyncedAtEpochMs
                if (last != null) SyncState.Synced(last, "Connected to ${settings.sheetName}")
                else SyncState.Idle
            } else {
                SyncState.NotConnected
            }
        }
    }

    suspend fun saveChild(
        existingId: String? = null,
        name: String,
        birthDateIso: String,
        sex: BiologicalSex
    ): ChildEntity {
        val now = System.currentTimeMillis()
        val existing = existingId?.let { dao.getChildById(it) }
        val entity = if (existing != null) {
            existing.copy(
                name = name.trim(),
                birthDateIso = birthDateIso,
                sex = sex.storageValue,
                updatedAtEpochMs = now,
                deletedAtEpochMs = null
            )
        } else {
            ChildEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                birthDateIso = birthDateIso,
                sex = sex.storageValue,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        }
        dao.upsertChild(entity)
        scheduleAutoSync()
        return entity
    }

    suspend fun deleteChild(childId: String) {
        val existing = dao.getChildById(childId) ?: return
        val now = System.currentTimeMillis()
        dao.upsertChild(existing.copy(updatedAtEpochMs = now, deletedAtEpochMs = now))
        scheduleAutoSync()
    }

    suspend fun snoozeAlert(childId: String, category: AlertCategory, days: Long = 30L) {
        val existing = dao.getChildById(childId) ?: return
        val untilIso = LocalDate.now().plusDays(days).toString()
        val now = System.currentTimeMillis()
        val updated = when (category) {
            AlertCategory.CLOTHING -> existing.copy(snoozedClothingUntilIso = untilIso, updatedAtEpochMs = now)
            AlertCategory.SHOES -> existing.copy(snoozedShoeUntilIso = untilIso, updatedAtEpochMs = now)
        }
        dao.upsertChild(updated)
        scheduleAutoSync()
    }

    suspend fun saveEntry(
        existingId: String? = null,
        childId: String,
        dateIso: String,
        heightIn: Double?,
        weightLb: Double?,
        inseamIn: Double?,
        clothingSize: String?,
        clothingSizeAuto: Boolean,
        shoeSize: String?,
        note: String?,
        nextPurchaseSpec: String?,
        nextPurchaseCompleted: Boolean = false
    ): EntryEntity {
        val now = System.currentTimeMillis()
        val existing = existingId?.let { dao.getEntryById(it) }
        val cleanedClothing = clothingSize?.trim()?.takeIf { it.isNotEmpty() }
        val cleanedShoe = shoeSize?.trim()?.takeIf { it.isNotEmpty() }
        val cleanedNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val cleanedNextBuy = nextPurchaseSpec?.trim()?.takeIf { it.isNotEmpty() }

        val entity = if (existing != null) {
            existing.copy(
                dateIso = dateIso,
                heightIn = heightIn,
                weightLb = weightLb,
                inseamIn = inseamIn,
                clothingSize = cleanedClothing,
                clothingSizeAuto = clothingSizeAuto,
                shoeSize = cleanedShoe,
                note = cleanedNote,
                nextPurchaseSpec = cleanedNextBuy,
                nextPurchaseCompleted = nextPurchaseCompleted,
                updatedAtEpochMs = now,
                deletedAtEpochMs = null
            )
        } else {
            EntryEntity(
                id = UUID.randomUUID().toString(),
                childId = childId,
                dateIso = dateIso,
                heightIn = heightIn,
                weightLb = weightLb,
                inseamIn = inseamIn,
                clothingSize = cleanedClothing,
                clothingSizeAuto = clothingSizeAuto,
                shoeSize = cleanedShoe,
                note = cleanedNote,
                nextPurchaseSpec = cleanedNextBuy,
                nextPurchaseCompleted = nextPurchaseCompleted,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        }
        dao.upsertEntry(entity)

        if (cleanedClothing != null || cleanedShoe != null) {
            dao.getChildById(childId)?.let { child ->
                val cleared = child.copy(
                    snoozedClothingUntilIso = if (cleanedClothing != null) null else child.snoozedClothingUntilIso,
                    snoozedShoeUntilIso = if (cleanedShoe != null) null else child.snoozedShoeUntilIso,
                    updatedAtEpochMs = now
                )
                if (cleared != child) dao.upsertChild(cleared)
            }
        }

        scheduleAutoSync()
        return entity
    }

    suspend fun markNextPurchaseCompleted(entryId: String) {
        val existing = dao.getEntryById(entryId) ?: return
        dao.upsertEntry(
            existing.copy(
                nextPurchaseCompleted = true,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        scheduleAutoSync()
    }

    suspend fun deleteEntry(entryId: String) {
        val existing = dao.getEntryById(entryId) ?: return
        val now = System.currentTimeMillis()
        dao.upsertEntry(existing.copy(updatedAtEpochMs = now, deletedAtEpochMs = now))
        scheduleAutoSync()
    }

    suspend fun setUnitSystem(unitSystem: UnitSystem) {
        preferences.setUnitSystem(unitSystem)
    }

    suspend fun setAutoSyncOnChange(enabled: Boolean) {
        preferences.setAutoSyncOnChange(enabled)
    }

    suspend fun exportCurrentJson(): String {
        val deviceId = preferences.getOrCreateDeviceId()
        val children = dao.getAllChildrenIncludingDeleted()
        val entries = dao.getAllEntriesIncludingDeleted()
        return NotchJsonCodec.encode(children, entries, deviceId)
    }

    suspend fun importJson(rawJson: String): ImportSummary {
        val incoming = NotchJsonCodec.decode(rawJson)
        val deviceId = preferences.getOrCreateDeviceId()
        val localChildren = dao.getAllChildrenIncludingDeleted()
        val localEntries = dao.getAllEntriesIncludingDeleted()

        val backupJson = NotchJsonCodec.encode(localChildren, localEntries, deviceId)
        val backupFile = backupManager.saveBackup(backupJson, reason = "import")
        _backupCount.value = backupManager.backupCount()

        val merge = SyncMerger.merge(
            localChildren = localChildren,
            localEntries = localEntries,
            remoteChildren = incoming.children.map { it.toEntity() },
            remoteEntries = incoming.entries.map { it.toEntity() }
        )

        if (merge.localChanged) {
            dao.applyMergedState(merge.mergedChildren, merge.mergedEntries)
        }
        scheduleAutoSync()

        return ImportSummary(
            childrenMerged = merge.childrenPulled,
            entriesMerged = merge.entriesPulled,
            backupFileName = backupFile.name
        )
    }

    suspend fun syncWithSheet(
        overrideUrl: String? = null,
        overrideSecret: String? = null
    ): SyncState {
        val settings = preferences.settingsFlow.first()
        val url = (overrideUrl ?: settings.sheetWebAppUrl)?.trim().orEmpty()
        val secret = (overrideSecret ?: settings.sheetSyncSecret)?.trim().orEmpty()

        if (url.isEmpty() || secret.isEmpty()) {
            val err = SyncState.Error("Enter both the Google Apps Script Web App URL and passphrase.")
            _syncState.value = err
            return err
        }

        _syncState.value = SyncState.Syncing
        return try {
            val deviceId = preferences.getOrCreateDeviceId()
            val localChildren = dao.getAllChildrenIncludingDeleted()
            val localEntries = dao.getAllEntriesIncludingDeleted()
            val now = System.currentTimeMillis()

            val pullResult = sheetsClient.pullDocument(url, secret)
            val remoteDoc = pullResult.document

            if (localChildren.isNotEmpty() || localEntries.isNotEmpty()) {
                val preSyncJson = NotchJsonCodec.encode(localChildren, localEntries, deviceId, now)
                backupManager.saveBackup(preSyncJson, reason = "sync")
                _backupCount.value = backupManager.backupCount()
            }

            val merge = SyncMerger.merge(
                localChildren = localChildren,
                localEntries = localEntries,
                remoteChildren = remoteDoc.children.map { it.toEntity() },
                remoteEntries = remoteDoc.entries.map { it.toEntity() }
            )

            if (merge.localChanged) {
                dao.applyMergedState(merge.mergedChildren, merge.mergedEntries)
            }

            // Push back when local changes need uploading OR after pulling freshly pasted Sheet rows
            // so the Summary tab in Google Sheets stays populated with percentiles & recommended sizes.
            if (merge.remoteNeedsUpload || merge.localChanged || (merge.mergedChildren.isNotEmpty() && remoteDoc.latestSummary.isEmpty())) {
                val mergedDocJson = NotchJsonCodec.encode(
                    children = merge.mergedChildren,
                    entries = merge.mergedEntries,
                    deviceId = deviceId,
                    nowEpochMs = now
                )
                val mergedDoc = NotchJsonCodec.decode(mergedDocJson)
                sheetsClient.pushDocument(url, secret, mergedDoc)
            }

            preferences.setSheetConnection(
                webAppUrl = url,
                secret = secret,
                sheetName = pullResult.sheetName
            )
            preferences.setLastSyncedAt(now)

            val detail = when {
                merge.localChanged && merge.remoteNeedsUpload ->
                    "Merged with ${pullResult.sheetName} (${merge.entriesPulled} pulled, local uploaded)"
                merge.localChanged ->
                    "Pulled ${merge.childrenPulled} profiles & ${merge.entriesPulled} entries from ${pullResult.sheetName}"
                merge.remoteNeedsUpload ->
                    "Uploaded local changes to ${pullResult.sheetName}"
                else ->
                    "Up to date with ${pullResult.sheetName}"
            }
            val synced = SyncState.Synced(now, detail)
            _syncState.value = synced
            synced
        } catch (e: Exception) {
            val err = SyncState.Error(e.localizedMessage ?: "Google Sheet sync failed")
            _syncState.value = err
            err
        }
    }

    suspend fun trySilentSyncOnLaunch() {
        val settings = preferences.settingsFlow.first()
        if (!settings.sheetConnected || settings.sheetWebAppUrl.isNullOrBlank() || settings.sheetSyncSecret.isNullOrBlank()) {
            return
        }
        val result = syncWithSheet()
        // If offline at launch, keep UI calm instead of alarming error
        if (result is SyncState.Error && result.message.contains("Unable to resolve host", ignoreCase = true)) {
            _syncState.value = SyncState.Idle
        }
    }

    suspend fun disconnectSheet() {
        preferences.clearSheetConnection()
        _syncState.value = SyncState.NotConnected
    }

    private fun scheduleAutoSync() {
        debouncedSyncJob?.cancel()
        debouncedSyncJob = repoScope.launch {
            delay(2500L)
            val settings = preferences.settingsFlow.first()
            if (!settings.sheetConnected || !settings.autoSyncOnChange) return@launch
            syncWithSheet()
        }
    }
}
