package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ActiveScreen
import com.example.model.MainTab
import com.example.model.SettingsCategory
import com.example.ui.screens.AccountGroupsDialog
import com.example.ui.screens.AccountWebScreen
import com.example.ui.screens.AddAccountDialog
import com.example.ui.screens.ApprovalsBottomSheet
import com.example.ui.screens.ApprovalsScreen
import com.example.ui.screens.ArtifactsScreen
import com.example.ui.screens.CreateGroupDialog
import com.example.ui.screens.EditAccountSheet
import com.example.ui.screens.GroupDetailScreen
import com.example.ui.screens.GroupProfileScreen
import com.example.ui.screens.MeScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.MuseSpacesScreen
import com.example.ui.screens.SwipeableSettingsScreen
import com.example.ui.screens.WorkspaceSubScreen
import com.example.ui.theme.DiehaoTheme
import com.example.ui.theme.ToneColors
import com.example.viewmodel.DiehaoViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            DiehaoApp()
        }
    }
}

@Composable
fun DiehaoApp(viewModel: DiehaoViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddAccount by remember { mutableStateOf(false) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var showAccountGroups by remember { mutableStateOf(false) }
    var showApprovalsSheet by remember { mutableStateOf(false) }
    var editingAccountId by remember { mutableStateOf<String?>(null) }
    var openSyncSheetSignal by remember { mutableStateOf(0) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    DiehaoTheme(
        themeMode = state.settings.themeMode,
        fontScale = state.settings.fontScale,
        useDynamicColor = state.settings.dynamicColors,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 680.dp
            val showChrome = state.activeScreen is ActiveScreen.Tabs

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (showChrome && !useNavRail) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = state.selectedTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = {
                                            TabBadgeIcon(
                                                tab = tab,
                                                selected = selected,
                                                approvalBadgeCount = if (tab == MainTab.APPROVALS) state.pendingApprovalCount else 0,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (showChrome && useNavRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            MainTab.entries.forEach { tab ->
                                val selected = state.selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        TabBadgeIcon(
                                            tab = tab,
                                            selected = selected,
                                            approvalBadgeCount = if (tab == MainTab.APPROVALS) state.pendingApprovalCount else 0,
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (val screen = state.activeScreen) {
                            ActiveScreen.Tabs -> {
                                when (state.selectedTab) {
                                    MainTab.HOME -> MessagesScreen(
                                        state = state,
                                        onSelectHomeMode = viewModel::selectHomeMode,
                                        onToggleCompactGrid = viewModel::toggleCompactHomeGrid,
                                        onOpenGroup = viewModel::openGroup,
                                        onOpenGroupProfile = viewModel::openGroupProfile,
                                        onOpenApprovals = { showApprovalsSheet = true },
                                        onUpdateGroupWorkflowMode = { groupId, mode ->
                                            viewModel.updateGroupWorkflow(groupId = groupId, mode = mode)
                                        },
                                        onAdjustGroupSubAgents = viewModel::adjustGroupSubAgents,
                                        onOpenAccount = { viewModel.openAccount(it) },
                                        onEditAccount = { editingAccountId = it },
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onOpenAccountGroups = { showAccountGroups = true },
                                        onSmartSwitch = {
                                            val best = state.accounts.maxByOrNull { it.quotaPercent }
                                            if (best != null) {
                                                viewModel.openAccount(best.id)
                                                viewModel.showMessage("Smart Switch ke ${best.name} (${best.quotaPercent}%)")
                                            }
                                        },
                                        onToggleMultiSelect = viewModel::toggleMultiSelect,
                                        onToggleAccountSelect = viewModel::toggleAccountSelection,
                                        onBatchDelete = viewModel::batchDeleteSelected,
                                        onBatchSetGroup = viewModel::batchSetGroupSelected,
                                        onBatchToggleLightweight = viewModel::batchToggleLightweightSelected,
                                        onToggleSort = viewModel::toggleSortOrder,
                                        onSyncAllLiveSessions = viewModel::syncAllLiveSessions,
                                        onClearDemoData = viewModel::clearDemoDataForFreshStart,
                                        onOpenMaamImport = {
                                            viewModel.selectTab(MainTab.ME)
                                            openSyncSheetSignal++
                                        },
                                        onShowAddAccount = { showAddAccount = true },
                                        onShowCreateGroup = { showCreateGroup = true },
                                        onOpenBroadcastSettings = {
                                            viewModel.openSettings(SettingsCategory.BROADCAST)
                                        },
                                    )

                                    MainTab.SPACES -> MuseSpacesScreen(
                                        accounts = state.accounts,
                                        spaces = state.museSpaces,
                                        initialAccountId = state.selectedSpaceAccountId,
                                        onOpenSpaceInWeb = { accountId, spaceUrl, spaceTitle ->
                                            viewModel.openAccount(accountId, targetUrl = spaceUrl, spaceTitle = spaceTitle)
                                        },
                                        onOpenAccountWebToSync = { accountId ->
                                            viewModel.openAccount(accountId)
                                        },
                                        onAddSpace = viewModel::addMuseSpace,
                                        onDeleteSpace = viewModel::deleteMuseSpace,
                                        onSaveSpaceAsArtifact = { title, fileName, type, source, sender, groupName, content ->
                                            viewModel.addArtifact(title, fileName, type, source, sender, groupName, content)
                                        },
                                    )

                                    MainTab.APPROVALS -> ApprovalsScreen(
                                        approvals = state.pendingApprovals,
                                        history = state.approvalHistory,
                                        onApprove = viewModel::approveRequest,
                                        onReject = viewModel::rejectRequest,
                                        onTakeOver = viewModel::takeOverRequest,
                                        onClearHistory = viewModel::clearApprovalHistory,
                                    )

                                    MainTab.ARTIFACTS -> ArtifactsScreen(
                                        artifacts = state.artifacts,
                                        accounts = state.accounts,
                                        groups = state.groups,
                                        onAddArtifact = viewModel::addArtifact,
                                        onDeleteArtifact = viewModel::deleteArtifact,
                                        onNotify = viewModel::showMessage,
                                    )

                                    MainTab.ME -> MeScreen(
                                        state = state,
                                        openSyncSheetSignal = openSyncSheetSignal,
                                        onOpenMuseSpaces = { viewModel.openMuseSpaces() },
                                        onOpenApprovals = { viewModel.openApprovalsTab() },
                                        onOpenWorkspace = viewModel::openWorkspace,
                                        onOpenSettings = viewModel::openSettings,
                                        onCycleTheme = viewModel::cycleThemeMode,
                                        onAddProxyPool = viewModel::addProxyPool,
                                        onDeleteProxyPool = viewModel::deleteProxyPool,
                                        onTestProxyPoolLatency = viewModel::testProxyPoolLatency,
                                        onUpdateCloudSync = viewModel::updateCloudSync,
                                        onImportMaam = viewModel::importMaamBackup,
                                        onExportMaam = viewModel::exportMaamBackup,
                                        onTestWebDav = viewModel::testWebDavConnection,
                                        onUploadWebDav = viewModel::uploadBackupToWebDav,
                                        onDownloadWebDav = viewModel::downloadBackupFromWebDav,
                                        onNotify = viewModel::showMessage,
                                    )
                                }
                            }

                            is ActiveScreen.GroupDetail -> {
                                val group = state.groups.find { it.id == screen.groupId }
                                if (group != null) {
                                    GroupDetailScreen(
                                        group = group,
                                        accounts = state.accounts,
                                        templates = state.templates,
                                        notes = state.notes,
                                        pendingApprovalCount = state.pendingApprovalCount,
                                        onBack = viewModel::navigateBackToTabs,
                                        onOpenGroupProfile = { viewModel.openGroupProfile(group.id) },
                                        onOpenApprovals = { showApprovalsSheet = true },
                                        onSendMessage = { text, reply, attachmentName ->
                                            viewModel.sendGroupMessage(group.id, text, reply, attachmentName)
                                        },
                                        onToggleTarget = { viewModel.toggleGroupTarget(group.id, it) },
                                        onClearTargets = { viewModel.clearGroupTargets(group.id) },
                                        onPinMessage = { viewModel.pinMessageToContext(group.id, it) },
                                        onSaveMessageAsArtifact = { msg ->
                                            viewModel.saveMessageAsArtifact(group.name, msg)
                                        },
                                    )
                                } else {
                                    viewModel.navigateBackToTabs()
                                }
                            }

                            is ActiveScreen.GroupProfile -> {
                                val group = state.groups.find { it.id == screen.groupId }
                                if (group != null) {
                                    GroupProfileScreen(
                                        group = group,
                                        allAccounts = state.accounts,
                                        onBack = { viewModel.openGroup(group.id) },
                                        onEditGroup = { name, ids, avatarUri, accentIdx ->
                                            viewModel.editGroup(group.id, name, ids, avatarUri, accentIdx)
                                        },
                                        onUpdateGroupAvatar = { avatarUri, accentIdx ->
                                            viewModel.updateGroupAvatar(group.id, avatarUri, accentIdx)
                                        },
                                        onUpdateWorkflow = { mode, hops, rounds, seePeer, rev, cmdId ->
                                            viewModel.updateGroupWorkflow(group.id, mode, hops, rounds, seePeer, rev, cmdId)
                                        },
                                        onUpdateSharedContext = { viewModel.updateGroupSharedContext(group.id, it) },
                                        onAddSharedSkill = { n, p -> viewModel.addGroupSharedSkill(group.id, n, p) },
                                        onToggleSharedSkill = { viewModel.toggleGroupSharedSkill(group.id, it) },
                                        onDeleteSharedSkill = { viewModel.deleteGroupSharedSkill(group.id, it) },
                                        onNewTopic = { keep -> viewModel.startNewGroupTopic(group.id, keep) },
                                        onClearMessages = { viewModel.clearGroupMessages(group.id) },
                                        onPinConclusion = { viewModel.pinLatestConclusion(group.id) },
                                        onDeleteGroup = { viewModel.deleteGroup(group.id) },
                                    )
                                } else {
                                    viewModel.navigateBackToTabs()
                                }
                            }

                            is ActiveScreen.AccountWeb -> {
                                val account = state.accounts.find { it.id == screen.accountId }
                                if (account != null) {
                                    AccountWebScreen(
                                        account = account,
                                        allAccounts = state.accounts,
                                        cookieVault = viewModel.cookieVault,
                                        resolvedProxyUrl = viewModel.resolveProxyUrlForAccount(account),
                                        targetUrl = screen.targetUrl,
                                        spaceTitle = screen.spaceTitle,
                                        onBack = viewModel::navigateBackToTabs,
                                        onSwitchAccount = { viewModel.openAccount(it) },
                                        onToggleMode = { viewModel.toggleAccountMode(account.id) },
                                        onEditAccount = { editingAccountId = account.id },
                                        onSessionCaptured = { count ->
                                            viewModel.onWebViewSessionCaptured(account.id, count)
                                        },
                                        onSyncMuseSpaces = { discovered ->
                                            viewModel.syncMuseSpacesFromWeb(account.id, discovered)
                                        },
                                        onNotify = viewModel::showMessage,
                                    )
                                } else {
                                    viewModel.navigateBackToTabs()
                                }
                            }

                            ActiveScreen.Workspace -> WorkspaceSubScreen(
                                state = state,
                                onBack = viewModel::navigateBackToTabs,
                                onAddNote = viewModel::addNote,
                                onDeleteNote = viewModel::deleteNote,
                                onAddTemplate = viewModel::addTemplate,
                                onDeleteTemplate = viewModel::deleteTemplate,
                                onAddCustomSite = viewModel::addCustomSite,
                                onDeleteCustomSite = viewModel::deleteCustomSite,
                                onAddExternalAgent = viewModel::addExternalAgent,
                                onDeleteExternalAgent = viewModel::deleteExternalAgent,
                                onTestExternalAgent = viewModel::testExternalAgentConnection,
                                onUpdateLocalBrain = viewModel::updateLocalBrain,
                                onTestLocalBrain = viewModel::testLocalBrainConnection,
                            )

                            is ActiveScreen.Settings -> SwipeableSettingsScreen(
                                state = state,
                                initialCategory = screen.initialCategory,
                                onUpdateSettings = viewModel::updateSettings,
                                onRunBroadcast = viewModel::runRealBroadcast,
                                onTestUpstreamProxy = viewModel::testUpstreamProxy,
                                onClose = viewModel::navigateBackToTabs,
                                onNotify = viewModel::showMessage,
                            )
                        }
                    }
                }
            }
        }

        if (showAddAccount) {
            AddAccountDialog(
                accountGroups = state.accountGroups,
                proxyPools = state.proxyPools,
                onDismiss = { showAddAccount = false },
                onConfirm = { name, platform, proxy, groupTag, timezone, avatarUri ->
                    viewModel.addAccount(name, platform, proxy, groupTag, timezone, avatarUri)
                    showAddAccount = false
                },
            )
        }

        if (showCreateGroup) {
            CreateGroupDialog(
                accounts = state.accounts,
                onDismiss = { showCreateGroup = false },
                onConfirm = { name, memberIds, avatarUri, accentIndex ->
                    viewModel.createGroup(name, memberIds, avatarUri, accentIndex)
                    showCreateGroup = false
                },
            )
        }

        if (showAccountGroups) {
            AccountGroupsDialog(
                groups = state.accountGroups,
                onAddGroup = viewModel::addAccountGroup,
                onDeleteGroup = viewModel::deleteAccountGroup,
                onDismiss = { showAccountGroups = false },
            )
        }

        if (showApprovalsSheet) {
            ApprovalsBottomSheet(
                approvals = state.pendingApprovals,
                onDismiss = { showApprovalsSheet = false },
                onApprove = viewModel::approveRequest,
                onReject = viewModel::rejectRequest,
                onTakeOver = { approvalId ->
                    showApprovalsSheet = false
                    viewModel.takeOverRequest(approvalId)
                },
            )
        }

        val editAcc = editingAccountId?.let { id -> state.accounts.find { it.id == id } }
        if (editAcc != null) {
            EditAccountSheet(
                account = editAcc,
                accountGroups = state.accountGroups,
                proxyPools = state.proxyPools,
                onDismiss = { editingAccountId = null },
                onSave = { name, groupTag, proxy, tz, lw, avatarUri ->
                    viewModel.updateAccount(editAcc.id, name, groupTag, proxy, tz, lw, avatarUri)
                },
                onTogglePin = { viewModel.toggleAccountPin(editAcc.id) },
                onImportCookie = { viewModel.importAccountCookie(editAcc.id, it) },
                onClearSession = { viewModel.clearAccountSession(editAcc.id) },
                onDelete = { viewModel.deleteAccount(editAcc.id) },
                onNotify = viewModel::showMessage,
            )
        }
    }
}

@Composable
private fun TabBadgeIcon(
    tab: MainTab,
    selected: Boolean,
    approvalBadgeCount: Int,
) {
    if (approvalBadgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = ToneColors.Rose,
                    contentColor = androidx.compose.ui.graphics.Color.White,
                ) {
                    Text(if (approvalBadgeCount > 99) "99+" else "$approvalBadgeCount")
                }
            },
        ) {
            Icon(
                imageVector = tabIcon(tab, selected),
                contentDescription = "${tab.label} ($approvalBadgeCount menunggu)",
            )
        }
    } else {
        Icon(
            imageVector = tabIcon(tab, selected),
            contentDescription = tab.label,
        )
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean): ImageVector = when (tab) {
    MainTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    MainTab.SPACES -> if (selected) Icons.Filled.Layers else Icons.Outlined.Layers
    MainTab.APPROVALS -> if (selected) Icons.Filled.Notifications else Icons.Outlined.Notifications
    MainTab.ARTIFACTS -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
    MainTab.ME -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
}
