package com.ojolfund.app.ui

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ojolfund.app.OjolFundApplication
import com.ojolfund.app.data.local.ThemeMode
import com.ojolfund.app.ui.components.OjolBottomBar
import com.ojolfund.app.ui.components.avatarFile
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.screens.AddExpenseScreen
import com.ojolfund.app.ui.screens.AddOrderScreen
import com.ojolfund.app.ui.screens.ChangePasswordScreen
import com.ojolfund.app.ui.screens.EditProfileScreen
import com.ojolfund.app.ui.screens.FuelScreen
import com.ojolfund.app.ui.screens.HomeScreen
import com.ojolfund.app.ui.screens.LoginScreen
import com.ojolfund.app.ui.screens.ProfileScreen
import com.ojolfund.app.ui.screens.RegisterScreen
import com.ojolfund.app.ui.screens.ReportScreen
import com.ojolfund.app.ui.screens.ShiftScreen
import com.ojolfund.app.ui.screens.SplashScreen
import com.ojolfund.app.ui.screens.SummaryScreen
import com.ojolfund.app.ui.screens.TargetScreen
import com.ojolfund.app.ui.screens.TransactionsScreen
import com.ojolfund.app.ui.screens.VehicleScreen
import com.ojolfund.app.ui.screens.WelcomeScreen
import com.ojolfund.app.ui.theme.OjolColors
import com.ojolfund.app.viewmodel.AuthViewModel
import com.ojolfund.app.viewmodel.LedgerViewModel
import com.ojolfund.app.viewmodel.PlanViewModel
import com.ojolfund.app.viewmodel.ProfileViewModel
import com.ojolfund.app.viewmodel.SaveResult
import com.ojolfund.app.viewmodel.ShiftViewModel
import com.ojolfund.app.viewmodel.SummaryViewModel
import com.ojolfund.app.viewmodel.VehicleViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

object Routes {
    const val WELCOME = "welcome"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val TRANSACTIONS = "transactions"
    const val SHIFT = "shift"
    const val VEHICLE = "vehicle"
    const val PROFILE = "profile"
    const val EDIT_PROFILE = "edit_profile"
    const val CHANGE_PASSWORD = "change_password"
    const val ADD_EXPENSE = "add_expense"
    const val ADD_ORDER = "add_order"
    const val FUEL = "fuel"
    const val SUMMARY = "summary"
    const val REPORT = "report"
    const val TARGET = "target"
    const val TRANSACTION_FORM = "transaction_form"
    const val TRANSACTION_EDIT = "transaction_edit/{id}"
    const val TRANSACTION_DETAIL = "transaction_detail/{id}"

    fun transactionEdit(id: String) = "transaction_edit/$id"

    fun transactionDetail(id: String) = "transaction_detail/$id"

    val mainTabs = setOf(HOME, TRANSACTIONS, SHIFT, VEHICLE, PROFILE)

    /** Layar detail yang tetap menampilkan bottom bar (tidak ada tab yang terpilih). */
    val withBottomBar = mainTabs + setOf(SUMMARY, REPORT, TARGET)
}

@Composable
fun OjolFundApp(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    sessionExpired: Flow<Unit> = emptyFlow()
) {
    val nav = rememberNavController()
    val authVm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
    val ledgerVm: LedgerViewModel = viewModel(factory = LedgerViewModel.Factory)
    val planVm: PlanViewModel = viewModel(factory = PlanViewModel.Factory)
    val vehicleVm: VehicleViewModel = viewModel(factory = VehicleViewModel.Factory)
    val shiftVm: ShiftViewModel = viewModel(factory = ShiftViewModel.Factory)

    val tokenStore = (LocalContext.current.applicationContext as OjolFundApplication).container.tokenStore
    // null = masih membaca penyimpanan; NavHost baru dibuat setelah itu agar tujuan awalnya tepat.
    val loggedIn by produceState<Boolean?>(null) { value = tokenStore.getToken() != null }
    val profileVm: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory)

    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    var showSplash by rememberSaveable { mutableStateOf(true) }

    val context = LocalContext.current
    LaunchedEffect(sessionExpired) {
        sessionExpired.collect {
            authVm.resetForm()
            ledgerVm.clear()
            vehicleVm.clear()
            shiftVm.clear()
            planVm.clear()
            context.toast("Sesi berakhir. Silakan masuk lagi.")
            // Welcome tetap di bawah layar Masuk agar tombol kembali tidak menuju layar kosong.
            nav.navigate(Routes.WELCOME) { popUpTo(nav.graph.id) { inclusive = true } }
            nav.navigate(Routes.LOGIN)
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (loggedIn != null) {
            AppScaffold(
                nav, authVm, ledgerVm, planVm, profileVm, vehicleVm, shiftVm,
                loggedIn == true, currentRoute, themeMode, onThemeModeChange
            )
        }
        AnimatedVisibility(visible = showSplash, exit = fadeOut(tween(SPLASH_FADE_MS))) {
            SplashScreen(
                onFinished = { showSplash = false },
                // Menelan sentuhan agar layar di bawah splash tidak bisa ditekan.
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
            )
        }
    }
}

