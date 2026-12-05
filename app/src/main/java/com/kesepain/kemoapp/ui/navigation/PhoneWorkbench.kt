package com.kesepain.kemoapp.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.AppUiState
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.ui.components.SettingsLink
import com.kesepain.kemoapp.ui.screens.modules.expansionReferences
import com.kesepain.kemoapp.ui.screens.modules.perceptionReferences
import com.kesepain.kemoapp.ui.screens.settings.settingsLinks
import kotlinx.serialization.json.JsonElement

internal enum class WorkbenchSection(@StringRes val label: Int) {
    Overview(R.string.phone_workbench_overview),
    Plans(R.string.phone_workbench_plans),
    Files(R.string.phone_workbench_files),
    Reference(R.string.phone_workbench_reference),
    Settings(R.string.phone_workbench_config),
}

@Composable
internal fun PhoneWorkbench(
    section: WorkbenchSection,
    onSection: (WorkbenchSection) -> Unit,
    onBack: () -> Unit,
    onDrawer: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val tabs = rememberLazyListState()
    LaunchedEffect(section) {
        val item = tabs.layoutInfo.visibleItemsInfo.firstOrNull { it.index == section.ordinal }
        if (item == null || item.offset < 0 || item.offset + item.size > tabs.layoutInfo.viewportEndOffset) {
            tabs.scrollToItem(section.ordinal)
        }
    }
    Column(Modifier.fillMaxSize()) {
        PhonePageHeader(
            stringResource(R.string.phone_workbench), onBack, onDrawer, backLabel = R.string.phone_return_to_chat,
        )
        LazyRow(
            state = tabs,
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(WorkbenchSection.entries) { item ->
                val selected = item == section
                Box(
                    Modifier.heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .selectable(selected, role = Role.Tab, onClick = { onSection(item) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(item.label),
                        modifier = Modifier.background(
                            if (selected) colors.primary else colors.surfaceContainer,
                            CircleShape,
                        ).padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

@Composable
internal fun PhonePageHeader(
    title: String,
    onBack: () -> Unit,
    onDrawer: (() -> Unit)? = null,
    @StringRes backLabel: Int = R.string.phone_back,
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(title, modifier = Modifier.padding(horizontal = 52.dp), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(backLabel))
        }
        if (onDrawer != null) {
            IconButton(onClick = onDrawer, modifier = Modifier.align(Alignment.CenterEnd)) {
                Icon(Icons.Default.Menu, stringResource(R.string.phone_open_drawer))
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
            Icons.AutoMirrored.Filled.MenuBook, R.string.knowledge, stringResource(R.string.knowledge_summary),
            onClick = { onOpen("knowledge") },
        )
        val expands = remember(state.expands) { expansionReferences(state.expands).size }
        val senses = remember(state.senses) { perceptionReferences(state.senses).size }
        SettingsLink(
            Icons.Default.Apps, R.string.modules_title,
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
    versions: JsonElement?,
    onOpen: (String) -> Unit,
    onLock: (() -> Unit)?,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SettingsLink(Icons.Default.PersonOutline, R.string.phone_account_management, stringResource(R.string.phone_accounts_summary)) { onOpen("profile") } }
        item { SettingsLink(Icons.Default.Tune, R.string.agent_configuration, stringResource(R.string.agent_configuration_summary)) { onOpen("agent-config") } }
        item { SettingsLink(Icons.Default.Assessment, R.string.status_title, stringResource(R.string.status_summary)) { onOpen("status") } }
        settingsLinks(phone = true, notifications, versions, onOpen, onLock)
    }
}

@Composable
internal fun PhoneDeviceLink(onOpen: () -> Unit) {
    SettingsLink(Icons.Default.Devices, R.string.phone_device_permissions, stringResource(R.string.phone_device_permissions_summary), onClick = onOpen)
}
