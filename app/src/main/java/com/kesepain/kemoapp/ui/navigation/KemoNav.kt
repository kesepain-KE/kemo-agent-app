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
import androidx.compose.material.icons.filled.ChatBubbleOutline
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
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
import com.kesepain.kemoapp.MainActivity
import com.kesepain.kemoapp.MainViewModel
import com.kesepain.kemoapp.UiMessageType
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.data.stream.ChatRole
import com.kesepain.kemoapp.ui.components.JsonRecord
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.TabletDetail
import com.kesepain.kemoapp.ui.components.records
import com.kesepain.kemoapp.ui.screens.config.modelCatalogNames
import com.kesepain.kemoapp.ui.screens.chat.ChatScreen
import com.kesepain.kemoapp.ui.screens.chat.HistoryDrawer
import com.kesepain.kemoapp.ui.screens.chat.HistoryActions
import com.kesepain.kemoapp.ui.screens.chat.HistoryUi
import com.kesepain.kemoapp.ui.screens.chat.ChatControls
import com.kesepain.kemoapp.ui.screens.chat.TabletChatControls
import com.kesepain.kemoapp.ui.screens.chat.PhoneDrawerLinks
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeScreen
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeIndex
import com.kesepain.kemoapp.ui.screens.connect.ConnectScreen
import com.kesepain.kemoapp.ui.screens.config.AgentConfigScreen
import com.kesepain.kemoapp.ui.screens.config.UserConfigDraft
import com.kesepain.kemoapp.ui.screens.config.reasoningEffortOptions
import com.kesepain.kemoapp.ui.screens.files.FilesScreen
import com.kesepain.kemoapp.ui.screens.files.FileActions
import com.kesepain.kemoapp.ui.screens.files.RemoteFilePreview
import com.kesepain.kemoapp.ui.screens.modules.ModulesScreen
import com.kesepain.kemoapp.ui.screens.settings.APP_EASTER_EGG_ROUTE
import com.kesepain.kemoapp.ui.screens.settings.AboutLicenseDocument
import com.kesepain.kemoapp.ui.screens.settings.AboutLicenseScreen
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
import com.kesepain.kemoapp.ui.screens.tasks.TasksScreen
import com.kesepain.kemoapp.ui.theme.LocalKemoDesign
import com.kesepain.kemoapp.ui.theme.LocalTabletDesign
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private data class Tab(val route: String, val label: Int, val icon: @Composable () -> Unit)
private val tabs = listOf(
    Tab("chat", R.string.tab_chat) { Icon(Icons.Default.ChatBubbleOutline, null) },
    Tab("tasks", R.string.tab_tasks) { KemoIcon(KemoGlyph.TaskPlan, null) },
    Tab("files", R.string.tab_files) { KemoIcon(KemoGlyph.Folder, null) },
    Tab("modules", R.string.tab_modules) { KemoIcon(KemoGlyph.Modules, null) },
    Tab("profile", R.string.tab_profile) { KemoIcon(KemoGlyph.Account, null) },
)