@Composable
private fun AppScaffold(
    nav: NavHostController,
    authVm: AuthViewModel,
    ledgerVm: LedgerViewModel,
    planVm: PlanViewModel,
    profileVm: ProfileViewModel,
    vehicleVm: VehicleViewModel,
    shiftVm: ShiftViewModel,
    loggedIn: Boolean,
    currentRoute: String?,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    Scaffold(
        containerColor = OjolColors.Canvas,
        bottomBar = {
            if (currentRoute in Routes.withBottomBar) {
                OjolBottomBar(currentRoute = currentRoute) { route -> nav.navigateTab(route) }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = if (loggedIn) Routes.HOME else Routes.WELCOME,
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .background(OjolColors.Canvas),
            enterTransition = { screenEnter() },
            exitTransition = { screenExit() },
            popEnterTransition = { screenPopEnter() },
            popExitTransition = { screenPopExit() }
        ) {
            composable(Routes.WELCOME) {
                val activity = LocalActivity.current
                WelcomeScreen(
                    onStart = {
                        authVm.resetForm()
                        nav.navigate(Routes.REGISTER)
                    },
                    onLogin = {
                        authVm.resetForm()
                        nav.navigate(Routes.LOGIN)
                    },
                    onBack = { activity?.finish() }
                )
            }
            composable(Routes.LOGIN) {
                LoginScreen(
                    vm = authVm,
                    onBack = { nav.popBackStack() },
                    onLoggedIn = { nav.navigateToMain() },
                    onRegister = {
                        authVm.resetForm()
                        nav.navigate(Routes.REGISTER) { popUpTo(Routes.LOGIN) { inclusive = true } }
                    }
                )
            }
            composable(Routes.REGISTER) {
                RegisterScreen(
                    vm = authVm,
                    onBack = { nav.popBackStack() },
                    // Email terisi otomatis + banner sukses di layar Masuk.
                    onRegistered = { nav.navigate(Routes.LOGIN) { popUpTo(Routes.REGISTER) { inclusive = true } } },
                    onLogin = {
                        authVm.resetForm()
                        nav.navigate(Routes.LOGIN) { popUpTo(Routes.REGISTER) { inclusive = true } }
                    }
                )
            }
            composable(Routes.HOME) {
                val profile by profileVm.profile.collectAsState()
                HomeScreen(
                    ledgerVm = ledgerVm,
                    summaryVm = viewModel(factory = SummaryViewModel.Factory),
                    userName = profile?.name,
                    onAddExpense = { nav.navigate(Routes.ADD_EXPENSE) },
                    onAddOrder = { nav.navigate(Routes.ADD_ORDER) },
                    onFuel = { nav.navigate(Routes.FUEL) },
                    onStartShift = { nav.navigateTab(Routes.SHIFT) },
                    onSeeAll = { nav.navigateTab(Routes.TRANSACTIONS) },
                    onSummary = { nav.navigate(Routes.SUMMARY) },
                    onReport = { nav.navigate(Routes.REPORT) },
                    onTarget = { nav.navigate(Routes.TARGET) },
                    onProfile = { nav.navigateTab(Routes.PROFILE) }
                )
            }
            composable(Routes.TRANSACTIONS) {
                TransactionsScreen(
                    ledgerVm = ledgerVm,
                    onAddTransaction = { nav.navigate(Routes.TRANSACTION_FORM) },
                    onOpenTransaction = { id -> nav.navigate(Routes.transactionDetail(id)) },
                    onProfile = { nav.navigateTab(Routes.PROFILE) }
                )
            }
            composable(Routes.TRANSACTION_FORM) {
                TransactionFormRoute(ledgerVm = ledgerVm, editId = null, onBack = { nav.popBackStack() })
            }
            composable(
                route = Routes.TRANSACTION_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                TransactionDetailRoute(
                    ledgerVm = ledgerVm,
                    id = id,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate(Routes.transactionEdit(id)) }
                )
            }
            composable(
                route = Routes.TRANSACTION_EDIT,
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                TransactionFormRoute(ledgerVm = ledgerVm, editId = id, onBack = { nav.popBackStack() })
            }
            composable(Routes.SHIFT) {
                val vehicle by vehicleVm.state.collectAsState()
                LaunchedEffect(Unit) { vehicleVm.load() }
                ShiftScreen(
                    vm = shiftVm,
                    vehicleId = vehicle.vehicle?.id,
                    vehicleName = vehicle.vehicle?.name,
                    onProfile = { nav.navigateTab(Routes.PROFILE) }
                )
            }
            composable(Routes.VEHICLE) {
                VehicleScreen(
                    vm = vehicleVm,
                    onAddFuel = { nav.navigate(Routes.FUEL) },
                    onProfile = { nav.navigateTab(Routes.PROFILE) }
                )
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    vm = profileVm,
                    ledgerVm = ledgerVm,
                    onEditProfile = { nav.navigate(Routes.EDIT_PROFILE) },
                    onChangePassword = { nav.navigate(Routes.CHANGE_PASSWORD) },
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    onLogout = {
                        authVm.logout()
                        ledgerVm.clear()
                        vehicleVm.clear()
                        shiftVm.clear()
                        planVm.clear()
                        profileVm.clearLocal()
                        avatarFile(context).delete()
                        nav.navigate(Routes.WELCOME) {
                            popUpTo(nav.graph.id) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.EDIT_PROFILE) {
                EditProfileScreen(vm = profileVm, onBack = { nav.popBackStack() })
            }
            composable(Routes.CHANGE_PASSWORD) {
                ChangePasswordScreen(onBack = { nav.popBackStack() })
            }
            composable(Routes.ADD_EXPENSE) {
                AddExpenseScreen(
                    onBack = { nav.popBackStack() },
                    onSave = { amount, category, note ->
                        ledgerVm.addExpense(amount, category, note) { it.toastIfFailed(context) }
                        nav.popBackStack()
                    }
                )
            }
            composable(Routes.ADD_ORDER) {
                val trips by ledgerVm.tripsToday.collectAsState()
                AddOrderScreen(
                    tripsToday = trips,
                    onBack = { nav.popBackStack() },
                    onSave = { platform, gross, pct, route, method, note ->
                        ledgerVm.addOrder(platform, gross, pct, route, method, note) { it.toastIfFailed(context) }
                        nav.popBackStack()
                    }
                )
            }
            composable(Routes.FUEL) {
                val fleet by vehicleVm.state.collectAsState()
                LaunchedEffect(Unit) { vehicleVm.load() }
                FuelScreen(
                    vehicle = fleet.vehicle,
                    lastFill = fleet.fuelLogs.firstOrNull()?.fuelType?.replace('_', ' ') ?: "Belum ada catatan",
                    onBack = { nav.popBackStack() },
                    onSave = { entry ->
                        ledgerVm.addFuel(
                            entry.fuelLabel,
                            entry.liters,
                            entry.amount,
                            entry.methodLabel,
                            entry.station
                        ) { it.toastIfFailed(context) }
                        vehicleVm.addFuelLog(
                            entry.fuelCode,
                            entry.pricePerLiter,
                            entry.amount,
                            entry.odometer,
                            entry.station,
                            entry.methodCode
                        ) { it.toastIfFailed(context) }
                    },
                    onDone = { nav.popBackStack() }
                )
            }
            composable(Routes.SUMMARY) {
                SummaryScreen(
                    onBack = { nav.popBackStack() },
                    onSeeTransactions = { nav.navigateTab(Routes.TRANSACTIONS) }
                )
            }
            composable(Routes.REPORT) {
                ReportScreen(onBack = { nav.popBackStack() })
            }
            composable(Routes.TARGET) {
                TargetScreen(vm = planVm, onBack = { nav.popBackStack() })
            }
        }
    }
}

private const val SPLASH_FADE_MS = 450
private const val SCREEN_MS = 300
private const val TAB_MS = 200

/** Perpindahan antar tab utama memakai fade saja; layar detail bergeser halus dari kanan. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    initialState.destination.route in Routes.mainTabs && targetState.destination.route in Routes.mainTabs

private fun AnimatedContentTransitionScope<NavBackStackEntry>.screenEnter(): EnterTransition = if (isTabSwitch()) {
    fadeIn(tween(TAB_MS))
} else {
    slideInHorizontally(tween(SCREEN_MS)) { it / 6 } + fadeIn(tween(SCREEN_MS))
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.screenExit(): ExitTransition = if (isTabSwitch()) {
    fadeOut(tween(TAB_MS))
} else {
    slideOutHorizontally(tween(SCREEN_MS)) { -it / 8 } + fadeOut(tween(SCREEN_MS))
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.screenPopEnter(): EnterTransition = if (isTabSwitch()) {
    fadeIn(tween(TAB_MS))
} else {
    slideInHorizontally(tween(SCREEN_MS)) { -it / 8 } + fadeIn(tween(SCREEN_MS))
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.screenPopExit(): ExitTransition = if (isTabSwitch()) {
    fadeOut(tween(TAB_MS))
} else {
    slideOutHorizontally(tween(SCREEN_MS)) { it / 6 } + fadeOut(tween(SCREEN_MS))
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = false }
        launchSingleTop = true
    }
}

private fun NavHostController.navigateToMain() {
    navigate(Routes.HOME) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

/** Pencatatan cepat (order, pengeluaran, BBM) menutup layar lebih dulu, jadi galat server dikabarkan lewat toast. */
private fun SaveResult.toastIfFailed(context: Context) {
    when (this) {
        is SaveResult.Failure -> context.toast("Gagal menyimpan: $message")
        is SaveResult.Success -> notice?.let { context.toast(it) }
    }
}
