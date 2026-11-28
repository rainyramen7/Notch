package com.notch.app.ui

import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.notch.app.data.NotchRepository
import com.notch.app.data.SyncState
import com.notch.app.data.model.BiologicalSex
import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import com.notch.app.data.model.UnitSystem
import com.notch.app.data.prefs.UserSettings
import com.notch.app.domain.AlertCategory
import com.notch.app.domain.ChildSnapshot
import com.notch.app.sync.DriveAuthResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface NotchRoute {
    data object Home : NotchRoute
    data class ChildDetail(val childId: String) : NotchRoute
    data object Settings : NotchRoute
}

sealed interface NotchUiEvent {
    data class Snackbar(val message: String) : NotchUiEvent
    data class LaunchDriveConsent(val pendingIntent: PendingIntent) : NotchUiEvent
}

class NotchViewModel(
    private val repository: NotchRepository
) : ViewModel() {

    val snapshots: StateFlow<List<ChildSnapshot>> = repository.snapshotsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val settings: StateFlow<UserSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserSettings()
    )

    val syncState: StateFlow<SyncState> = repository.syncState
    val backupCount: StateFlow<Int> = repository.backupCount

    private val _route = MutableStateFlow<NotchRoute>(NotchRoute.Home)
    val route: StateFlow<NotchRoute> = _route.asStateFlow()

    private val _quickLogTarget = MutableStateFlow<Pair<ChildSnapshot, EntryEntity?>?>(null)
    val quickLogTarget: StateFlow<Pair<ChildSnapshot, EntryEntity?>?> = _quickLogTarget.asStateFlow()

    private val _showAddChildDialog = MutableStateFlow(false)
    val showAddChildDialog: StateFlow<Boolean> = _showAddChildDialog.asStateFlow()

    private val _editingChild = MutableStateFlow<ChildEntity?>(null)
    val editingChild: StateFlow<ChildEntity?> = _editingChild.asStateFlow()

    private val _events = MutableSharedFlow<NotchUiEvent>()
    val events: SharedFlow<NotchUiEvent> = _events.asSharedFlow()

    private var pendingExplicitFileId: String? = null

    init {
        viewModelScope.launch {
            repository.trySilentSyncOnLaunch()
        }
    }

    fun observeEntriesForChild(childId: String): Flow<List<EntryEntity>> =
        repository.observeEntriesForChild(childId)

    fun navigateToHome() {
        _route.value = NotchRoute.Home
    }

    fun navigateToChild(childId: String) {
        _route.value = NotchRoute.ChildDetail(childId)
    }

    fun navigateToSettings() {
        _route.value = NotchRoute.Settings
    }

    fun openAddChildDialog() {
        _editingChild.value = null
        _showAddChildDialog.value = true
    }

    fun openEditChildDialog(child: ChildEntity) {
        _editingChild.value = child
        _showAddChildDialog.value = true
    }

    fun dismissChildDialog() {
        _showAddChildDialog.value = false
        _editingChild.value = null
    }

    fun openQuickLog(snapshot: ChildSnapshot, existingEntry: EntryEntity? = null) {
        _quickLogTarget.value = snapshot to existingEntry
    }

    fun dismissQuickLog() {
        _quickLogTarget.value = null
    }

    fun saveChild(
        existingId: String?,
        name: String,
        birthDateIso: String,
        sex: BiologicalSex
    ) {
        viewModelScope.launch {
            val saved = repository.saveChild(existingId, name, birthDateIso, sex)
            dismissChildDialog()
            _events.emit(
                NotchUiEvent.Snackbar(
                    if (existingId == null) "Added ${saved.name}" else "Updated ${saved.name}"
                )
            )
        }
    }

    fun deleteChild(childId: String, childName: String) {
        viewModelScope.launch {
            repository.deleteChild(childId)
            dismissChildDialog()
            if ((_route.value as? NotchRoute.ChildDetail)?.childId == childId) {
                _route.value = NotchRoute.Home
            }
            _events.emit(NotchUiEvent.Snackbar("Removed $childName"))
        }
    }

    fun saveEntry(
        existingId: String?,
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
        nextPurchaseCompleted: Boolean
    ) {
        viewModelScope.launch {
            repository.saveEntry(
                existingId = existingId,
                childId = childId,
                dateIso = dateIso,
                heightIn = heightIn,
                weightLb = weightLb,
                inseamIn = inseamIn,
                clothingSize = clothingSize,
                clothingSizeAuto = clothingSizeAuto,
                shoeSize = shoeSize,
                note = note,
                nextPurchaseSpec = nextPurchaseSpec,
                nextPurchaseCompleted = nextPurchaseCompleted
            )
            dismissQuickLog()
            _events.emit(
                NotchUiEvent.Snackbar(
                    if (existingId == null) "Entry saved" else "Entry updated"
                )
            )
        }
    }

    fun deleteEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteEntry(entryId)
            dismissQuickLog()
            _events.emit(NotchUiEvent.Snackbar("Entry removed"))
        }
    }

    fun markNextPurchaseCompleted(entryId: String) {
        viewModelScope.launch {
            repository.markNextPurchaseCompleted(entryId)
            _events.emit(NotchUiEvent.Snackbar("Marked as bought"))
        }
    }

    fun snoozeAlert(childId: String, category: AlertCategory) {
        viewModelScope.launch {
            repository.snoozeAlert(childId, category, days = 30L)
            _events.emit(NotchUiEvent.Snackbar("Snoozed fit check for 30 days"))
        }
    }

    fun setUnitSystem(unitSystem: UnitSystem) {
        viewModelScope.launch {
            repository.setUnitSystem(unitSystem)
        }
    }

    fun setAutoSyncOnChange(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoSyncOnChange(enabled)
        }
    }

    fun requestDriveSync(explicitFileId: String? = null) {
        pendingExplicitFileId = explicitFileId?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            when (val auth = repository.driveAuthManager.authorize()) {
                is DriveAuthResult.Authorized -> {
                    val result = repository.syncWithDrive(auth.accessToken, pendingExplicitFileId)
                    pendingExplicitFileId = null
                    emitSyncSnackbar(result)
                }
                is DriveAuthResult.NeedsResolution -> {
                    _events.emit(NotchUiEvent.LaunchDriveConsent(auth.pendingIntent))
                }
                is DriveAuthResult.Error -> {
                    pendingExplicitFileId = null
                    _events.emit(NotchUiEvent.Snackbar(auth.message))
                }
            }
        }
    }

    fun handleDriveAuthActivityResult(data: Intent?) {
        viewModelScope.launch {
            when (val auth = repository.driveAuthManager.extractTokenFromActivityResult(data)) {
                is DriveAuthResult.Authorized -> {
                    val result = repository.syncWithDrive(auth.accessToken, pendingExplicitFileId)
                    pendingExplicitFileId = null
                    emitSyncSnackbar(result)
                }
                is DriveAuthResult.Error -> {
                    pendingExplicitFileId = null
                    _events.emit(NotchUiEvent.Snackbar(auth.message))
                }
                is DriveAuthResult.NeedsResolution -> Unit
            }
        }
    }

    fun disconnectDrive() {
        viewModelScope.launch {
            repository.disconnectDrive()
            _events.emit(NotchUiEvent.Snackbar("Disconnected Google Drive"))
        }
    }

    suspend fun exportJsonContent(): String = repository.exportCurrentJson()

    fun importJsonContent(rawJson: String) {
        viewModelScope.launch {
            try {
                val summary = repository.importJson(rawJson)
                _events.emit(
                    NotchUiEvent.Snackbar(
                        "Imported (${summary.childrenMerged} profiles, ${summary.entriesMerged} entries). Backup saved."
                    )
                )
            } catch (e: Exception) {
                _events.emit(
                    NotchUiEvent.Snackbar("Could not import JSON: ${e.localizedMessage ?: "Invalid file"}")
                )
            }
        }
    }

    private suspend fun emitSyncSnackbar(state: SyncState) {
        when (state) {
            is SyncState.Synced -> _events.emit(NotchUiEvent.Snackbar(state.summary))
            is SyncState.Error -> _events.emit(NotchUiEvent.Snackbar(state.message))
            else -> Unit
        }
    }

    class Factory(private val repository: NotchRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NotchViewModel(repository) as T
        }
    }
}
