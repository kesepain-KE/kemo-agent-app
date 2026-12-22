package com.kesepain.kemoapp.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.AppUiState
import com.kesepain.kemoapp.MainViewModel
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.SettingsLink
import com.kesepain.kemoapp.ui.components.TabletDetail
import com.kesepain.kemoapp.ui.screens.files.FileActions
import com.kesepain.kemoapp.ui.screens.knowledge.KnowledgeScreen
import com.kesepain.kemoapp.ui.screens.modules.ModulesScreen
import com.kesepain.kemoapp.ui.screens.modules.expansionReferences
import com.kesepain.kemoapp.ui.screens.modules.perceptionReferences
import com.kesepain.kemoapp.ui.screens.settings.WorkbenchAbout
import com.kesepain.kemoapp.ui.screens.settings.settingsLinks
import com.kesepain.kemoapp.ui.screens.status.TokenUsagePanel
import com.kesepain.kemoapp.ui.screens.tasks.TasksScreen

internal enum class WorkbenchSection(@StringRes val label: Int) {
    Overview(R.string.phone_workbench_overview),
    Plans(R.string.phone_workbench_plans),
    Files(R.string.phone_workbench_files),
    Reference(R.string.phone_workbench_reference),
    Settings(R.string.phone_workbench_config),
    About(R.string.about),
}

@Composable
internal fun PhoneWorkbench(
    section: WorkbenchSection,
    onSection: (WorkbenchSection) -> Unit,
    onBack: () -> Unit,
    onDrawer: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        PhonePageHeader(
            stringResource(R.string.phone_workbench), onBack, onDrawer, backLabel = R.string.phone_return_to_chat,
        )
        WorkbenchTabs(section, onSection)
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

@Composable
internal fun WorkbenchTabs(section: WorkbenchSection, onSection: (WorkbenchSection) -> Unit) {
    WorkbenchTabs(WorkbenchSection.entries, section, { it.label }, onSection)
}

@Composable
internal fun <T> WorkbenchTabs(items: List<T>, selected: T, label: (T) -> Int, onSelect: (T) -> Unit) {
    val tabs = rememberLazyListState()
    val index = items.indexOf(selected)
    LaunchedEffect(index) {
        val item = tabs.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
        if (item == null || item.offset < 0 || item.offset + item.size > tabs.layoutInfo.viewportEndOffset) {
            tabs.scrollToItem(index)
        }
    }
    val colors = MaterialTheme.colorScheme
    LazyRow(
        state = tabs,
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(items) { item ->
            val active = item == selected
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape)
                    .selectable(active, role = Role.Tab, onClick = { onSelect(item) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(label(item)),
                    modifier = Modifier.background(
                        if (active) colors.primary else colors.surfaceContainer,
                        CircleShape,
                    ).padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) colors.onPrimary else colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun PhonePageHeader(
    title: String,
    onBack: () -> Unit,
    onDrawer: (() -> Unit)? = null,
    @StringRes backLabel: Int = R.string.phone_back,
    refresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(title, modifier = Modifier.padding(horizontal = 52.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
            KemoIcon(KemoGlyph.Back, stringResource(backLabel))
        }
        if (refresh != null) {
            IconButton(refresh, modifier = Modifier.align(Alignment.CenterEnd), enabled = !refreshing) {
                if (refreshing) androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else KemoIcon(KemoGlyph.Refresh, stringResource(R.string.refresh))
            }
        } else if (onDrawer != null) {
            IconButton(onClick = onDrawer, modifier = Modifier.align(Alignment.CenterEnd)) {
                KemoIcon(KemoGlyph.Sidebar, stringResource(R.string.phone_open_drawer))
            }
        }
    }
}

@Composable
internal fun PhoneReferenceSection(state: AppUiState, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.phone_readonly_explanation),
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium).padding(12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        SettingsLink(
            KemoGlyph.Knowledge, R.string.knowledge, stringResource(R.string.knowledge_summary),
            onClick = { onOpen("knowledge") },
        )
        val expands = remember(state.expands) { expansionReferences(state.expands).size }
        val senses = remember(state.senses) { perceptionReferences(state.senses).size }
        SettingsLink(
            KemoGlyph.Modules, R.string.modules_title,
            when {
                state.expands != null && state.senses != null -> stringResource(R.string.phone_reference_modules_summary, expands, senses)
                state.expands != null -> stringResource(R.string.phone_reference_expands_summary, expands)
                else -> stringResource(R.string.phone_reference_modules_empty)
            },
            onClick = { onOpen("modules") },
        )
    }
}

@Composable
internal fun PhoneConfigSection(
    notifications: Boolean,
    onOpen: (String) -> Unit,
    onLock: (() -> Unit)?,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SettingsLink(KemoGlyph.Account, R.string.phone_account_management, stringResource(R.string.phone_accounts_summary)) { onOpen("profile") } }
        item { SettingsLink(KemoGlyph.AgentConfig, R.string.agent_configuration, stringResource(R.string.agent_configuration_summary)) { onOpen("agent-config") } }
        item { SettingsLink(KemoGlyph.RuntimeStatus, R.string.status_title, stringResource(R.string.status_summary)) { onOpen("status") } }
        settingsLinks(phone = true, notifications, onOpen, onLock)
    }
}

