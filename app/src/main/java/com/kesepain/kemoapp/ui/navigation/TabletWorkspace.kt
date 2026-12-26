package com.kesepain.kemoapp.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import com.kesepain.kemoapp.ui.theme.KemoMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kesepain.kemoapp.R
import com.kesepain.kemoapp.data.repo.RemoteFile
import com.kesepain.kemoapp.ui.components.KemoGlyph
import com.kesepain.kemoapp.ui.components.KemoIcon
import com.kesepain.kemoapp.ui.components.TabletDetail
import com.kesepain.kemoapp.ui.screens.chat.HistoryActions
import com.kesepain.kemoapp.ui.screens.chat.HistoryDrawer
import com.kesepain.kemoapp.ui.screens.chat.HistoryUi
import com.kesepain.kemoapp.ui.screens.chat.PhoneBrandMark
import com.kesepain.kemoapp.ui.screens.settings.UserAvatar
import com.kesepain.kemoapp.ui.theme.LocalKemoDarkTheme

internal fun usesDockedWorkbench(width: Dp, height: Dp) = width >= 840.dp && width > height

internal fun tabletChatMaxWidth(workbenchOpen: Boolean) = if (workbenchOpen) 640.dp else 752.dp

@Composable
internal fun TabletWorkspace(
    section: WorkbenchSection,
    onSection: (WorkbenchSection) -> Unit,
    drawer: DrawerState,
    history: HistoryUi,
    historyActions: HistoryActions,
    onOpenHistory: () -> Unit,
    onNew: () -> Unit,
    onSearch: () -> Unit,
    accountName: String,
    avatar: ByteArray?,
    onTheme: (String) -> Unit,
    page: String?,
    @StringRes pageTitle: Int?,
    preview: RemoteFile?,
    detail: TabletDetail?,
    onBack: () -> Unit,
    onClosePage: () -> Unit,
    workbench: @Composable (() -> Unit) -> Unit,
    workbenchPage: @Composable (String) -> Unit,
    workbenchPreview: @Composable (RemoteFile) -> Unit,
    chat: @Composable (toggleWorkbench: () -> Unit, openReference: () -> Unit) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    BoxWithConstraints(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        val split = usesDockedWorkbench(maxWidth, maxHeight)
        var docked by rememberSaveable { mutableStateOf(true) }
        var floating by rememberSaveable { mutableStateOf(false) }
        val sections = rememberSaveableStateHolder()
        LaunchedEffect(split) { if (split) floating = false }
        val open = if (split) docked else floating
        val setOpen: (Boolean) -> Unit = { value ->
            if (!value) onClosePage()
            if (split) docked = value else {
                if (value) focus.clearFocus(force = true)
                floating = value
            }
        }
        val select: (WorkbenchSection) -> Unit = {
            onSection(it)
            setOpen(true)
        }
        val atRoot = page == null && preview == null && detail == null
        BackHandler(enabled = open && !drawer.isOpen && (!atRoot || !split)) {
            if (atRoot) setOpen(false) else onBack()
        }
        Row(Modifier.fillMaxSize()) {
            TabletRail(
                section.takeIf { open }, select, accountName, avatar, onTheme,
                history.allowChanges, onNew, onOpenHistory, onSearch,
            )
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
                val panelWidth = if (split) maxWidth * .43f else 350.dp.coerceAtMost(maxWidth * .88f)
                HistoryDrawer(
                    drawer, history, historyActions,
                    gesturesEnabled = false, tabletWidth = 264.dp,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxHeight().clipToBounds(), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.widthIn(max = tabletChatMaxWidth(open)).fillMaxSize()) {
                                    chat({ setOpen(!open) }, { select(WorkbenchSection.Reference) })
                                }
                            }
                            if (split && open) Spacer(Modifier.width(panelWidth).fillMaxHeight())
                        }
                        if (!split && open) {
                            Box(
                                Modifier.fillMaxSize().background(Color.Black.copy(alpha = .32f))
                                    .clickable(onClickLabel = stringResource(R.string.close)) { setOpen(false) },
                            )
                        }
                        TabletWorkPane(
                            open = open,
                            width = panelWidth,
                            docked = split,
                            modifier = Modifier.align(Alignment.CenterEnd),
                            section = section,
                            onSection = select,
                            onClose = { setOpen(false) },
                            onBack = onBack.takeUnless { atRoot },
                            title = preview?.name ?: detail?.title ?: pageTitle?.let { stringResource(it) }
                                ?: stringResource(R.string.tablet_workbench),
                            showTabs = atRoot,
                        ) {
                            when {
                                preview != null -> workbenchPreview(preview)
                                page != null -> if (page == "connect") {
                                    workbenchPage(page)
                                } else sections.SaveableStateProvider(page) { workbenchPage(page) }
                                else -> sections.SaveableStateProvider(section) {
                                    workbench { if (!split) setOpen(false) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabletWorkPane(
    open: Boolean,
    width: Dp,
    docked: Boolean,
    modifier: Modifier,
    section: WorkbenchSection,
    onSection: (WorkbenchSection) -> Unit,
    onClose: () -> Unit,
    onBack: (() -> Unit)?,
    title: String,
    showTabs: Boolean,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = open,
        modifier = modifier,
        enter = slideInHorizontally(KemoMotion.ease(KemoMotion.Panel)) { it } + fadeIn(KemoMotion.ease()),
        exit = slideOutHorizontally(KemoMotion.ease(KemoMotion.Panel)) { it } + fadeOut(KemoMotion.ease()),
    ) {
        Surface(
            modifier = Modifier.width(width).fillMaxHeight(),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
            shadowElevation = if (docked) 0.dp else 12.dp,
        ) {
            var paneFocused by remember { mutableStateOf(false) }
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .onFocusChanged { paneFocused = it.hasFocus }.focusGroup()
                    .then(if (paneFocused) Modifier.imePadding() else Modifier),
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) IconButton(onClick = onBack) {
                        KemoIcon(KemoGlyph.Back, stringResource(R.string.back))
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onClose) {
                        KemoIcon(KemoGlyph.Close, stringResource(R.string.tablet_close_workbench))
                    }
                }
                if (showTabs) WorkbenchTabs(section, onSection)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun TabletRail(
    selected: WorkbenchSection?,
    onSection: (WorkbenchSection) -> Unit,
    accountName: String,
    avatar: ByteArray?,
    onTheme: (String) -> Unit,
    canNew: Boolean,
    onNew: () -> Unit,
    onHistory: () -> Unit,
    onSearch: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalKemoDarkTheme.current
    Column(
        Modifier.width(64.dp).fillMaxHeight().background(colors.surfaceContainerLow)
            .statusBarsPadding().navigationBarsPadding().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            PhoneBrandMark(38.dp, square = true)
            IconButton(onClick = onNew, enabled = canNew) {
                KemoIcon(KemoGlyph.NewChat, stringResource(R.string.phone_new_chat), enabled = canNew)
            }
            IconButton(onClick = onHistory) { KemoIcon(KemoGlyph.History, stringResource(R.string.history)) }
            IconButton(onClick = onSearch) { KemoIcon(KemoGlyph.Search, stringResource(R.string.tablet_search)) }
            Spacer(Modifier.size(6.dp))
            WorkbenchSection.entries.forEach { section ->
                val glyph = when (section) {
                    WorkbenchSection.Overview -> KemoGlyph.Cron
                    WorkbenchSection.Plans -> KemoGlyph.TaskPlan
                    WorkbenchSection.Files -> KemoGlyph.Download
                    WorkbenchSection.Reference -> KemoGlyph.Knowledge
                    WorkbenchSection.Settings -> KemoGlyph.Configuration
                    WorkbenchSection.About -> return@forEach
                }
                FilledIconButton(
                    onClick = { onSection(section) },
                    modifier = Modifier.semantics { this.selected = selected == section },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (selected == section) colors.primaryContainer else Color.Transparent,
                        contentColor = if (selected == section) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    ),
                ) { KemoIcon(glyph, stringResource(section.label)) }
            }
        }
        IconButton(onClick = { onTheme(if (dark) "light" else "dark") }) {
            KemoIcon(
                KemoGlyph.Theme,
                stringResource(if (dark) R.string.phone_light_theme else R.string.phone_dark_theme),
            )
        }
        val accountLabel = stringResource(R.string.phone_account_management)
        IconButton(
            onClick = { onSection(WorkbenchSection.Settings) },
            modifier = Modifier.semantics { contentDescription = accountLabel },
        ) {
            UserAvatar(avatar, accountName, size = 34.dp, describe = false)
        }
    }
}
