package com.despesas.gestor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import com.despesas.gestor.ui.navigation.AppSideRail
import com.despesas.gestor.ui.screens.goals.GoalsScreen
import com.despesas.gestor.ui.screens.statement.StatementScreen
import com.despesas.gestor.ui.screens.transfers.TransfersScreen
import com.despesas.gestor.ui.screens.weekly.WeeklyScreen
import com.despesas.gestor.ui.theme.LocalWideLayout
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.despesas.gestor.ui.navigation.AppBottomBar
import com.despesas.gestor.ui.navigation.Routes
import com.despesas.gestor.ui.screens.balance.BalanceScreen
import com.despesas.gestor.ui.screens.capture.CaptureScreen
import com.despesas.gestor.ui.screens.categories.CategoriesScreen
import com.despesas.gestor.ui.screens.categories.CategoryDetailScreen
import com.despesas.gestor.ui.screens.categories.EditReceiptScreen
import com.despesas.gestor.ui.screens.categories.ReceiptDetailScreen
import com.despesas.gestor.ui.screens.fixed.FixedExpensesScreen
import com.despesas.gestor.ui.screens.home.HomeScreen
import com.despesas.gestor.ui.screens.settings.SettingsScreen
import com.despesas.gestor.ui.screens.shopping.ShoppingDetailScreen
import com.despesas.gestor.ui.screens.shopping.ShoppingScreen

@Composable
fun AppRoot() {
    val navController = rememberNavController()
    AskNotificationPermissionOnce()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Ecrãs largos (PC, tablet, telemóvel deitado) usam barra lateral.
    val wide = LocalConfiguration.current.screenWidthDp >= 720

    val topLevelRoutes = setOf(
        Routes.HOME, Routes.WEEKLY, Routes.CATEGORIES, Routes.FIXED, Routes.SHOPPING
    )
    val showNav = currentRoute in topLevelRoutes
    // "Categorias" abre a partir do Início, por isso destaca o Início.
    val selectedRoute = if (currentRoute == Routes.CATEGORIES) Routes.HOME else currentRoute

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    CompositionLocalProvider(LocalWideLayout provides wide) {
        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (wide && showNav) {
                AppSideRail(
                    selectedRoute = selectedRoute,
                    onSelect = ::navigateTab,
                    onCapture = { navController.navigate(Routes.CAPTURE) }
                )
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (!wide && showNav) {
                        AppBottomBar(
                            selectedRoute = selectedRoute,
                            onSelect = ::navigateTab,
                            onCapture = { navController.navigate(Routes.CAPTURE) }
                        )
                    }
                }
            ) { padding ->
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.padding(padding)
                ) {
                    appGraph(navController, ::navigateTab)
                }
            }
        }
    }
}

private fun NavGraphBuilder.appGraph(
    navController: androidx.navigation.NavHostController,
    navigateTab: (String) -> Unit
) {
    composable(Routes.HOME) {
        HomeScreen(
            onCapture = { navController.navigate(Routes.CAPTURE) },
            onOpenBalance = { navController.navigate(Routes.BALANCE) },
            onOpenCategory = { navController.navigate(Routes.categoryDetail(it)) },
            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            onOpenCategories = { navController.navigate(Routes.CATEGORIES) },
            onOpenWeek = { navigateTab(Routes.WEEKLY) },
            onOpenBills = { navigateTab(Routes.FIXED) },
            onOpenGoals = { navController.navigate(Routes.GOALS) },
            onOpenStatement = { navController.navigate(Routes.STATEMENT) },
            onOpenTransfers = { navController.navigate(Routes.TRANSFERS) }
        )
    }

    composable(Routes.GOALS) {
        GoalsScreen(onBack = { navController.popBackStack() })
    }

    composable(Routes.STATEMENT) {
        StatementScreen(
            onBack = { navController.popBackStack() },
            onOpenTransfers = { navController.navigate(Routes.TRANSFERS) }
        )
    }

    composable(Routes.TRANSFERS) {
        TransfersScreen(onBack = { navController.popBackStack() })
    }

    composable(Routes.WEEKLY) {
        WeeklyScreen(onOpenReceipt = { navController.navigate(Routes.receiptDetail(it)) })
    }

    composable(Routes.CATEGORIES) {
        CategoriesScreen(
            onOpenCategory = { navController.navigate(Routes.categoryDetail(it)) }
        )
    }

    composable(
        route = Routes.CATEGORY_DETAIL,
        arguments = listOf(navArgument("categoryId") { type = NavType.StringType })
    ) { entry ->
        val categoryId = entry.arguments?.getString("categoryId").orEmpty()
        CategoryDetailScreen(
            categoryId = categoryId,
            onBack = { navController.popBackStack() },
            onOpenReceipt = { navController.navigate(Routes.receiptDetail(it)) }
        )
    }

    composable(
        route = Routes.RECEIPT_DETAIL,
        arguments = listOf(navArgument("receiptId") { type = NavType.LongType })
    ) { entry ->
        val receiptId = entry.arguments?.getLong("receiptId") ?: 0L
        ReceiptDetailScreen(
            receiptId = receiptId,
            onBack = { navController.popBackStack() },
            onEdit = { navController.navigate(Routes.receiptEdit(it)) }
        )
    }

    composable(
        route = Routes.RECEIPT_EDIT,
        arguments = listOf(navArgument("receiptId") { type = NavType.LongType })
    ) { entry ->
        val receiptId = entry.arguments?.getLong("receiptId") ?: 0L
        EditReceiptScreen(
            receiptId = receiptId,
            onDone = { navController.popBackStack() }
        )
    }

    composable(Routes.SETTINGS) {
        SettingsScreen(onBack = { navController.popBackStack() })
    }

    composable(Routes.CAPTURE) {
        CaptureScreen(
            onClose = { navController.popBackStack() },
            onSaved = { navController.popBackStack() }
        )
    }

    composable(Routes.FIXED) {
        FixedExpensesScreen()
    }

    composable(Routes.BALANCE) {
        BalanceScreen(onBack = { navController.popBackStack() })
    }

    composable(Routes.SHOPPING) {
        ShoppingScreen(
            onOpenList = { navController.navigate(Routes.shoppingDetail(it)) }
        )
    }

    composable(
        route = Routes.SHOPPING_DETAIL,
        arguments = listOf(navArgument("listId") { type = NavType.LongType })
    ) { entry ->
        val listId = entry.arguments?.getLong("listId") ?: 0L
        ShoppingDetailScreen(
            listId = listId,
            onBack = { navController.popBackStack() }
        )
    }
}

/**
 * Pede uma única vez a permissão de notificações (Android 13+), usada pelos
 * alertas de orçamento e lembretes de contas.
 */
@Composable
private fun AskNotificationPermissionOnce() {
    if (android.os.Build.VERSION.SDK_INT < 33) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("budget_alerts", android.content.Context.MODE_PRIVATE)
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted && !prefs.getBoolean("asked_permission", false)) {
            prefs.edit().putBoolean("asked_permission", true).apply()
            launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
