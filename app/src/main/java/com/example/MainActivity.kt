package com.example

import android.Manifest
import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.service.EdithAssistantService
import com.example.ui.EdithViewModel
import com.example.ui.screens.HudScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SystemScreen
import com.example.ui.theme.EdithDarkNavy
import com.example.ui.theme.EdithEmerald
import com.example.ui.theme.EdithTextPrimary
import com.example.ui.theme.EdithTextSecondary
import com.example.ui.theme.EdithTheme
import com.example.ui.theme.EdithVoidBlack
import com.example.voice.WakeWordMode

object EdithRoutes {
    const val HUD = "hud"
    const val MEMORY = "memory"
    const val SYSTEM = "system"
    const val SETTINGS = "settings"
}

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {

    private val wakeTriggerNonce = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE Compose UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        if (intent?.getBooleanExtra(EdithAssistantService.EXTRA_WAKE_TRIGGERED, false) == true) {
            wakeTriggerNonce.intValue++
        }

        setContent {
            EdithTheme {
                EdithRootApp(
                    viewModel = viewModel(factory = EdithViewModel.factory(application)),
                    wakeTriggerNonce = wakeTriggerNonce.intValue
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EdithAssistantService.EXTRA_WAKE_TRIGGERED, false)) {
            wakeTriggerNonce.intValue++
        }
    }
}

@Composable
private fun EdithRootApp(
    viewModel: EdithViewModel,
    wakeTriggerNonce: Int
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: EdithRoutes.HUD

    LaunchedEffect(wakeTriggerNonce) {
        if (wakeTriggerNonce > 0 && currentRoute != EdithRoutes.HUD) {
            navController.navigate(EdithRoutes.HUD) {
                popUpTo(EdithRoutes.HUD) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val lastErrorMessage by viewModel.lastErrorMessage.collectAsStateWithLifecycle()
    val isFlashlightOn by viewModel.isFlashlightOn.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val selectedVoiceLabel by viewModel.selectedVoiceLabel.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemStatus()
                viewModel.ensureServiceStartedIfPermitted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemStatus()
        viewModel.ensureServiceStartedIfPermitted()
    }

    val startupPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshSystemStatus()
        viewModel.ensureServiceStartedIfPermitted()
    }

    // Automatically request Microphone + Android 13 Notification permission on first launch
    LaunchedEffect(Unit) {
        val needed = mutableListOf<String>()
        if (!permissions.hasMic) needed.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.hasNotifications) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) {
            startupPermissionsLauncher.launch(needed.toTypedArray())
        } else {
            viewModel.ensureServiceStartedIfPermitted()
        }
    }

    val tabs = listOf(
        NavTab(EdithRoutes.HUD, "HUD", Icons.Default.GraphicEq),
        NavTab(EdithRoutes.MEMORY, "Memory", Icons.Default.Memory),
        NavTab(EdithRoutes.SYSTEM, "System", Icons.Default.Tune),
        NavTab(EdithRoutes.SETTINGS, "Config", Icons.Default.Settings)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = EdithVoidBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = EdithDarkNavy,
                        contentColor = EdithTextPrimary
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (currentRoute != tab.route) {
                                        navController.navigate(tab.route) {
                                            popUpTo(EdithRoutes.HUD) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(tab.icon, contentDescription = tab.label)
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EdithVoidBlack,
                                    selectedTextColor = EdithEmerald,
                                    indicatorColor = EdithEmerald,
                                    unselectedIconColor = EdithTextSecondary,
                                    unselectedTextColor = EdithTextSecondary
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = EdithDarkNavy,
                        contentColor = EdithTextPrimary
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (currentRoute != tab.route) {
                                        navController.navigate(tab.route) {
                                            popUpTo(EdithRoutes.HUD) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EdithVoidBlack,
                                    selectedTextColor = EdithEmerald,
                                    indicatorColor = EdithEmerald,
                                    unselectedIconColor = EdithTextSecondary,
                                    unselectedTextColor = EdithTextSecondary
                                ),
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = EdithRoutes.HUD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(EdithRoutes.HUD) {
                        HudScreen(
                            telemetry = telemetry,
                            profile = profile,
                            isOnline = isOnline,
                            isFlashlightOn = isFlashlightOn,
                            permissions = permissions,
                            conversations = conversations,
                            pendingConfirmation = pendingConfirmation,
                            lastErrorMessage = lastErrorMessage,
                            onToggleMonitoring = viewModel::toggleListening,
                            onRequestMicPermission = {
                                singlePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onConfirmPending = viewModel::confirmPending,
                            onCancelPending = viewModel::cancelPending,
                            onSelectAlternativeContact = viewModel::selectAlternativeContact,
                            onSubmitTextCommand = viewModel::submitTypedCommand,
                            onToggleFlashlight = viewModel::toggleFlashlight,
                            onDismissError = viewModel::dismissError
                        )
                    }

                    composable(EdithRoutes.MEMORY) {
                        MemoryScreen(
                            profile = profile,
                            memories = memories,
                            reminders = reminders,
                            onAddMemory = viewModel::addMemory,
                            onUpdateMemory = viewModel::updateMemory,
                            onDeleteMemory = viewModel::deleteMemory,
                            onUpdateIdentity = { name, addr, lang ->
                                viewModel.updateProfile(
                                    preferredName = name,
                                    preferredAddress = addr,
                                    preferredLanguage = lang,
                                    wakeWordMode = WakeWordMode.fromStorage(profile.wakeWordMode),
                                    followUpTimeoutSec = profile.followUpTimeoutSec,
                                    voiceResponseEnabled = profile.voiceResponseEnabled,
                                    earconEnabled = profile.earconEnabled,
                                    lowRamMode = profile.lowRamMode
                                )
                            },
                            onToggleReminder = viewModel::toggleReminder,
                            onDeleteReminder = viewModel::deleteReminder
                        )
                    }

                    composable(EdithRoutes.SYSTEM) {
                        SystemScreen(
                            permissions = permissions,
                            telemetry = telemetry,
                            isFlashlightOn = isFlashlightOn,
                            installedApps = installedApps,
                            onRequestPermission = { perm -> singlePermissionLauncher.launch(perm) },
                            onOpenNotificationListenerSettings = viewModel::openNotificationListenerSettings,
                            onOpenBatterySettings = viewModel::openBatterySettings,
                            onToggleFlashlight = viewModel::toggleFlashlight,
                            onStartWakeEnrollment = viewModel::startWakeWordEnrollment,
                            onClearWakeEnrollment = viewModel::clearEnrolledWakeModel,
                            onLaunchApp = viewModel::launchInstalledApp
                        )
                    }

                    composable(EdithRoutes.SETTINGS) {
                        SettingsScreen(
                            profile = profile,
                            selectedVoiceLabel = selectedVoiceLabel,
                            isServiceRunning = telemetry.isServiceRunning,
                            onUpdateProfile = { mode, followUpSec, voiceEnabled, earconEnabled, lowRamMode ->
                                viewModel.updateProfile(
                                    preferredName = profile.preferredName,
                                    preferredAddress = profile.preferredAddress,
                                    preferredLanguage = profile.preferredLanguage,
                                    wakeWordMode = mode,
                                    followUpTimeoutSec = followUpSec,
                                    voiceResponseEnabled = voiceEnabled,
                                    earconEnabled = earconEnabled,
                                    lowRamMode = lowRamMode
                                )
                            },
                            onTestFemaleVoice = viewModel::testFemaleVoice,
                            onStopService = viewModel::stopBackgroundService,
                            onClearHistory = viewModel::clearConversationHistory
                        )
                    }
                }
            }
        }
    }
}
