package com.app.expense.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.app.expense.R
import com.app.expense.ui.components.EmptyState
import com.app.expense.ui.history.HistoryScreen
import com.app.expense.ui.home.HomeScreen
import com.app.expense.ui.onboarding.OnboardingScreen
import com.app.expense.ui.reports.ReportsScreen
import com.app.expense.ui.settings.SettingsScreen
import com.app.expense.ui.theme.AppSpacing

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainNavigationShell() {
    val tabNavController = rememberNavController()
    val backStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var showQuickAddSheet by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            BottomNavBar(
                currentRoute = currentRoute,
                onSelectTab = { tab ->
                    tabNavController.navigate(tab.route) {
                        popUpTo(tabNavController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onQuickAddClick = { showQuickAddSheet = true },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = BottomNavTab.HOME.route,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable(BottomNavTab.HOME.route) {
                HomeScreen(contentPadding = innerPadding)
            }
            composable(BottomNavTab.HISTORY.route) {
                HistoryScreen(contentPadding = innerPadding)
            }
            composable(BottomNavTab.REPORTS.route) {
                ReportsScreen(contentPadding = innerPadding)
            }
            composable(BottomNavTab.SETTINGS.route) {
                SettingsScreen(contentPadding = innerPadding)
            }
        }
    }

    if (showQuickAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuickAddSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(
                topStart = AppSpacing.BottomSheetTopCorner,
                topEnd = AppSpacing.BottomSheetTopCorner,
            ),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.quick_add_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                EmptyState(
                    icon = Icons.Rounded.Bolt,
                    title = stringResource(R.string.quick_add_phase1_placeholder_title),
                    subtitle = stringResource(R.string.quick_add_phase1_placeholder_body),
                )

                Button(
                    onClick = { showQuickAddSheet = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(text = stringResource(R.string.action_close))
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
