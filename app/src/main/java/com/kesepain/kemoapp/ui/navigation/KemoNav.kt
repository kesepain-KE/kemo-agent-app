package com.kesepain.kemoapp.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.WindowManager
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kesepain.kemoapp.AppUiState
import com.kesepain.kemoapp.MainViewModel
import com.kesepain.kemoapp.UiMessageType
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.JsonRecord
import com.kesepain.kemoapp.ui.components.records
import com.kesepain.kemoapp.ui.components.stringItems
import com.kesepain.kemoapp.ui.screens.chat.ChatScreen
import com.kesepain.kemoapp.ui.screens.chat.HistoryDrawer
import com.kesepain.kemoapp.ui.screens.chat.HistoryActions
import com.kesepain.kemoapp.ui.screens.chat.HistoryUi
import com.kesepain.kemoapp.ui.screens.chat.PhoneChatControls
import com.kesepain.kemoapp.ui.screens.chat.PhoneDrawerLinks
import com.kesepain.kemoapp.ui.screens.chat.PhoneDrawerShortcut
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeScreen
import com.kesepain.kemoapp.ui.screens.connect.ConnectScreen
import com.kesepain.kemoapp.ui.screens.config.AgentConfigScreen
import com.kesepain.kemoapp.ui.screens.config.UserConfigDraft
import com.kesepain.kemoapp.ui.screens.config.reasoningEffortOptions
import com.kesepain.kemoapp.ui.screens.files.FilesScreen
import com.kesepain.kemoapp.ui.screens.files.FileActions
import com.kesepain.kemoapp.ui.screens.modules.ModulesScreen
import com.kesepain.kemoapp.ui.screens.settings.APP_EASTER_EGG_ROUTE
import com.kesepain.kemoapp.ui.screens.settings.AppAboutScreen
import com.kesepain.kemoapp.ui.screens.settings.AppEasterEggScreen
import com.kesepain.kemoapp.ui.screens.settings.AppSettingsScreen
import com.kesepain.kemoapp.ui.screens.settings.ModelsScreen
import com.kesepain.kemoapp.ui.screens.settings.NotificationsScreen
import com.kesepain.kemoapp.ui.screens.settings.ProfileScreen
import com.kesepain.kemoapp.ui.screens.settings.SettingsScreen
import com.kesepain.kemoapp.ui.screens.settings.SecurityScreen
import com.kesepain.kemoapp.ui.screens.settings.VersionScreen
import com.kesepain.kemoapp.ui.screens.settings.settingsLinks
import com.kesepain.kemoapp.ui.screens.status.StatusScreen
import com.kesepain.kemoapp.ui.screens.status.TokenUsagePanel
import com.kesepain.kemoapp.ui.screens.tasks.TasksScreen
import com.kesepain.kemoapp.ui.theme.LocalPhoneDesign
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private data class Tab(val route: String, val label: Int, val icon: ImageVector)
private val tabs = listOf(
    Tab("chat", R.string.tab_chat, Icons.Default.ChatBubbleOutline),
    Tab("tasks", R.string.tab_tasks, Icons.Default.CheckCircleOutline),
    Tab("files", R.string.tab_files, Icons.Default.Folder),
    Tab("modules", R.string.tab_modules, Icons.Default.Apps),
    Tab("profile", R.string.tab_profile, Icons.Default.PersonOutline),
)