@Composable
internal fun PhoneDeviceLink(onOpen: () -> Unit) {
    SettingsLink(KemoGlyph.Device, R.string.phone_device_permissions, stringResource(R.string.phone_device_permissions_summary), onClick = onOpen)
}

@Composable
internal fun WorkbenchContent(
    section: WorkbenchSection,
    state: AppUiState,
    viewModel: MainViewModel,
    pending: Set<String>,
    fileActions: FileActions,
    fileBrowser: @Composable () -> Unit,
    onPage: (String) -> Unit,
    onLock: (() -> Unit)?,
    tablet: Boolean,
    onReference: ((RemoteFile) -> Unit)?,
    maintainerAvatar: ByteArray?,
    onPreview: ((RemoteFile) -> Unit)? = null,
    detail: TabletDetail? = null,
    onDetail: ((TabletDetail) -> Unit)? = null,
) {
    val account = state.preferences.currentAccountId
    val online = state.configured
    when (section) {
        WorkbenchSection.Overview -> {
            var refresh by remember { mutableStateOf(0) }
            LaunchedEffect(account, online) {
                if (online) {
                    viewModel.loadCron()
                    if (!tablet) viewModel.loadStatus()
                }
            }
            TasksScreen(
                null, state.cron, pending,
                onRefresh = {
                    viewModel.loadCron()
                    if (tablet) refresh++ else viewModel.loadStatus()
                },
                readCron = viewModel::readCronDetail,
                showPlans = false,
                canRefresh = online,
                cronIssue = state.cronIssue,
                detail = detail,
                onDetail = onDetail,
            ) {
                if (tablet) TabletTokenUsage(account, online, refresh, viewModel::readTokenUsage)
                else TokenUsagePanel(state.status, showMissing = true)
            }
        }
        WorkbenchSection.Plans -> {
            LaunchedEffect(account, online, if (tablet) state.chatSessionId else "") {
                if (online) {
                    if (tablet) viewModel.refreshTabletPlans() else viewModel.loadTasks()
                }
            }
            TasksScreen(
                state.tasks, null, pending,
                onRefresh = { if (tablet) viewModel.refreshTabletPlans() else viewModel.loadTasks() },
                readCron = viewModel::readCronDetail,
                showScheduled = false,
                canRefresh = online,
                onPausePlan = if (tablet && online && state.chatSessionId.startsWith("app-")) {
                    { id -> viewModel.taskAction(id, "pause", state.chatSessionId, account) }
                } else null,
                detail = detail,
                onDetail = onDetail,
            ) {
                PhoneDeviceLink { onPage("app-settings") }
            }
        }
        WorkbenchSection.Files -> if (onPreview != null) {
            TabletFiles(account, online, viewModel, fileActions, fileBrowser, onPreview)
        } else fileBrowser()
        WorkbenchSection.Reference -> if (tablet) {
            TabletReference(showTabs = detail == null) {
                when (it) {
                    TabletReferenceTab.Knowledge -> KnowledgeScreen(
                        state.knowledge, state.knowledgeIssue, "refresh:knowledge" in pending,
                        account, viewModel::loadKnowledge, fileActions, online,
                        onReference = onReference, readOnly = true, onPreview = onPreview,
                    )
                    TabletReferenceTab.Skills -> TabletSkills(account, online, viewModel::readSkills)
                    TabletReferenceTab.Modules -> ModulesScreen(
                        state.expands, state.senses, state.expandsIssue, state.sensesIssue,
                        "refresh:modules" in pending, viewModel::loadModules, online,
                        detail = detail, onDetail = onDetail,
                    )
                }
            }
        } else PhoneReferenceSection(state, onPage)
        WorkbenchSection.Settings -> PhoneConfigSection(state.preferences.notifications, onPage, onLock)
        WorkbenchSection.About -> {
            LaunchedEffect(account, online) {
                if (online && state.versions == null) viewModel.loadFrameworkVersion()
            }
            WorkbenchAbout(state.versions, maintainerAvatar, viewModel::loadAppAbout, onPage)
        }
    }
}
