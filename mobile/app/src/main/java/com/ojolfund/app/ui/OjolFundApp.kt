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
import com.ojolfund.app.reminder.BillReminders
import com.ojolfund.app.ui.components.OjolBottomBar
import com.ojolfund.app.ui.components.avatarFile
import com.ojolfund.app.ui.components.toast
import com.ojolfund.app.ui.screens.AddExpenseScreen
import com.ojolfund.app.ui.screens.AddOrderScreen
import com.ojolfund.app.ui.screens.BillFormScreen
import com.ojolfund.app.ui.screens.ChangePasswordScreen
import com.ojolfund.app.ui.screens.EditProfileScreen
import com.ojolfund.app.ui.screens.EditTargetScreen
import com.ojolfund.app.ui.screens.EmergencyFundScreen
import com.ojolfund.app.ui.screens.EnvelopeFormScreen
import com.ojolfund.app.ui.screens.FuelScreen
import com.ojolfund.app.ui.screens.HomeScreen
import com.ojolfund.app.ui.screens.LoginScreen
import com.ojolfund.app.ui.screens.OnboardingTargetScreen
import com.ojolfund.app.ui.screens.OnboardingVehicleScreen
import com.ojolfund.app.ui.screens.ProfileScreen
import com.ojolfund.app.ui.screens.RegisterScreen
import com.ojolfund.app.ui.screens.ReportScreen
import com.ojolfund.app.ui.screens.ServiceFormScreen
import com.ojolfund.app.ui.screens.ShiftDetailScreen
import com.ojolfund.app.ui.screens.ShiftHistoryScreen
import com.ojolfund.app.ui.screens.ShiftScreen
import com.ojolfund.app.ui.screens.SplashScreen
import com.ojolfund.app.ui.screens.SummaryScreen
import com.ojolfund.app.ui.screens.TargetActions
import com.ojolfund.app.ui.screens.TargetScreen
import com.ojolfund.app.ui.screens.TransactionsScreen
import com.ojolfund.app.ui.screens.VehicleFormScreen
import com.ojolfund.app.ui.screens.VehicleListScreen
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
    const val VEHICLE_FORM = "vehicle_form?id={id}"
    const val VEHICLE_LIST = "vehicle_list"
    const val SERVICE_FORM = "service_form"
    const val ONBOARDING_VEHICLE = "onboarding_vehicle"
    const val ONBOARDING_TARGET = "onboarding_target"
    const val SHIFT_HISTORY = "shift_history"
    const val SHIFT_DETAIL = "shift_detail/{id}"
    const val TARGET_EDIT = "target_edit"
    const val ENVELOPE_FORM = "envelope_form"
    const val BILL_FORM = "bill_form/{kind}"
    const val EMERGENCY = "emergency/{withdraw}"
    const val TRANSACTION_FORM = "transaction_form"
    const val TRANSACTION_EDIT = "transaction_edit/{id}"
    const val TRANSACTION_DETAIL = "transaction_detail/{id}"

    fun transactionEdit(id: String) = "transaction_edit/$id"

    fun transactionDetail(id: String) = "transaction_detail/$id"

    fun vehicleForm(id: String? = null) = "vehicle_form?id=${id.orEmpty()}"

    fun shiftDetail(id: String) = "shift_detail/$id"

    fun billForm(kind: String) = "bill_form/$kind"

    fun emergency(withdraw: Boolean) = "emergency/$withdraw"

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
    val shiftState by shiftVm.state.collectAsState()
    // Transaksi baru otomatis ditandai ke shift yang sedang berjalan (shift_id di server).
    LaunchedEffect(shiftState.active?.id) { ledgerVm.activeShiftId = shiftState.active?.id }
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
                val fleet by vehicleVm.state.collectAsState()
                val settings by profileVm.settings.collectAsState()
                val plan by planVm.state.collectAsState()
                LaunchedEffect(Unit) {
                    vehicleVm.load()
                    shiftVm.load()
                    planVm.load()
                }
                // Alarm pengingat tagihan dipasang ulang setiap daftar tagihan berubah.
                LaunchedEffect(plan.bills) { BillReminders.sync(context, plan.bills) }
                // Pengguna baru (belum punya motor dan belum pernah melewati onboarding) diarahkan ke onboarding.
                LaunchedEffect(fleet.loaded, fleet.vehicles.isEmpty(), settings.onboardingDone) {
                    if (fleet.loaded && fleet.error == null && fleet.vehicles.isEmpty() && !settings.onboardingDone) {
                        nav.navigate(Routes.ONBOARDING_VEHICLE)
                    }
                }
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
                ShiftScreen(
                    vm = shiftVm,
                    vehicleVm = vehicleVm,
                    planVm = planVm,
                    onHistory = { nav.navigate(Routes.SHIFT_HISTORY) },
                    onSetTarget = { nav.navigate(Routes.TARGET_EDIT) },
                    onProfile = { nav.navigateTab(Routes.PROFILE) }
                )
            }
            composable(Routes.SHIFT_HISTORY) {
                ShiftHistoryScreen(
                    vm = shiftVm,
                    onBack = { nav.popBackStack() },
                    onDetail = { id -> nav.navigate(Routes.shiftDetail(id)) },
                    onStart = { nav.navigateTab(Routes.SHIFT) }
                )
            }
            composable(
                route = Routes.SHIFT_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                ShiftDetailScreen(
                    vm = shiftVm,
                    vehicleVm = vehicleVm,
                    shiftId = entry.arguments?.getString("id").orEmpty(),
                    onBack = { nav.popBackStack() }
                )
            }
            composable(Routes.VEHICLE) {
                VehicleScreen(
                    vm = vehicleVm,
                    onAddFuel = { nav.navigate(Routes.FUEL) },
                    onEditVehicle = { id -> nav.navigate(Routes.vehicleForm(id)) },
                    onVehicleList = { nav.navigate(Routes.VEHICLE_LIST) },
                    onAddReminder = { nav.navigate(Routes.SERVICE_FORM) },
                    onProfile = { nav.navigateTab(Routes.PROFILE) }
                )
            }
            composable(
                route = Routes.VEHICLE_FORM,
                arguments = listOf(
                    navArgument("id") {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty().ifEmpty { null }
                VehicleFormScreen(vm = vehicleVm, vehicleId = id, onBack = { nav.popBackStack() })
            }
            composable(Routes.VEHICLE_LIST) {
                VehicleListScreen(
                    vm = vehicleVm,
                    onBack = { nav.popBackStack() },
                    onEdit = { id -> nav.navigate(Routes.vehicleForm(id)) }
                )
            }
            composable(Routes.SERVICE_FORM) {
                ServiceFormScreen(vm = vehicleVm, onBack = { nav.popBackStack() })
            }
            composable(Routes.ONBOARDING_VEHICLE) {
                OnboardingVehicleScreen(
                    vm = vehicleVm,
                    onPlatforms = { codes -> profileVm.updateSettings { it.copy(platforms = codes) } },
                    onNext = { nav.navigate(Routes.ONBOARDING_TARGET) },
                    onSkip = {
                        profileVm.updateSettings { it.copy(onboardingDone = true) }
                        nav.navigateToMain()
                    }
                )
            }
            composable(Routes.ONBOARDING_TARGET) {
                val finish = {
                    profileVm.updateSettings { it.copy(onboardingDone = true) }
                    nav.navigateToMain()
                }
                OnboardingTargetScreen(
                    vm = planVm,
                    onDone = finish,
                    onBack = { nav.popBackStack() },
                    onSkip = finish
                )
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    vm = profileVm,
                    ledgerVm = ledgerVm,
                    planVm = planVm,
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
                ChangePasswordScreen(vm = profileVm, onBack = { nav.popBackStack() })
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
                            entry.station,
                            onCreated = { tx ->
                                // Catatan BBM ditautkan ke transaksinya (fuel-logs.transaction_id).
                                vehicleVm.addFuelLog(
                                    entry.fuelCode,
                                    entry.pricePerLiter,
                                    entry.amount,
                                    entry.odometer,
                                    entry.station,
                                    entry.methodCode,
                                    tx.id
                                ) { it.toastIfFailed(context) }
                            }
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
                TargetScreen(
                    vm = planVm,
                    actions = TargetActions(
                        onBack = { nav.popBackStack() },
                        onEditTarget = { nav.navigate(Routes.TARGET_EDIT) },
                        onAddEnvelope = { nav.navigate(Routes.ENVELOPE_FORM) },
                        onAddBill = { kind -> nav.navigate(Routes.billForm(kind)) },
                        onEmergency = { withdraw -> nav.navigate(Routes.emergency(withdraw)) }
                    )
                )
            }
            composable(Routes.TARGET_EDIT) {
                EditTargetScreen(vm = planVm, onBack = { nav.popBackStack() })
            }
            composable(Routes.ENVELOPE_FORM) {
                EnvelopeFormScreen(vm = planVm, onBack = { nav.popBackStack() })
            }
            composable(
                route = Routes.BILL_FORM,
                arguments = listOf(navArgument("kind") { type = NavType.StringType })
            ) { entry ->
                BillFormScreen(
                    vm = planVm,
                    initialKind = entry.arguments?.getString("kind").orEmpty(),
                    onBack = { nav.popBackStack() }
                )
            }
            composable(
                route = Routes.EMERGENCY,
                arguments = listOf(navArgument("withdraw") { type = NavType.BoolType })
            ) { entry ->
                EmergencyFundScreen(
                    vm = planVm,
                    startWithdraw = entry.arguments?.getBoolean("withdraw") == true,
                    onBack = { nav.popBackStack() }
                )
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