@Composable
fun KemoNav(state: AppUiState, viewModel: MainViewModel, initialTask: Boolean = false, onLanguageChanged: (String) -> Unit) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val pendingKeys by viewModel.pendingKeys.collectAsState()
    val appAbout by viewModel.appAbout.collectAsState()
    val view = LocalView.current
    val activity = view.context.findActivity()
    val window = activity?.window
    var editingAccountId by remember { mutableStateOf<String?>(null) }
    var pendingForcedAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route.orEmpty()
    val immersive = route == APP_EASTER_EGG_ROUTE
    val mainRoute = tabs.any { it.route == route }
    val modern = LocalKemoDesign.current
    val tablet = LocalTabletDesign.current
    val phone = modern && !tablet
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var workbenchSection by rememberSaveable {
        mutableStateOf(if (initialTask) WorkbenchSection.Plans else WorkbenchSection.Overview)
    }
    var tabletSection by rememberSaveable { mutableStateOf(WorkbenchSection.Plans) }
    var tabletPage by rememberSaveable { mutableStateOf<String?>(null) }
    var tabletEditingId by rememberSaveable { mutableStateOf<String?>(null) }
    var tabletSubmittedVersion by remember { mutableStateOf<Long?>(null) }
    var widgetOpened by rememberSaveable { mutableStateOf(false) }
    val currentAccount = state.preferences.accounts.firstOrNull { it.id == state.preferences.currentAccountId }
    val openDrawer: () -> Unit = {
        focus.clearFocus(force = true)
        scope.launch { drawer.open() }
    }
    val openWorkbench: (WorkbenchSection) -> Unit = { section ->
        if (phone) {
            val destination = when (section) {
                WorkbenchSection.Reference -> "knowledge"
                WorkbenchSection.Plans -> "plans"
                else -> "workbench"
            }
            navController.navigate(destination) { launchSingleTop = true }
        } else {
            workbenchSection = section
            navController.navigate("workbench") { launchSingleTop = true }
        }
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
    val chatControls = if (modern) {
        val models = remember(state.models, reasoning.protocol) {
            modelCatalogNames(state.models, reasoning.protocol)
        }
        val selected = remember(state.models) {
            (state.models as? JsonObject)?.let(::JsonRecord)?.text("current_model", "selected_model").orEmpty()
                .ifBlank {
                    state.models.records("models", "items", "data")
                        .firstOrNull { it.boolean("selected", "current", "active") == true }
                        ?.text("id", "name", "model").orEmpty()
                }
        }
        ChatControls(
            model = reasoning.model.ifBlank { selected },
            models = models,
            activeRunId = state.activeRunId,
            modelsLoading = "refresh:models" in pendingKeys,
            available = state.configured,
            busy = if (tablet) "model" in pendingKeys || "conversation:mutation" in pendingKeys else state.busy || "model" in pendingKeys,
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
                        if (viewModel.switchAccount(accountId, force = true) && !tablet) navigateToChat()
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
        date = state.historyDate, tag = state.historyTag,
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
    val fileBrowser: @Composable (((RemoteFile) -> Unit)?) -> Unit = { onPreview ->
        FilesScreen(
            state.uploadFiles, state.generatedFiles, pendingKeys, state.error,
            viewModel::loadFiles, viewModel::uploadFile, fileActions,
            accountId = state.preferences.currentAccountId, available = state.configured,
            onPreview = onPreview,
        )
    }
    val settingsPage: @Composable (String, Boolean, (String?) -> Unit, () -> Unit) -> Unit = { page, inPane, openConnection, onBack ->
        when (page) {
            "status" -> if (phone) {
                key(state.preferences.currentAccountId) { MobileStatus(state) { onOpenPage("usage") } }
            } else {
                LaunchedEffect(state.preferences.currentAccountId, state.configured) {
                    if (state.configured) viewModel.loadStatus()
                }
                StatusScreen(state.status, "refresh:status" in pendingKeys, viewModel::loadStatus, canRefresh = state.configured)
            }
            "profile" -> {
                LaunchedEffect(state.preferences.currentAccountId, state.configured, modern) {
                    if (state.configured) {
                        viewModel.loadProfileAvatar()
                        if (!modern && state.versions == null) viewModel.loadFrameworkVersion()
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
                            if (!inPane) navigateToChat()
                        }
                    },
                    onEdit = { accountId ->
                        viewModel.clearError()
                        openConnection(accountId)
                    },
                    onDelete = viewModel::deleteAccount,
                    onAdd = {
                        viewModel.clearError()
                        openConnection(null)
                    },
                    onImport = viewModel::importAccount,
                    onExport = viewModel::exportAccount,
                    connectionIssue = state.connectionIssue,
                    connectionCheckMessage = state.connectionCheckMessage,
                    checkingConnection = "check:connection" in pendingKeys,
                    onCheckConnection = viewModel::checkCurrentConnection,
                    footer = {
                        if (!modern) settingsLinks(phone = false, state.preferences.notifications, onOpenPage, onLockApp, state.versions)
                    },
                )
            }
            "settings" -> {
                SettingsScreen(
                    state.preferences, viewModel::setTheme, viewModel::setTone, onLanguageChanged,
                    viewModel::setDynamicColor,
                    viewModel::setThemeBackground,
                    viewModel::resetTheme,
                )
            }
            "app-settings" -> {
                AppSettingsScreen(state.preferences.downloadDirectoryUri, viewModel::setDownloadDirectoryUri,
                    if (phone) onOpenPage else null)
            }
            "notifications" -> {
                NotificationsScreen(state.preferences.notifications, viewModel::setNotifications)
            }
            "security" -> {
                SecurityScreen(
                    state.preferences.biometricEnabled,
                    viewModel::setBiometricEnabled,
                    viewModel::reportBiometricRequired,
                    viewModel::reportBiometricFailed,
                    viewModel::reportPasswordFailed,
                    viewModel::changeAppPassword,
                )
            }
            "models" -> { ModelsScreen(state.models, pendingKeys, viewModel::loadModels, viewModel::selectModel) }
            "agent-config" -> {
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
                    protectedReadOnly = tablet,
                ) { viewModel.patchAgentConfig(it.toChanges(includeProtected = !tablet)) }
            }
            "versions" -> {
                LaunchedEffect(state.preferences.currentAccountId) { viewModel.loadFrameworkVersion() }
                VersionScreen(state.versions, state.versionIssue, "refresh:framework-version" in pendingKeys, viewModel::loadFrameworkVersion)
            }
            "app-about" -> {
                AppAboutScreen(
                    state = appAbout,
                    onBack = onBack,
                    showHeader = !inPane,
                    onLoad = viewModel::loadAppAbout,
                    onCheckUpdate = viewModel::checkForAppUpdate,
                    onSelectDownloadSource = viewModel::selectAppUpdateDownloadSource,
                    onDownloadUpdate = viewModel::downloadAppUpdate,
                    onInstallUpdate = viewModel::installDownloadedUpdate,
                )
            }
            else -> AboutLicenseDocument.entries.firstOrNull { it.route == page }?.let {
                AboutLicenseScreen(it)
            }
        }
    }
    val connectionPage: @Composable (String?, Boolean, () -> Unit, () -> Unit) -> Unit = { accountId, inPane, onBack, onSaved ->
        var phoneSubmittedVersion by remember(accountId) { mutableStateOf<Long?>(null) }
        val submitted = if (inPane) tabletSubmittedVersion else phoneSubmittedVersion
        LaunchedEffect(state.connectionSuccessVersion, state.busy, submitted) {
            if (submitted == null) return@LaunchedEffect
            if (!state.busy && state.connectionSuccessVersion > submitted) {
                if (inPane) tabletSubmittedVersion = null else phoneSubmittedVersion = null
                onSaved()
            }
        }
        val current = state.preferences.accounts.firstOrNull { it.id == accountId }
        ConnectScreen(
            current = current,
            busy = state.busy,
            error = state.error,
            onConnect = { displayName, baseUrl, peerId, key ->
                if (inPane) tabletSubmittedVersion = state.connectionSuccessVersion
                else phoneSubmittedVersion = state.connectionSuccessVersion
                if (accountId == null) viewModel.connect(displayName, baseUrl, peerId, key)
                else viewModel.reconnectAccount(accountId, displayName, baseUrl, peerId, key)
            },
            onExit = onBack,
            exitLabel = R.string.cancel,
            onRename = accountId?.let { id -> { name -> viewModel.renameAccount(id, name) } },
            onCheck = { address, id, key -> viewModel.checkConnection(address, id, key, accountId) },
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
                modern -> MaterialTheme.colorScheme.background
                else -> Color.Transparent
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
            // Let the chat drawer render behind the status bar. ChatScreen applies the safe inset to
            // its actual content, while the drawer sheet and scrim remain truly edge-to-edge.
            contentWindowInsets = if (route == "chat" || immersive) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (mainRoute && !modern && !useNavigationRail) NavigationBar(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = navigationContainer,
                ) {
                    Spacer(Modifier.width(16.dp))
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { navController.navigate(tab.route) { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                            icon = tab.icon,
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (mainRoute && !modern && useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = navigationContainer,
                    ) {
                        Spacer(Modifier.weight(1f))
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                selected = route == tab.route,
                                onClick = { navController.navigate(tab.route) { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                                icon = tab.icon,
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
                    if (modern && !immersive && route.isNotEmpty() && route !in setOf("chat", "workbench", "app-about")) {
                        val reload: (() -> Unit)? = if (phone && state.configured) when (route) {
                            "cron" -> viewModel::loadCron
                            "plans" -> viewModel::loadTasks
                            "modules" -> viewModel::loadModules
                            "knowledge" -> viewModel::loadKnowledge
                            else -> null
                        } else null
                        PhonePageHeader(
                            stringResource(phonePageTitle(route)),
                            onBack = { navController.popBackStack() },
                            onDrawer = if (phone && route == "status") openDrawer else null,
                            refresh = reload,
                            refreshing = "refresh:${if (route == "plans") "tasks" else route}" in pendingKeys,
                        )
                    }
                    NavHost(
                        navController,
                        startDestination = if (initialTask && !modern) "tasks" else "chat",
                        // Keep chat overlays on the full canvas; TabletWorkspace caps the reading column.
                        modifier = if (route == "chat" || route == "workbench" || immersive) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.fillMaxHeight().widthIn(max = contentMaxWidth)
                        },
                    ) {
            composable("chat") {
                key(state.preferences.currentAccountId) {
                    val showChat: @Composable (ChatControls?, TabletChatControls?) -> Unit = { controls, tabletControls ->
                        ChatScreen(
                            initialStatusPending = pendingKeys.any { it.startsWith("initial-status:${state.preferences.currentAccountId}:") },
                            earlierBusy = "history:earlier" in pendingKeys,
                            onEarlier = viewModel::earlierTurns,
                            onUsage = { onOpenPage("usage") },
                            entries = state.chatEntries,
                            historyUi = historyUi,
                            historyActions = historyActions,
                            status = state.status,
                            streaming = state.streaming,
                            chatClosed = state.chatClosed,
                            reasoningEffort = reasoning.selected,
                            reasoningEffortOptions = reasoning.options,
                            reasoningEffortAvailable = reasoning.available,
                            reasoningEffortBusy = "reasoning-effort" in pendingKeys || "refresh:model-capabilities" in pendingKeys,
                            onReasoningEffortChange = viewModel::setReasoningEffort,
                            onSend = viewModel::sendChat,
                            onNewConversation = viewModel::newConversation,
                            onClearConversation = viewModel::clearConversation,
                            onRetryLastResponse = viewModel::retryLastResponse,
                            retryDraft = state.retryDraft,
                            onTakeRetryDraft = viewModel::takeRetryDraft,
                            onCompressConversation = viewModel::compressConversation,
                            onSaveAndNewConversation = viewModel::saveAndNewConversation,
                            onCopied = viewModel::reportCopied,
                            pendingAttachments = state.pendingChatAttachments,
                            attachmentUploading = state.chatAttachmentUploading,
                            guidanceSubmitting = state.guidanceSubmitting,
                            chatStopping = state.chatStopping,
                            onAddAttachment = viewModel::addChatAttachment,
                            onRemoveAttachment = viewModel::removeChatAttachment,
                            onStop = viewModel::stopChat,
                            onLoadMedia = viewModel::loadChatMedia,
                            onLoadAttachment = viewModel::loadChatAttachment,
                            fileActions = fileActions,
                            contextUpdate = state.chatContext,
                            controls = controls,
                            tablet = tabletControls,
                            sessionId = state.chatSessionId,
                        )
                    }
                    if (tablet && chatControls != null) {
                        val draft = rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
                        var preview by remember { mutableStateOf<RemoteFile?>(null) }
                        var detail by remember { mutableStateOf<TabletDetail?>(null) }
                        val closePage: () -> Unit = {
                            preview = null
                            detail = null
                            tabletPage = null
                            tabletEditingId = null
                            tabletSubmittedVersion = null
                        }
                        val backPage: () -> Unit = {
                            focus.clearFocus(force = true)
                            if (tabletPage == "connect") {
                                tabletEditingId = null
                                tabletSubmittedVersion = null
                                tabletPage = "profile"
                            } else closePage()
                        }
                        val openPage: (String) -> Unit = { page ->
                            if (page == APP_EASTER_EGG_ROUTE) navController.navigate(page)
                            else {
                                if (page == "agent-config" && state.configured) viewModel.loadAgentConfig()
                                tabletPage = page
                            }
                        }
                        val openPreview: (RemoteFile) -> Unit = { preview = it }
                        var search by rememberSaveable { mutableStateOf(false) }
                        val openSearch: () -> Unit = {
                            focus.clearFocus(force = true)
                            scope.launch { if (drawer.isOpen) drawer.close() }
                            search = true
                        }
                        val main = activity as? MainActivity
                        DisposableEffect(main) {
                            main?.onSearchShortcut = openSearch
                            onDispose { main?.onSearchShortcut = null }
                        }
                        val firstPrompt = state.chatEntries.firstOrNull { it.role == ChatRole.USER }?.text.orEmpty()
                        val sessionTitle = remember(state.conversations, state.chatSessionId, firstPrompt) {
                            state.conversations.records("sessions")
                                .firstOrNull { it.text("session_id") == state.chatSessionId }
                                ?.text("title").orEmpty().ifBlank {
                                    firstPrompt.lineSequence().firstOrNull()?.take(80).orEmpty()
                                }
                        }.ifBlank { stringResource(R.string.untitled_conversation) }
                        val appendReference: (RemoteFile) -> Unit = { file ->
                            val text = draft.value.text
                            val updated = appendKnowledgeCitation(text, file.workspacePath)
                            if (updated != text) {
                                draft.value = TextFieldValue(updated, TextRange(updated.length))
                            }
                        }
                        val tabletHistory = historyUi.copy(
                            allowChanges = historyUi.available && !state.streaming && !state.chatAttachmentUploading &&
                                "conversation:mutation" !in pendingKeys,
                        )
                        LaunchedEffect(state.configured, state.preferences.currentAccountId) {
                            if (state.configured) viewModel.loadProfileAvatar()
                        }
                        TabletWorkspace(
                            tabletSection, { closePage(); tabletSection = it }, drawer, tabletHistory, historyActions,
                            onOpenHistory = {
                                focus.clearFocus(force = true)
                                scope.launch { if (drawer.isOpen) drawer.close() else drawer.open() }
                            },
                            onNew = {
                                focus.clearFocus(force = true)
                                viewModel.newConversation()
                            },
                            onSearch = openSearch,
                            accountName = currentAccount?.label.orEmpty(),
                            avatar = state.avatarBytes,
                            onTheme = viewModel::setTheme,
                            page = tabletPage,
                            pageTitle = tabletPage?.let { if (it == "connect") R.string.connect_title else phonePageTitle(it) },
                            preview = preview.takeIf { state.configured },
                            detail = detail,
                            onBack = backPage,
                            onClosePage = closePage,
                            workbench = { dismissOverlay ->
                                WorkbenchContent(
                                    tabletSection, state, viewModel, pendingKeys, fileActions, { fileBrowser(openPreview) },
                                    openPage, onLockApp, tablet = true,
                                    onReference = if (state.chatClosed) null else { file ->
                                        appendReference(file)
                                        dismissOverlay()
                                    },
                                    maintainerAvatar = appAbout.avatarBytes,
                                    onPreview = openPreview,
                                    detail = detail,
                                    onDetail = { detail = it },
                                )
                            },
                            workbenchPage = { page ->
                                if (page == "connect") connectionPage(tabletEditingId, true, backPage, backPage)
                                else settingsPage(page, true, { id ->
                                    tabletEditingId = id
                                    tabletPage = "connect"
                                }, backPage)
                            },
                            workbenchPreview = { RemoteFilePreview(it, fileActions) },
                        ) { toggle, showReference ->
                            showChat(
                                chatControls.copy(onOpenReference = showReference),
                                TabletChatControls(sessionTitle, toggle, onUndoRound = {
                                    viewModel.undoLastRound { restored ->
                                        val updated = draft.value.text.takeIf(String::isNotBlank)?.let { "$restored\n$it" } ?: restored
                                        draft.value = TextFieldValue(updated, TextRange(restored.length))
                                    }
                                }, draft = draft),
                            )
                        }
                        if (search) {
                            val index = remember(state.knowledge) { KnowledgeIndex.parse(state.knowledge) }
                            TabletSearch(
                                tabletHistory, historyActions, index,
                                state.knowledgeIssue, "refresh:knowledge" in pendingKeys,
                                onSearchKnowledge = viewModel::loadKnowledge,
                                canReference = state.configured && !state.chatClosed,
                                onReference = appendReference,
                                onDismiss = { search = false },
                            )
                        }
                    } else showChat(chatControls, null)
                }
            }
            composable("usage") { key(state.preferences.currentAccountId) { MobileUsage() } }
            composable("memory") { key(state.preferences.currentAccountId) { MobileMemory() } }
            composable("skills") { TabletSkills(state.preferences.currentAccountId, state.configured, viewModel::readSkills) }
            composable("plans") {
                LaunchedEffect(state.preferences.currentAccountId, state.chatSessionId, state.configured) { if (state.configured) viewModel.loadTasks() }
                TasksScreen(state.tasks, null, pendingKeys, viewModel::loadTasks, viewModel::readCronDetail,
                    showScheduled = false, canRefresh = state.configured, headerInToolbar = phone)
            }
            composable("about") {
                WorkbenchContent(WorkbenchSection.About, state, viewModel, pendingKeys, fileActions, { fileBrowser(null) },
                    onOpenPage, onLockApp, tablet = false, onReference = null, maintainerAvatar = appAbout.avatarBytes)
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
                    showPlans = false, canRefresh = state.configured, cronIssue = state.cronIssue, headerInToolbar = phone,
                )
            }
            composable("status") { settingsPage("status", false, {}, {}) }
            composable("modules") {
                key(state.preferences.currentAccountId) {
                    ModulesScreen(
                        state.expands, state.senses, state.expandsIssue, state.sensesIssue,
                        "refresh:modules" in pendingKeys, viewModel::loadModules, available = state.configured, headerInToolbar = phone,
                    )
                }
            }
            composable("files") { fileBrowser(null) }
            composable("knowledge") {
                KnowledgeScreen(
                    value = state.knowledge,
                    issue = state.knowledgeIssue,
                    loading = "refresh:knowledge" in pendingKeys,
                    accountId = state.preferences.currentAccountId,
                    onRefresh = viewModel::loadKnowledge, headerInToolbar = phone,
                    actions = fileActions,
                    available = state.configured,
                )
            }
            composable("workbench") {
                if (phone) {
                    Column(Modifier.fillMaxSize()) {
                    PhonePageHeader(stringResource(R.string.m_home), { navController.popBackStack() }, openDrawer)
                    key(state.preferences.currentAccountId) { MobileHome(state, onOpenPage, onLockApp, navigateToChat) }
                    }
                } else PhoneWorkbench(
                    section = workbenchSection,
                    onSection = { workbenchSection = it },
                    onBack = { navController.popBackStack() },
                    onDrawer = openDrawer,
                ) {
                    WorkbenchContent(workbenchSection, state, viewModel, pendingKeys, fileActions, { fileBrowser(null) },
                        onOpenPage, onLockApp, tablet = false, onReference = null, maintainerAvatar = appAbout.avatarBytes)
                }
            }
            val settingsPages = listOf("profile", "settings", "app-settings", "notifications", "security", "models", "agent-config", "versions", "app-about")
            for (page in settingsPages + AboutLicenseDocument.entries.map { it.route }) {
                composable(page) {
                    settingsPage(page, false, { accountId ->
                        editingAccountId = accountId
                        navController.navigate("connect")
                    }, { navController.popBackStack() })
                }
            }
            composable(APP_EASTER_EGG_ROUTE) {
                AppEasterEggScreen(onFinish = { navController.popBackStack() })
            }
            composable("connect") {
                connectionPage(editingAccountId, false, { navController.popBackStack() }, {
                    editingAccountId = null
                    navigateToChat()
                })

                    }
                    }
                }
            }
        }
    }
    }
    val mobile = remember(viewModel, state.configured, state.preferences.currentAccountId) {
        if (state.configured && state.preferences.currentAccountId.isNotBlank()) viewModel.mobile(state.preferences.currentAccountId) else null
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalMobile provides mobile) {
    if (phone) {
        HistoryDrawer(
            drawer = drawer,
            historyUi = historyUi,
            actions = historyActions,
            gesturesEnabled = route in setOf("chat", "workbench", "cron", "plans", "knowledge", "modules"),
            phone = PhoneDrawerLinks(
                accountName = currentAccount?.label.orEmpty(),
                username = currentAccount?.boundUser.orEmpty(),
                identity = currentAccount?.let { Uri.parse(it.baseUrl).host }.orEmpty()
                    .ifBlank { stringResource(R.string.phone_no_account) },
                onWorkbench = { openFromDrawer("workbench") },
                connectionLabel = if (drawer.isOpen) connectionLabel() else R.string.m_checking,
                filter = viewModel::filterHistory,
                onAccount = { openFromDrawer("profile") },
            ),
            content = scaffold,
        )
    } else {
        scaffold()
    }
    }
}

private fun phonePageTitle(route: String): Int = when (route) {
    "usage" -> R.string.m_usage
    "memory" -> R.string.m_memory
    "skills" -> R.string.tablet_skills
    "plans" -> R.string.m_plans
    "about" -> R.string.about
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
    "app-about" -> R.string.about_app_version
    else -> AboutLicenseDocument.entries.firstOrNull { it.route == route }?.title ?: R.string.app_name
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
