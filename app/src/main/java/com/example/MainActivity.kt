package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.MatchTargetEvening
import com.example.domain.model.MatchDetail
import com.example.ui.components.ExcelImportPreviewDialog
import com.example.ui.components.ExportOptionsDialog
import com.example.ui.components.MatchEditorSheet
import com.example.ui.navigation.Routes
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EveningsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BoardLogTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmber
import com.example.ui.theme.SlateSurface
import com.example.ui.viewmodel.BoardLogViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    setContent {
      BoardLogTheme {
        BoardLogApp()
      }
    }
  }
}

private data class NavTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardLogApp(viewModel: BoardLogViewModel = viewModel()) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  var isMatchEditorOpen by remember { mutableStateOf(false) }
  var editingMatch by remember { mutableStateOf<MatchDetail?>(null) }
  var initialEveningTarget by remember { mutableStateOf<MatchTargetEvening?>(null) }

  val xlsxMimeTypes =
    remember {
      arrayOf(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/octet-stream",
        "*/*",
      )
    }

  val importPicker =
    rememberLauncherForActivityResult(OpenDocument()) { uri ->
      uri?.let { viewModel.onExcelFilePickedForImport(it) }
    }

  val overwriteExistingPicker =
    rememberLauncherForActivityResult(OpenDocument()) { uri ->
      uri?.let { viewModel.exportToUri(it) }
    }

  val createNewExcelPicker =
    rememberLauncherForActivityResult(
      CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
      uri?.let { viewModel.exportToUri(it) }
    }

  LaunchedEffect(uiState.snackbarMessage) {
    uiState.snackbarMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbar()
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
    when {
      uiState.isLoadingInitial -> {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          CircularProgressIndicator(color = AmberGold)
        }
      }

      !uiState.hasData && !uiState.bypassWelcomeForEmptySession -> {
        WelcomeScreen(
          onImportExcel = { importPicker.launch(xlsxMimeTypes) },
          onStartEmpty = { viewModel.startEmptySession() },
        )
      }

      else -> {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

        var previousRoute by remember { mutableStateOf(currentRoute) }
        LaunchedEffect(currentRoute) {
          if (previousRoute == Routes.EVENINGS && currentRoute != Routes.EVENINGS) {
            viewModel.clearEveningFilters()
          }
          previousRoute = currentRoute
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
              viewModel.clearEveningFilters()
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val tabs =
          listOf(
            NavTab(Routes.DASHBOARD, stringResource(R.string.nav_dashboard), Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
            NavTab(Routes.STATS, stringResource(R.string.nav_stats), Icons.Filled.BarChart, Icons.Outlined.BarChart),
            NavTab(Routes.EVENINGS, stringResource(R.string.nav_evenings), Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
            NavTab(Routes.CATALOG, stringResource(R.string.nav_catalog), Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
          )

        val isSettingsRoute = currentRoute == Routes.SETTINGS

        if (isSettingsRoute) {
          SettingsScreen(
            uiState = uiState,
            onBack = { navController.popBackStack() },
            onExportExcel = { viewModel.openExportOptions(forBackupBeforeImport = false) },
            onImportExcel = { importPicker.launch(xlsxMimeTypes) },
            onChangeMinMatches = { viewModel.setMinMatchesForTrophies(it) },
            onCheckForUpdates = { viewModel.checkForUpdates() },
            onDownloadUpdate = { release, onReady -> viewModel.downloadUpdate(release, onReady) },
            onCancelUpdateDownload = { release -> viewModel.cancelUpdateDownload(release) },
            onCanInstallUpdates = { viewModel.canInstallUpdates() },
            onBuildUnknownSourcesIntent = { viewModel.buildUnknownSourcesSettingsIntent() },
            onBuildInstallApkIntent = { file -> viewModel.buildInstallApkIntent(file) },
            onShowError = { msg -> viewModel.showErrorMessage(msg) },
          )
        } else {
          BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
              if (useRail) {
                NavigationRail(containerColor = SlateSurface) {
                  Spacer(modifier = Modifier.weight(0.1f))
                  tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationRailItem(
                      selected = selected,
                      onClick = {
                        navController.navigate(tab.route) {
                          popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                          launchSingleTop = true
                          restoreState = true
                        }
                      },
                      icon = {
                        Icon(
                          imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                          contentDescription = tab.label,
                        )
                      },
                      label = { Text(tab.label) },
                      colors =
                        NavigationRailItemDefaults.colors(
                          selectedIconColor = AmberGold,
                          selectedTextColor = AmberGold,
                          indicatorColor = AmberContainer,
                        ),
                    )
                  }
                  Spacer(modifier = Modifier.weight(1f))
                }
              }

              Scaffold(
                containerColor = ObsidianBg,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                  TopAppBar(
                    title = {
                      if (currentRoute == Routes.DASHBOARD) {
                        Row(verticalAlignment = Alignment.Bottom) {
                          Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                          )
                          Spacer(modifier = Modifier.width(6.dp))
                          Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style =
                              MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily
                              ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp),
                          )
                        }
                      } else {
                        Text(
                          text =
                            when (currentRoute) {
                              Routes.STATS -> "Statistiche"
                              Routes.EVENINGS -> "Serate"
                              Routes.CATALOG -> "Catalogo"
                              else -> stringResource(R.string.app_name)
                            },
                          style = MaterialTheme.typography.headlineSmall,
                        )
                      }
                    },
                    actions = {
                      IconButton(
                        onClick = { navController.navigate(Routes.SETTINGS) },
                        modifier = Modifier.testTag("settings_icon_button"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Settings,
                          contentDescription = stringResource(R.string.action_settings),
                        )
                      }
                    },
                    colors =
                      TopAppBarDefaults.topAppBarColors(
                        containerColor = ObsidianBg,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                      ),
                  )
                },
                bottomBar = {
                  if (!useRail) {
                    NavigationBar(containerColor = SlateSurface) {
                      tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                          selected = selected,
                          onClick = {
                            navController.navigate(tab.route) {
                              popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                              }
                              launchSingleTop = true
                              restoreState = true
                            }
                          },
                          icon = {
                            Icon(
                              imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                              contentDescription = tab.label,
                            )
                          },
                          label = { Text(tab.label) },
                          colors =
                            NavigationBarItemDefaults.colors(
                              selectedIconColor = AmberGold,
                              selectedTextColor = AmberGold,
                              indicatorColor = AmberContainer,
                            ),
                        )
                      }
                    }
                  }
                },
                floatingActionButton = {
                  ExtendedFloatingActionButton(
                    onClick = {
                      editingMatch = null
                      initialEveningTarget = null
                      isMatchEditorOpen = true
                    },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.action_new_match)) },
                    containerColor = AmberGold,
                    contentColor = OnAmber,
                    modifier = Modifier.testTag("fab_new_match"),
                  )
                },
              ) { innerPadding ->
                NavHost(
                  navController = navController,
                  startDestination = Routes.DASHBOARD,
                  modifier = Modifier.fillMaxSize().padding(innerPadding),
                ) {
                  composable(Routes.DASHBOARD) {
                    DashboardScreen(
                      uiState = uiState,
                      onEditMatch = { match ->
                        editingMatch = match
                        initialEveningTarget = null
                        isMatchEditorOpen = true
                      },
                    )
                  }
                  composable(Routes.STATS) {
                    StatsScreen(
                      uiState = uiState,
                      onSelectH2H = { a, b -> viewModel.selectHeadToHeadPlayers(a, b) },
                      onOpenEveningsFiltered = { playerId, gameId ->
                        viewModel.openEveningsWithFilter(playerId, gameId)
                        navController.navigate(Routes.EVENINGS) {
                          popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                          }
                          launchSingleTop = true
                          restoreState = true
                        }
                      },
                    )
                  }
                  composable(Routes.EVENINGS) {
                    EveningsScreen(
                      evenings = uiState.evenings,
                      games = uiState.games,
                      players = uiState.players,
                      selectedGameId = uiState.eveningFilterGameId,
                      selectedPlayerIds = uiState.eveningFilterPlayerIds,
                      onSelectGame = { viewModel.setEveningGameFilter(it) },
                      onSetPlayers = { viewModel.setEveningPlayerFilters(it) },
                      onClearFilters = { viewModel.clearEveningFilters() },
                      onEditMatch = { match ->
                        editingMatch = match
                        initialEveningTarget = null
                        isMatchEditorOpen = true
                      },
                      onAddMatchToEvening = { eveningCode ->
                        editingMatch = null
                        initialEveningTarget = MatchTargetEvening.ExistingOrEnd(eveningCode)
                        isMatchEditorOpen = true
                      },
                      onInsertEveningBefore = { eveningCode ->
                        editingMatch = null
                        initialEveningTarget = MatchTargetEvening.InsertBefore(eveningCode)
                        isMatchEditorOpen = true
                      },
                      onInsertEveningAfter = { eveningCode ->
                        editingMatch = null
                        initialEveningTarget = MatchTargetEvening.InsertAfter(eveningCode)
                        isMatchEditorOpen = true
                      },
                    )
                  }
                  composable(Routes.CATALOG) {
                    CatalogScreen(
                      uiState = uiState,
                      onAddGame = { viewModel.addGame(it) },
                      onRenameGame = { id, name -> viewModel.renameGame(id, name) },
                      onAddPlayer = { viewModel.addPlayer(it) },
                      onRenamePlayer = { id, name -> viewModel.renamePlayer(id, name) },
                      onUpdatePlayerColor = { id, hex -> viewModel.updatePlayerColor(id, hex) },
                    )
                  }
                  composable(Routes.SETTINGS) {
                    // Handled at outer level so BottomBar/FAB stay hidden cleanly
                  }
                }
              }
            }
          }
        }
      }
    }

    if (isMatchEditorOpen) {
      MatchEditorSheet(
        editingMatch = editingMatch,
        initialEveningTarget = initialEveningTarget,
        existingMatches = uiState.matches,
        games = uiState.games,
        players = uiState.players,
        onAddGame = { name, cb -> viewModel.addGame(name, cb) },
        onAddPlayer = { name, cb -> viewModel.addPlayer(name, cb) },
        onSave = { id, target, gameId, notes, participants ->
          viewModel.saveMatch(id, target, gameId, notes, participants) {
            isMatchEditorOpen = false
            editingMatch = null
            initialEveningTarget = null
          }
        },
        onDelete = { id, code -> viewModel.deleteMatch(id, code) },
        onDismiss = {
          isMatchEditorOpen = false
          editingMatch = null
          initialEveningTarget = null
        },
      )
    }

    if (uiState.showExportOptionsDialog) {
      ExportOptionsDialog(
        excelHistory = uiState.excelHistory,
        isBackupForImport = uiState.pendingImportAfterBackup,
        onOverwriteLastFile = { viewModel.overwriteLastKnownFile() },
        onPickExistingFileToOverwrite = { overwriteExistingPicker.launch(xlsxMimeTypes) },
        onCreateNewFile = {
          val defaultName =
            if (uiState.pendingImportAfterBackup) "BoardLog_backup.xlsx" else "BoardLog.xlsx"
          createNewExcelPicker.launch(defaultName)
        },
        onDismiss = { viewModel.dismissExportOptions() },
      )
    } else {
      uiState.pendingImportPreview?.let { preview ->
        ExcelImportPreviewDialog(
          preview = preview,
          hasExistingData = uiState.hasData,
          existingMatchesCount = uiState.matches.size,
          onBackupFirst = { viewModel.openExportOptions(forBackupBeforeImport = true) },
          onConfirmOverwrite = { viewModel.confirmImportNow() },
          onDismiss = { viewModel.dismissImportPreview() },
        )
      }
    }

    uiState.errorMessage?.let { error ->
      AlertDialog(
        onDismissRequest = { viewModel.clearError() },
        containerColor = SlateSurface,
        title = { Text("Attenzione") },
        text = { Text(error) },
        confirmButton = {
          TextButton(onClick = { viewModel.clearError() }) { Text("OK") }
        },
      )
    }

    if (uiState.isBusy) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(ObsidianBg.copy(alpha = 0.55f)),
      ) {
        CircularProgressIndicator(color = AmberGold)
      }
    }
  }
}
