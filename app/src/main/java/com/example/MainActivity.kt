package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InspectorScreen
import com.example.ui.screens.ProfilesScreen
import com.example.ui.theme.JantitTunnelTheme
import com.example.ui.viewmodel.VpnUiEvent
import com.example.ui.viewmodel.VpnViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object TunnelRoute

@Serializable data object ProfilesRoute

@Serializable data object InspectorRoute

private data class NavDestinationItem<T : Any>(
  val route: T,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: VpnViewModel = viewModel()
      val darkMode by viewModel.darkMode.collectAsStateWithLifecycle()

      JantitTunnelTheme(darkTheme = darkMode) {
        JantitTunnelApp(
          viewModel = viewModel,
          darkMode = darkMode,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JantitTunnelApp(
  viewModel: VpnViewModel,
  darkMode: Boolean,
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val vpnPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
      viewModel.onVpnPermissionResult(
        context = context,
        granted = result.resultCode == Activity.RESULT_OK,
      )
    }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
      // Proceed with VPN start even if notifications are denied
      viewModel.onConnectToggleClicked(context)
    }

  val handleConnectClick = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
      PackageManager.PERMISSION_GRANTED
    ) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      viewModel.onConnectToggleClicked(context)
    }
  }

  LaunchedEffect(Unit) {
    viewModel.uiEvents.collect { event ->
      when (event) {
        VpnUiEvent.RequestVpnPermission -> {
          val prepareIntent = VpnService.prepare(context)
          if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
          } else {
            viewModel.onVpnPermissionResult(context, granted = true)
          }
        }
        is VpnUiEvent.ShowMessage -> {
          snackbarHostState.showSnackbar(event.message)
        }
      }
    }
  }

  val navItems = remember {
    listOf(
      NavDestinationItem(
        route = TunnelRoute,
        label = "Tunnel",
        selectedIcon = Icons.Filled.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_tunnel",
      ),
      NavDestinationItem(
        route = ProfilesRoute,
        label = "Profiles",
        selectedIcon = Icons.Filled.Dns,
        unselectedIcon = Icons.Outlined.Dns,
        testTag = "nav_profiles",
      ),
      NavDestinationItem(
        route = InspectorRoute,
        label = "Inspector",
        selectedIcon = Icons.Filled.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        testTag = "nav_inspector",
      ),
    )
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = backStackEntry?.destination

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        CenterAlignedTopAppBar(
          title = {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
            )
          },
          actions = {
            IconButton(
              onClick = viewModel::toggleDarkTheme,
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("theme_toggle_button"),
            ) {
              Icon(
                imageVector = if (darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                contentDescription = if (darkMode) "Switch to light theme" else "Switch to dark theme",
              )
            }
          },
          colors =
            TopAppBarDefaults.centerAlignedTopAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
              titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
        )
      },
      bottomBar = {
        if (!useNavRail) {
          NavigationBar(
            windowInsets = WindowInsets.navigationBars,
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            navItems.forEach { item ->
              val selected =
                currentDestination?.hierarchy?.any { it.hasRoute(item.route::class) } == true
              NavigationBarItem(
                selected = selected,
                onClick = {
                  navController.navigate(item.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                      saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier =
          Modifier
            .fillMaxSize()
            .padding(innerPadding),
      ) {
        if (useNavRail) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            navItems.forEach { item ->
              val selected =
                currentDestination?.hierarchy?.any { it.hasRoute(item.route::class) } == true
              NavigationRailItem(
                selected = selected,
                onClick = {
                  navController.navigate(item.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                      saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = TunnelRoute,
          modifier = Modifier.weight(1f),
        ) {
          composable<TunnelRoute> {
            DashboardScreen(
              uiState = uiState,
              onConnectToggle = handleConnectClick,
              onSaveBugHost = { sni, host, reconnect ->
                viewModel.updateBugHost(sni, host, reconnect, context)
              },
              onMeasurePing = { viewModel.measureLatency(context) },
              onNavigateProfiles = {
                navController.navigate(ProfilesRoute) {
                  popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                  }
                  launchSingleTop = true
                  restoreState = true
                }
              },
            )
          }

          composable<ProfilesRoute> {
            ProfilesScreen(
              uiState = uiState,
              onSelectProfile = { id -> viewModel.selectProfile(id, context) },
              onSaveProfile = viewModel::saveProfile,
              onDeleteProfile = viewModel::deleteProfile,
              onImportUri = viewModel::importVlessUri,
              onResetDefault = viewModel::resetDefaultProfile,
              onBypassLanChanged = viewModel::setBypassLan,
              onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )
          }

          composable<InspectorRoute> {
            InspectorScreen(
              uiState = uiState,
              onClearLogs = viewModel::clearLogs,
              onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            )
          }
        }
      }
    }
  }
}
