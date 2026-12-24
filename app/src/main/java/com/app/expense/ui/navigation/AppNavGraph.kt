package com.app.expense.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.app.expense.R
import com.app.expense.domain.model.TransactionType
import com.app.expense.ui.components.QuickAddBottomSheet
import com.app.expense.ui.history.HistoryScreen
import com.app.expense.ui.home.HomeScreen
import com.app.expense.ui.onboarding.OnboardingScreen
import com.app.expense.ui.reports.ReportsScreen
import com.app.expense.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

private object RootRoute {
    const val ONBOARDING = "onboarding"
    const val MAIN = "main"
}

@Composable
fun AppNavGraph(
    isOnboardingCompleted: Boolean,
) {
    val rootNavController = rememberNavController()
    val startDestination = if (isOnboardingCompleted) {
        RootRoute.MAIN
    } else {
        RootRoute.ONBOARDING
    }

    NavHost(
        navController = rootNavController,
        startDestination = startDestination,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(RootRoute.ONBOARDING) {
            OnboardingScreen(
                onOnboardingCompleted = {
                    rootNavController.navigate(RootRoute.MAIN) {
                        popUpTo(RootRoute.ONBOARDING) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(RootRoute.MAIN) {
            MainNavigationShell()
        }
    }
}

@Composable
private fun MainNavigationShell(
    shellViewModel: MainShellViewModel = hiltViewModel(),
) {
    val tabNavController = rememberNavController()
    val backStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var isQuickAddVisible by rememberSaveable { mutableStateOf(false) }
    var editingTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var quickAddInitialType by rememberSaveable { mutableStateOf(TransactionType.EXPENSE) }
    var autoLaunchReceiptPicker by rememberSaveable { mutableStateOf(false) }
    var pendingHistoryWalletId by rememberSaveable { mutableStateOf<Long?>(null) }

    fun navigateToTab(tab: BottomNavTab) {
        tabNavController.navigate(tab.route) {
            popUpTo(tabNavController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun showUndoSnackbar(message: String, onUndo: () -> Unit) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short, // 4 seconds (SPEC.md Section 6.2)
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndo()
            }
        }
    }

    fun showInfoSnackbar(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short,
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            BottomNavBar(
                currentRoute = currentRoute,
                onSelectTab = ::navigateToTab,
                onQuickAddClick = {
                    editingTransactionId = null
                    quickAddInitialType = TransactionType.EXPENSE
                    autoLaunchReceiptPicker = false
                    isQuickAddVisible = true
                },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = BottomNavTab.HOME.route,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable(BottomNavTab.HOME.route) {
                HomeScreen(
                    contentPadding = innerPadding,
                    onSeeAllTransactions = {
                        pendingHistoryWalletId = null
                        navigateToTab(BottomNavTab.HISTORY)
                    },
                    onOpenReports = { navigateToTab(BottomNavTab.REPORTS) },
                    onWalletClick = { walletId ->
                        pendingHistoryWalletId = walletId
                        navigateToTab(BottomNavTab.HISTORY)
                    },
                    onQuickAddWithType = { type ->
                        editingTransactionId = null
                        quickAddInitialType = type
                        autoLaunchReceiptPicker = false
                        isQuickAddVisible = true
                    },
                    onEditTransaction = { txId ->
                        editingTransactionId = txId
                        quickAddInitialType = TransactionType.EXPENSE
                        autoLaunchReceiptPicker = false
                        isQuickAddVisible = true
                    },
                    onScanReceiptClick = {
                        editingTransactionId = null
                        quickAddInitialType = TransactionType.EXPENSE
                        autoLaunchReceiptPicker = true
                        isQuickAddVisible = true
                    },
                    onShowUndoSnackbar = ::showUndoSnackbar,
                    onShowInfoSnackbar = ::showInfoSnackbar,
                )
            }
            composable(BottomNavTab.HISTORY.route) {
                HistoryScreen(
                    contentPadding = innerPadding,
                    initialWalletFilterId = pendingHistoryWalletId,
                    onInitialWalletFilterConsumed = { pendingHistoryWalletId = null },
                    onEditTransaction = { txId ->
                        editingTransactionId = txId
                        quickAddInitialType = TransactionType.EXPENSE
                        autoLaunchReceiptPicker = false
                        isQuickAddVisible = true
                    },
                    onShowUndoSnackbar = ::showUndoSnackbar,
                )
            }
            composable(BottomNavTab.REPORTS.route) {
                ReportsScreen(
                    contentPadding = innerPadding,
                    onEditTransaction = { txId ->
                        editingTransactionId = txId
                        quickAddInitialType = TransactionType.EXPENSE
                        autoLaunchReceiptPicker = false
                        isQuickAddVisible = true
                    },
                )
            }
            composable(BottomNavTab.SETTINGS.route) {
                SettingsScreen(
                    contentPadding = innerPadding,
                    onShowMessage = ::showInfoSnackbar,
                )
            }
        }
    }

    if (isQuickAddVisible) {
        QuickAddBottomSheet(
            editingTransactionId = editingTransactionId,
            initialType = quickAddInitialType,
            autoLaunchReceiptPicker = autoLaunchReceiptPicker,
            onDismiss = {
                isQuickAddVisible = false
                editingTransactionId = null
                quickAddInitialType = TransactionType.EXPENSE
                autoLaunchReceiptPicker = false
            },
            onSaved = { isEdit ->
                isQuickAddVisible = false
                editingTransactionId = null
                quickAddInitialType = TransactionType.EXPENSE
                autoLaunchReceiptPicker = false
                val msg = context.getString(
                    if (isEdit) R.string.quick_add_updated_snackbar else R.string.quick_add_saved_snackbar,
                )
                showInfoSnackbar(msg)
            },
            onDeleted = { deletedTx ->
                isQuickAddVisible = false
                editingTransactionId = null
                quickAddInitialType = TransactionType.EXPENSE
                autoLaunchReceiptPicker = false
                showUndoSnackbar(context.getString(R.string.history_deleted_snackbar)) {
                    shellViewModel.restoreTransaction(deletedTx)
                }
            },
            onVoiceUnavailable = {
                showInfoSnackbar(context.getString(R.string.quick_add_voice_unavailable))
            },
        )
    }
}