@Composable
fun KemoNav(state: AppUiState, viewModel: MainViewModel, initialTask: Boolean = false, onLanguageChanged: (String) -> Unit) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val pendingKeys by viewModel.pendingKeys.collectAsState()
    val appAbout by viewModel.appAbout.collectAsState()
    val view = LocalView.current
    val window = view.context.findActivity()?.window
    var editingAccountId by remember { mutableStateOf<String?>(null) }
    var pendingForcedAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route.orEmpty()
    val immersive = route == APP_EASTER_EGG_ROUTE
    val mainRoute = tabs.any { it.route == route }
    val phone = LocalPhoneDesign.current
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var workbenchSection by rememberSaveable {
        mutableStateOf(if (initialTask) WorkbenchSection.Plans else WorkbenchSection.Overview)
    }
    var widgetOpened by rememberSaveable { mutableStateOf(false) }
    val currentAccount = state.preferences.accounts.firstOrNull { it.id == state.preferences.currentAccountId }
    val openDrawer: () -> Unit = {
        focus.clearFocus(force = true)
        scope.launch { drawer.open() }
    }
    val openWorkbench: (WorkbenchSection) -> Unit = { section ->
        workbenchSection = section
        navController.navigate("workbench") { launchSingleTop = true }
    }
    LaunchedEffect(route) {
        if (phone && initialTask && route == "chat" && !widgetOpened) {
            widgetOpened = true
            openWorkbench(WorkbenchSection.Plans)
        }
    }
    val backgroundActive = state.preferences.themeBackgroundUri.isNotBlank()
    val reasoning = remember(state.agentConfig, state.modelCapabilities) {
        reasoningEffortOptions(state.agentConfig, state.modelCapabilities)
    }
    val phoneChat = if (phone) {
        val models = remember(state.models) {
            val records = state.models.records("models", "items", "data")
            (records.map { it.text("id", "name", "model") } + state.models.stringItems("models", "items", "data"))
                .filter(String::isNotBlank).distinct()
        }
        val selected = remember(state.models) {
            (state.models as? JsonObject)?.let(::JsonRecord)?.text("current_model", "selected_model").orEmpty()
                .ifBlank {
                    state.models.records("models", "items", "data")
                        .firstOrNull { it.boolean("selected", "current", "active") == true }
                        ?.text("id", "name", "model").orEmpty()
                }
        }
        PhoneChatControls(
            model = reasoning.model.ifBlank { selected },
            models = models,
            activeRunId = state.activeRunId,
            modelsLoading = "refresh:models" in pendingKeys,
            available = state.configured,
            busy = state.busy || "model" in pendingKeys,
            onOpenDrawer = openDrawer,
            onOpenReference = { openWorkbench(WorkbenchSection.Reference) },
            onLoadModels = { viewModel.loadModels() },
            onSelectModel = viewModel::selectModel,
        )
    } else null
    LaunchedEffect(state.agentConfig) {
        val draft = UserConfigDraft.from(state.agentConfig)
        if (draft.providerType.equals("kemo", ignoreCase = true) && draft.model.isNotBlank()) {
            viewModel.loadModelCapabilities(draft.model)
        }
    }
    LaunchedEffect(route) { if (route != "connect") editingAccountId = null }
    DisposableEffect(route, window) {
        window?.setSoftInputMode(
            if (route == "chat") WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            else WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
        )
        onDispose { }
    }
    if (immersive && window != null) {
        DisposableEffect(window, view) {
            val bars = WindowInsetsCompat.Type.systemBars()
            val controller = WindowCompat.getInsetsController(window, view)
            val previousBehavior = controller.systemBarsBehavior
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(bars)
            onDispose {
                controller.show(bars)
                controller.systemBarsBehavior = previousBehavior
            }
        }
    }
    LaunchedEffect(Unit) { viewModel.loadDashboard() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { message ->
            when (message.type) {
                UiMessageType.Success -> haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                UiMessageType.Error -> haptic.performHapticFeedback(HapticFeedbackType.Reject)
                UiMessageType.Info -> Unit
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message.text,
                duration = if (message.type == UiMessageType.Error) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        }
    }
    val navigateToChat: () -> Unit = {
        navController.navigate("chat") {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = false
            }
            launchSingleTop = true
            restoreState = false
        }
    }
    val pendingForcedAccount = state.preferences.accounts.firstOrNull { it.id == pendingForcedAccountId }
    if (pendingForcedAccount != null) {
        AlertDialog(
            onDismissRequest = { pendingForcedAccountId = null },
            title = { Text(stringResource(R.string.feedback_account_switch_force_title)) },
            text = { Text(stringResource(R.string.feedback_account_switch_force_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val accountId = pendingForcedAccount.id
                        pendingForcedAccountId = null
                        if (viewModel.switchAccount(accountId, force = true)) navigateToChat()
                    },
                ) {
                    Text(stringResource(R.string.feedback_account_switch_force_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingForcedAccountId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    val onOpenPage: (String) -> Unit = { destination ->
        if (destination == "agent-config" && state.configured) viewModel.loadAgentConfig()
        navController.navigate(destination)
    }
    val onLockApp = if (state.localPasswordConfigured) viewModel::lock else null
    val openFromDrawer: (String) -> Unit = { destination ->
        navController.navigate(destination) {
            popUpTo("chat")
            launchSingleTop = true
        }
    }
    val historyUi = HistoryUi(
        state.conversations, state.historyQuery, state.historyIssue, "refresh:history" in pendingKeys,
        state.preferences.historyMarks, state.preferences.currentAccountId,
        available = state.configured, allowChanges = state.configured && !state.streaming && !state.busy,
    )
    val historyActions = HistoryActions(
        load = viewModel::loadConversations,
        select = { sessionId ->
            viewModel.switchConversation(sessionId)
            if (route != "chat") navigateToChat()
        },
        delete = viewModel::deleteConversation,
        deleteAll = viewModel::deleteAllConversations,
        rename = viewModel::renameConversation,
        mark = viewModel::toggleHistoryMark,
    )
    val fileActions = FileActions(
        pendingKeys, viewModel::previewFile, viewModel::downloadFile, viewModel::changeFile, viewModel::reportCopied,
    )
    val fileBrowser: @Composable () -> Unit = {
        FilesScreen(
            state.uploadFiles, state.generatedFiles, pendingKeys, state.error,
            viewModel::loadFiles, viewModel::uploadFile, fileActions,
            accountId = state.preferences.currentAccountId, available = state.configured,
        )
    }
    val scaffold: @Composable () -> Unit = {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp
        val contentMaxWidth = 960.dp
        val navigationContainer = if (backgroundActive) {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.82f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }
        Scaffold(
            containerColor = when {
                !backgroundActive -> MaterialTheme.colorScheme.surface
                phone -> MaterialTheme.colorScheme.background
                else -> Color.Transparent
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
            // Let the chat drawer render behind the status bar. ChatScreen applies the safe inset to
            // its actual content, while the drawer sheet and scrim remain truly edge-to-edge.
            contentWindowInsets = if (route == "chat" || immersive) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (mainRoute && !phone && !useNavigationRail) NavigationBar(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = navigationContainer,
                ) {
                    Spacer(Modifier.width(16.dp))
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { navController.navigate(tab.route) { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (mainRoute && !phone && useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = navigationContainer,
                    ) {
                        Spacer(Modifier.weight(1f))
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                selected = route == tab.route,
                                onClick = { navController.navigate(tab.route) { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                                icon = { Icon(tab.icon, null) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
                Column(
                    // ModalNavigationDrawer positions its closed sheet just outside its own
                    // bounds. On a large screen the navigation rail shifts this content host
                    // to the right, so without clipping a strip of the closed history sheet can
                    // leak behind the rail. Keep route overlays inside the content pane.
                    modifier = Modifier.weight(1f).fillMaxHeight().clipToBounds(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (phone && !immersive && route.isNotEmpty() && route !in setOf("chat", "workbench", "app-about")) {
                        PhonePageHeader(
                            stringResource(phonePageTitle(route)),
                            onBack = { navController.popBackStack() },
                            onDrawer = if (route in setOf("cron", "status", "modules", "knowledge")) openDrawer else null,
                        )
                    }
                    NavHost(
                        navController,
                        startDestination = if (initialTask && !phone) "tasks" else "chat",
                        // The chat host must span the entire pane beside the navigation rail.
                        // Constraining the NavHost itself left an extra vertical "window" on
                        // both sides and also confined the history drawer/scrim to the centered
                        // 1120 dp area. Chat already controls the readable width of its own
                        // bubbles, so let its canvas and overlays use the full tablet pane.
                        modifier = if (route == "chat" || route == "workbench" || immersive) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.fillMaxHeight().widthIn(max = contentMaxWidth)
                        },
                    ) {
            composable("chat") {
                key(state.preferences.currentAccountId) {
                    ChatScreen(
                        state.chatEntries,
                        historyUi,
                        historyActions,
                        state.status,
                        state.streaming,
                        state.chatClosed,
                        reasoning.selected,
                        reasoning.options,
                        reasoning.available,
                        "reasoning-effort" in pendingKeys || "refresh:model-capabilities" in pendingKeys,
                        viewModel::setReasoningEffort,
                        viewModel::sendChat,
                        viewModel::newConversation,
                        viewModel::clearConversation,
                        viewModel::retryLastResponse,
                        viewModel::compressConversation,
                        viewModel::saveAndNewConversation,
                        viewModel::reportCopied,
                        state.pendingChatAttachments,
                        state.chatAttachmentUploading,
                        state.guidanceSubmitting,
                        state.chatStopping,
                        viewModel::addChatAttachment,
                        viewModel::removeChatAttachment,
                        viewModel::stopChat,
                        viewModel::loadChatMedia,
                        viewModel::loadChatAttachment,
                        fileActions,
                        phone = phoneChat,
                        sessionId = state.chatSessionId,
                    )
                }
            }
            composable("tasks") {
                TasksScreen(
                    state.tasks, state.cron, pendingKeys, viewModel::loadTasks, viewModel::readCronDetail,
                    canRefresh = state.configured, cronIssue = state.cronIssue,
                )
            }
            composable("cron") {
                LaunchedEffect(state.preferences.currentAccountId, state.configured) {
                    if (state.configured) viewModel.loadCron()
                }
                TasksScreen(
                    null, state.cron, pendingKeys, viewModel::loadCron, viewModel::readCronDetail,
                    showPlans = false, canRefresh = state.configured, cronIssue = state.cronIssue,
                )
            }
            composable("status") {
                LaunchedEffect(state.preferences.currentAccountId, state.configured) {
                    if (state.configured) viewModel.loadStatus()
                }
                StatusScreen(state.status, "refresh:status" in pendingKeys, viewModel::loadStatus, canRefresh = state.configured)
            }
            composable("modules") {
                key(state.preferences.currentAccountId) {
                    ModulesScreen(
                        state.expands, state.senses, state.expandsIssue, state.sensesIssue,
                        "refresh:modules" in pendingKeys, viewModel::loadModules, available = state.configured,
                    )
                }
            }
            composable("files") { fileBrowser() }
            composable("knowledge") {
                KnowledgeScreen(
                    value = state.knowledge,
                    issue = state.knowledgeIssue,
                    loading = "refresh:knowledge" in pendingKeys,
                    accountId = state.preferences.currentAccountId,
                    onRefresh = viewModel::loadKnowledge,
                    actions = fileActions,
                    available = state.configured,
                )
            }
            composable("workbench") {
                PhoneWorkbench(
                    section = workbenchSection,
                    onSection = { workbenchSection = it },
                    onBack = { navController.popBackStack() },
                    onDrawer = openDrawer,
                ) {
                    when (workbenchSection) {
                        WorkbenchSection.Overview -> {
                            LaunchedEffect(state.configured) {
                                if (state.configured) {
                                    viewModel.loadCron()
                                    viewModel.loadStatus()
                                }
                            }
                            TasksScreen(
                                null, state.cron, pendingKeys,
                                onRefresh = { viewModel.loadCron(); viewModel.loadStatus() },
                                readCron = viewModel::readCronDetail,
                                showPlans = false,
                                canRefresh = state.configured,
                                cronIssue = state.cronIssue,
                            ) {
                                TokenUsagePanel(state.status, showMissing = true)
                            }
                        }
                        WorkbenchSection.Plans -> {
                            LaunchedEffect(state.configured) { if (state.configured) viewModel.loadTasks() }
                            TasksScreen(
                                state.tasks, null, pendingKeys, viewModel::loadTasks, viewModel::readCronDetail,
                                showScheduled = false,
                                canRefresh = state.configured,
                            ) {
                                PhoneDeviceLink { onOpenPage("app-settings") }
                            }
                        }
                        WorkbenchSection.Files -> fileBrowser()
                        WorkbenchSection.Reference -> PhoneReferenceSection(state, onOpenPage)
                        WorkbenchSection.Settings -> {
                            LaunchedEffect(state.preferences.currentAccountId, state.configured) {
                                if (state.configured && state.versions == null) viewModel.loadFrameworkVersion()
                            }
                            PhoneConfigSection(state.preferences.notifications, state.versions, onOpenPage, onLockApp)
                        }
                    }
                }
            }
            composable("profile") {
                LaunchedEffect(state.preferences.currentAccountId, state.configured, phone) {
                    if (state.configured) {
                        viewModel.loadProfileAvatar()
                        if (!phone && state.versions == null) viewModel.loadFrameworkVersion()
                    }
                }
                ProfileScreen(
                    state.preferences.accounts, state.preferences.currentAccountId,
                    state.configured,
                    state.avatarBytes,
                    MainViewModel.ACCOUNT_TRANSFER_IMPORT_KEY in pendingKeys,
                    MainViewModel.ACCOUNT_TRANSFER_EXPORT_KEY in pendingKeys,
                    onSwitch = { accountId ->
                        if (viewModel.accountSwitchRequiresConfirmation(accountId)) {
                            pendingForcedAccountId = accountId
                        } else if (viewModel.switchAccount(accountId)) {
                            navigateToChat()
                        }
                    },
                    onEdit = { accountId ->
                        viewModel.clearError()
                        editingAccountId = accountId
                        navController.navigate("connect")
                    },
                    onDelete = viewModel::deleteAccount,
                    onAdd = {
                        viewModel.clearError()
                        editingAccountId = null
                        navController.navigate("connect")
                    },
                    onImport = viewModel::importAccount,
                    onExport = viewModel::exportAccount,
                    connectionIssue = state.connectionIssue,
                    connectionCheckMessage = state.connectionCheckMessage,
                    checkingConnection = "check:connection" in pendingKeys,
                    onCheckConnection = viewModel::checkCurrentConnection,
                    footer = {
                        if (!phone) settingsLinks(phone = false, state.preferences.notifications, state.versions, onOpenPage, onLockApp)
                    },
                )
            }
            composable("settings") {
                SettingsScreen(
                    state.preferences, viewModel::setTheme, viewModel::setTone, onLanguageChanged,
                    viewModel::setDynamicColor,
                    viewModel::setThemeBackground,
                    viewModel::resetTheme,
                )
            }
            composable("app-settings") {
                AppSettingsScreen(state.preferences.downloadDirectoryUri, viewModel::setDownloadDirectoryUri)
            }
            composable("notifications") {
                NotificationsScreen(state.preferences.notifications, viewModel::setNotifications)
            }
            composable("security") {
                SecurityScreen(
                    state.preferences.biometricEnabled,
                    viewModel::setBiometricEnabled,
                    viewModel::reportBiometricRequired,
                    viewModel::reportBiometricFailed,
                    viewModel::reportPasswordFailed,
                    viewModel::changeAppPassword,
                )
            }
            composable("models") { ModelsScreen(state.models, pendingKeys, viewModel::loadModels, viewModel::selectModel) }
            composable("agent-config") {
                AgentConfigScreen(
                    value = state.agentConfig,
                    models = state.models,
                    modelCapabilities = state.modelCapabilities,
                    onRefresh = viewModel::loadAgentConfig,
                    onModelsRefresh = { viewModel.loadModels(true) },
                    onCapabilitiesRefresh = viewModel::loadModelCapabilities,
                    busy = "config" in pendingKeys,
                    modelsRefreshing = "refresh:models" in pendingKeys,
                    capabilitiesRefreshing = "refresh:model-capabilities" in pendingKeys,
                ) { viewModel.patchAgentConfig(it.toChanges()) }
            }
            composable("versions") {
                LaunchedEffect(state.preferences.currentAccountId) { viewModel.loadFrameworkVersion() }
                VersionScreen(state.versions, state.versionIssue, "refresh:framework-version" in pendingKeys, viewModel::loadFrameworkVersion)
            }
            composable("app-about") {
                AppAboutScreen(
                    state = appAbout,
                    onBack = { navController.popBackStack() },
                    onLoad = viewModel::loadAppAbout,
                    onCheckUpdate = viewModel::checkForAppUpdate,
                    onSelectDownloadSource = viewModel::selectAppUpdateDownloadSource,
                    onDownloadUpdate = viewModel::downloadAppUpdate,
                    onInstallUpdate = viewModel::installDownloadedUpdate,
                )
            }
            composable(APP_EASTER_EGG_ROUTE) {
                AppEasterEggScreen(onFinish = { navController.popBackStack() })
            }
            composable("connect") {
                var submittedAtVersion by remember { mutableStateOf<Long?>(null) }
                LaunchedEffect(state.connectionSuccessVersion, state.busy, submittedAtVersion) {
                    val submittedVersion = submittedAtVersion ?: return@LaunchedEffect
                    if (!state.busy && state.connectionSuccessVersion > submittedVersion) {
                        submittedAtVersion = null
                        editingAccountId = null
                        navController.navigate("chat") {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                            launchSingleTop = true
                            restoreState = false
                        }
                    }
                }
                // A new account starts with an empty form; only the explicit edit
                // route receives an existing account's name and endpoint.
                val current = editingAccountId?.let { accountId ->
                    state.preferences.accounts.firstOrNull { it.id == accountId }
                }
                ConnectScreen(
                    current = current,
                    busy = state.busy,
                    error = state.error,
                    onConnect = { displayName, baseUrl, peerId, key ->
                        submittedAtVersion = state.connectionSuccessVersion
                        val editing = editingAccountId
                        if (editing == null) viewModel.connect(displayName, baseUrl, peerId, key)
                        else viewModel.reconnectAccount(editing, displayName, baseUrl, peerId, key)
                    },
                    onExit = { navController.popBackStack() },
                    exitLabel = R.string.cancel,
                    onRename = editingAccountId?.let { accountId -> { name -> viewModel.renameAccount(accountId, name) } },
                    onCheck = { address, id, key -> viewModel.checkConnection(address, id, key, editingAccountId) },
                )
                    }
                    }
                }
            }
        }
    }
    }
    if (phone) {
        HistoryDrawer(
            drawer = drawer,
            historyUi = historyUi,
            actions = historyActions,
            gesturesEnabled = (route == "chat" || route == "workbench"),
            phone = PhoneDrawerLinks(
                accountName = currentAccount?.label.orEmpty(),
                username = currentAccount?.boundUser.orEmpty(),
                identity = currentAccount?.let { Uri.parse(it.baseUrl).host }.orEmpty()
                    .ifBlank { stringResource(R.string.phone_no_account) },
                onNewChat = {
                    viewModel.newConversation()
                    if (route != "chat") navigateToChat()
                },
                onWorkbench = {
                    workbenchSection = WorkbenchSection.Overview
                    openFromDrawer("workbench")
                },
                shortcuts = listOf(
                    PhoneDrawerShortcut(R.string.cron_title, Icons.Default.Schedule) { openFromDrawer("cron") },
                    PhoneDrawerShortcut(R.string.status_title, Icons.Default.Assessment) { openFromDrawer("status") },
                    PhoneDrawerShortcut(R.string.modules_title, Icons.Default.Apps) { openFromDrawer("modules") },
                    PhoneDrawerShortcut(R.string.knowledge, Icons.AutoMirrored.Filled.MenuBook) { openFromDrawer("knowledge") },
                ),
                onAccount = { openFromDrawer("profile") },
                onTheme = viewModel::setTheme,
            ),
            content = scaffold,
        )
    } else {
        scaffold()
    }
}

private fun phonePageTitle(route: String): Int = when (route) {
    "tasks" -> R.string.tasks_title
    "cron" -> R.string.cron_title
    "status" -> R.string.status_title
    "modules" -> R.string.modules_title
    "knowledge" -> R.string.knowledge
    "files" -> R.string.tab_files
    "profile" -> R.string.phone_account_management
    "settings" -> R.string.theme_settings
    "app-settings" -> R.string.app_configuration
    "notifications" -> R.string.notifications
    "security" -> R.string.security
    "agent-config" -> R.string.agent_configuration
    "models" -> R.string.models
    "versions" -> R.string.about_framework_version
    else -> R.string.app_name
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
