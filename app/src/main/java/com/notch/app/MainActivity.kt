package com.notch.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.notch.app.ui.NotchRoute
import com.notch.app.ui.NotchUiEvent
import com.notch.app.ui.NotchViewModel
import com.notch.app.ui.screens.ChildDetailScreen
import com.notch.app.ui.screens.ChildProfileDialog
import com.notch.app.ui.screens.HomeScreen
import com.notch.app.ui.screens.QuickLogSheet
import com.notch.app.ui.screens.SettingsSyncScreen
import com.notch.app.ui.theme.NotchTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: NotchViewModel by viewModels {
        NotchViewModel.Factory((application as NotchApplication).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            NotchTheme {
                NotchAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.dataString ?: return
        if (data.startsWith("notch://pair", ignoreCase = true)) {
            viewModel.handlePairingLink(data)
        }
    }
}

@Composable
private fun NotchAppRoot(viewModel: NotchViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val snapshots by viewModel.snapshots.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val backupCount by viewModel.backupCount.collectAsState()
    val route by viewModel.route.collectAsState()
    val quickLogTarget by viewModel.quickLogTarget.collectAsState()
    val showChildDialog by viewModel.showAddChildDialog.collectAsState()
    val editingChild by viewModel.editingChild.collectAsState()

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.exportJsonContent()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                    snackbarHostState.showSnackbar("Exported notch.json")
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("Export failed: ${e.localizedMessage ?: "error"}")
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val raw = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        }
                    }
                    if (!raw.isNullOrBlank()) {
                        viewModel.importJsonContent(raw)
                    } else {
                        snackbarHostState.showSnackbar("Selected file is empty")
                    }
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("Import failed: ${e.localizedMessage ?: "error"}")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is NotchUiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    BackHandler(enabled = route !is NotchRoute.Home) {
        viewModel.navigateToHome()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = NotchTheme.colors.paper,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        when (val current = route) {
            is NotchRoute.Home -> {
                HomeScreen(
                    snapshots = snapshots,
                    unitSystem = settings.unitSystem,
                    syncState = syncState,
                    onAddChild = viewModel::openAddChildDialog,
                    onQuickLog = { snap -> viewModel.openQuickLog(snap, null) },
                    onOpenChild = viewModel::navigateToChild,
                    onSnoozeAlert = viewModel::snoozeAlert,
                    onMarkNextPurchaseDone = viewModel::markNextPurchaseCompleted,
                    onOpenSettings = viewModel::navigateToSettings,
                    onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    onConnectSync = viewModel::navigateToSettings,
                    modifier = Modifier.padding(innerPadding)
                )
            }

            is NotchRoute.ChildDetail -> {
                val snap = snapshots.firstOrNull { it.child.id == current.childId }
                if (snap == null) {
                    LaunchedEffect(current.childId) { viewModel.navigateToHome() }
                } else {
                    val entries by remember(current.childId) {
                        viewModel.observeEntriesForChild(current.childId)
                    }.collectAsState(initial = emptyList())

                    ChildDetailScreen(
                        snapshot = snap,
                        entries = entries,
                        unitSystem = settings.unitSystem,
                        onBack = viewModel::navigateToHome,
                        onEditChild = viewModel::openEditChildDialog,
                        onQuickLog = { viewModel.openQuickLog(snap, null) },
                        onEditEntry = { entry -> viewModel.openQuickLog(snap, entry) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }

            is NotchRoute.Settings -> {
                SettingsSyncScreen(
                    settings = settings,
                    syncState = syncState,
                    backupCount = backupCount,
                    onBack = viewModel::navigateToHome,
                    onSyncSheet = { url, secret -> viewModel.syncWithSheet(url, secret) },
                    onDisconnectSheet = viewModel::disconnectSheet,
                    onToggleAutoSync = viewModel::setAutoSyncOnChange,
                    onChangeUnits = viewModel::setUnitSystem,
                    onExportJson = { exportJsonLauncher.launch("notch.json") },
                    onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    onShowMessage = viewModel::showMessage,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }

    if (showChildDialog) {
        ChildProfileDialog(
            existingChild = editingChild,
            onDismiss = viewModel::dismissChildDialog,
            onSave = { name, birthDateIso, sex ->
                viewModel.saveChild(editingChild?.id, name, birthDateIso, sex)
            },
            onDelete = editingChild?.let { child ->
                { viewModel.deleteChild(child.id, child.name) }
            }
        )
    }

    quickLogTarget?.let { (snap, existingEntry) ->
        QuickLogSheet(
            snapshot = snap,
            existingEntry = existingEntry,
            unitSystem = settings.unitSystem,
            onDismiss = viewModel::dismissQuickLog,
            onSave = { existingId, childId, dateIso, heightIn, weightLb, inseamIn, clothingSize, clothingAuto, shoeSize, note, nextBuy, nextBuyDone ->
                viewModel.saveEntry(
                    existingId = existingId,
                    childId = childId,
                    dateIso = dateIso,
                    heightIn = heightIn,
                    weightLb = weightLb,
                    inseamIn = inseamIn,
                    clothingSize = clothingSize,
                    clothingSizeAuto = clothingAuto,
                    shoeSize = shoeSize,
                    note = note,
                    nextPurchaseSpec = nextBuy,
                    nextPurchaseCompleted = nextBuyDone
                )
            },
            onDelete = { entryId -> viewModel.deleteEntry(entryId) }
        )
    }
}
