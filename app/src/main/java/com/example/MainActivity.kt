package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Egg
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.UserProfile
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.signOutWithCleanup
import com.example.data.repository.AuthRepository
import com.example.data.repository.FarmRepository
import com.example.i18n.AppLanguage
import com.example.i18n.BengaliStrings
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalStrings
import com.example.ui.screens.AddFinanceDialog
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CollectEggsDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EggsAndFeedScreen
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.MedicineScreen
import com.example.ui.screens.MoreMenuScreen
import com.example.ui.screens.NewSaleDialog
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PoultryScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UseFeedDialog
import com.example.ui.theme.IsmailFarmTheme
import com.example.util.NotificationHelper
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.FarmViewModel
import com.google.firebase.firestore.FirebaseFirestore

private object Routes {
    const val HOME = "home"
    const val FLOCK = "flock"
    const val EGGS_FEED = "eggs_feed"
    const val SALES = "sales"
    const val FINANCE = "finance"
    const val MORE = "more"
    const val MEDICINE = "medicine"
    const val REPORTS = "reports"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"
    const val SETTINGS = "settings"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        setContent {
            IsmailFarmRoot()
        }
    }
}

@Composable
fun IsmailFarmRoot() {
    val context = LocalContext.current
    val credentialManager = remember { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val prefs = UserPreferencesRepository(app)
                AuthViewModel(AuthRepository(db), prefs)
            }
        }
    )

    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val allUsers by authViewModel.allUsers.collectAsStateWithLifecycle()
    val lang = authState.preferences.language
    val strings = if (lang == AppLanguage.BENGALI) BengaliStrings else EnglishStrings

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { authViewModel.setAuthenticating(false) },
            onUnauthenticated = { authViewModel.setAuthenticating(false) },
            scope = scope
        )
    }

    LaunchedEffect(authState.firebaseUser?.uid) {
        val fbUser = authState.firebaseUser
        if (fbUser != null) {
            authViewModel.ensureProfileFor(fbUser)
        }
    }

    val signOutAction: () -> Unit = {
        signOutWithCleanup(
            credentialManager = credentialManager,
            scope = scope
        )
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        IsmailFarmTheme(isBengali = lang == AppLanguage.BENGALI) {
            val fbUser = authState.firebaseUser
            val profile = authState.currentUser

            when {
                !authState.isReady -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                fbUser == null -> {
                    AuthScreen(
                        uiState = authState,
                        onGoogleSignInClick = {
                            authViewModel.setAuthenticating(true)
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = { authViewModel.setAuthenticating(false) },
                                onAuthError = { msg -> authViewModel.setAuthError(msg) },
                                scope = scope,
                                onAuthCancelled = { authViewModel.setAuthenticating(false) }
                            )
                        },
                        onSwitchLanguage = authViewModel::setLanguage
                    )
                }
                profile == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(14.dp))
                        Text(strings.loadingProfile, style = MaterialTheme.typography.bodyMedium)
                        if (!authState.errorMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = authState.errorMessage!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { authViewModel.ensureProfileFor(fbUser) }) {
                                    Text(strings.confirm)
                                }
                                OutlinedButton(onClick = signOutAction) {
                                    Text(strings.logout)
                                }
                            }
                        }
                    }
                }
                !profile.active -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                            .widthIn(max = 460.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = strings.accountDisabled,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = strings.accountDisabled,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = signOutAction,
                            modifier = Modifier.testTag("disabled_sign_out_btn")
                        ) {
                            Text(strings.logout)
                        }
                    }
                }
                else -> {
                    key(profile.userId) {
                        AuthenticatedFarmApp(
                            user = profile,
                            isVerifiedAdmin = authState.isVerifiedAdmin,
                            preferences = authState.preferences,
                            allUsers = allUsers,
                            authViewModel = authViewModel,
                            onSignOut = signOutAction
                        )
                    }
                }
            }
        }
    }
}

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedFarmApp(
    user: UserProfile,
    isVerifiedAdmin: Boolean,
    preferences: AppPreferences,
    allUsers: List<UserProfile>,
    authViewModel: AuthViewModel,
    onSignOut: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current

    val farmViewModel: FarmViewModel = viewModel(
        key = "farm_${user.userId}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val prefs = UserPreferencesRepository(app)
                FarmViewModel(
                    userId = user.userId,
                    repository = FarmRepository(db),
                    authRepository = AuthRepository(db),
                    prefsRepository = prefs,
                    appContext = app
                )
            }
        }
    )
    val farmState by farmViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME

    var quickCollectEggs by remember { mutableStateOf(false) }
    var quickNewSale by remember { mutableStateOf(false) }
    var quickUseFeed by remember { mutableStateOf(false) }
    var quickAddExpense by remember { mutableStateOf(false) }
    var eggsFeedInitialTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(user.userId) {
        farmViewModel.evaluateAlerts(
            context = context,
            strings = s,
            lowFeedThresholdKg = preferences.lowFeedThresholdKg,
            postSystemNotifications = false
        )
    }

    LaunchedEffect(farmState.syncError) {
        val err = farmState.syncError
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            farmViewModel.clearSyncError()
        }
    }

    val topTabs = listOf(
        NavTab(Routes.HOME, s.navHome, Icons.Default.Home),
        NavTab(Routes.FLOCK, s.navFlock, Icons.Default.Pets),
        NavTab(Routes.EGGS_FEED, s.navEggsFeed, Icons.Default.Egg),
        NavTab(Routes.SALES, s.navSales, Icons.Default.PointOfSale),
        NavTab(Routes.FINANCE, s.navFinance, Icons.Default.AccountBalanceWallet),
        NavTab(Routes.MORE, s.navMore, Icons.Default.Menu)
    )
    val isTopTab = topTabs.any { it.route == currentRoute }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val topBarTitle = when (currentRoute) {
        Routes.MEDICINE -> s.medicineAndVaccination
        Routes.REPORTS -> s.reports
        Routes.NOTIFICATIONS -> s.notifications
        Routes.ADMIN -> s.adminDashboard
        Routes.SETTINGS -> s.settings
        else -> user.farmName
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (!isTopTab) {
                    TopAppBar(
                        title = { Text(topBarTitle, fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("top_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.close)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            },
            bottomBar = {
                if (!isWideScreen && isTopTab) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        topTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    if (tab.route == Routes.MORE && farmState.unreadNotificationsCount > 0) {
                                        BadgedBox(badge = { Badge { Text("${farmState.unreadNotificationsCount}") } }) {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen && isTopTab) {
                    NavigationRail {
                        topTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTopTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f).fillMaxSize()
                ) {
                    composable(Routes.HOME) {
                        DashboardScreen(
                            user = user,
                            uiState = farmState,
                            maskBalances = preferences.maskBalances,
                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                            onOpenReports = { navController.navigate(Routes.REPORTS) },
                            onOpenMedicine = { navController.navigate(Routes.MEDICINE) },
                            onQuickCollectEggs = { quickCollectEggs = true },
                            onQuickNewSale = { quickNewSale = true },
                            onQuickUseFeed = {
                                if (farmState.feedStocks.isNotEmpty()) {
                                    quickUseFeed = true
                                } else {
                                    eggsFeedInitialTab = 1
                                    navigateTopTab(Routes.EGGS_FEED)
                                }
                            },
                            onQuickAddExpense = { quickAddExpense = true }
                        )
                    }
                    composable(Routes.FLOCK) {
                        PoultryScreen(
                            uiState = farmState,
                            onAddEvent = farmViewModel::addPoultryEvent,
                            onDeleteEvent = farmViewModel::deletePoultryEvent
                        )
                    }
                    composable(Routes.EGGS_FEED) {
                        EggsAndFeedScreen(
                            uiState = farmState,
                            lowFeedThresholdKg = preferences.lowFeedThresholdKg,
                            initialTab = eggsFeedInitialTab,
                            onAddEggRecord = farmViewModel::addEggRecord,
                            onDeleteEggRecord = farmViewModel::deleteEggRecord,
                            onBuyFeed = farmViewModel::buyFeed,
                            onUseFeed = farmViewModel::useFeed,
                            onNavigateToSales = { navigateTopTab(Routes.SALES) }
                        )
                    }
                    composable(Routes.SALES) {
                        SalesScreen(
                            uiState = farmState,
                            maskBalances = preferences.maskBalances,
                            onAddSale = farmViewModel::addSale,
                            onCollectDue = farmViewModel::collectDuePayment,
                            onDeleteSale = farmViewModel::deleteSale
                        )
                    }
                    composable(Routes.FINANCE) {
                        FinanceScreen(
                            uiState = farmState,
                            maskBalances = preferences.maskBalances,
                            onAddFinance = farmViewModel::addFinanceRecord,
                            onDeleteFinance = farmViewModel::deleteFinanceRecord
                        )
                    }
                    composable(Routes.MORE) {
                        MoreMenuScreen(
                            user = user,
                            isVerifiedAdmin = isVerifiedAdmin,
                            unreadNotifications = farmState.unreadNotificationsCount,
                            onOpenMedicine = { navController.navigate(Routes.MEDICINE) },
                            onOpenReports = { navController.navigate(Routes.REPORTS) },
                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                            onOpenAdmin = {
                                if (isVerifiedAdmin) navController.navigate(Routes.ADMIN)
                            },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onLogout = onSignOut
                        )
                    }
                    composable(Routes.MEDICINE) {
                        MedicineScreen(
                            uiState = farmState,
                            onAddRecord = farmViewModel::addMedicineOrVaccine,
                            onToggleCompleted = farmViewModel::toggleMedicineCompleted,
                            onDeleteRecord = farmViewModel::deleteMedicine
                        )
                    }
                    composable(Routes.REPORTS) {
                        ReportsScreen(
                            user = user,
                            uiState = farmState,
                            snackbarHostState = snackbarHostState,
                            computeSummary = farmViewModel::computeReportSummary
                        )
                    }
                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            uiState = farmState,
                            notificationsEnabled = preferences.notificationsEnabled,
                            onRunAlertCheck = { postSystem ->
                                farmViewModel.evaluateAlerts(
                                    context = context,
                                    strings = s,
                                    lowFeedThresholdKg = preferences.lowFeedThresholdKg,
                                    postSystemNotifications = postSystem
                                )
                            },
                            onMarkAllRead = farmViewModel::markAllNotificationsRead,
                            onMarkRead = farmViewModel::markNotificationRead
                        )
                    }
                    composable(Routes.ADMIN) {
                        if (isVerifiedAdmin) {
                            AdminDashboardScreen(
                                currentUser = user,
                                allUsers = allUsers,
                                onToggleActive = { targetId, newActive ->
                                    authViewModel.toggleUserActive(targetId, newActive)
                                },
                                onDeleteUser = { targetId ->
                                    authViewModel.deleteUser(targetId)
                                }
                            )
                        }
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            user = user,
                            preferences = preferences,
                            farmState = farmState,
                            snackbarHostState = snackbarHostState,
                            onChangeLanguage = authViewModel::setLanguage,
                            onUpdateProfile = { name, phone, fName, logo ->
                                authViewModel.updateProfile(user.userId, name, phone, fName, logo)
                            },
                            onUpdatePrivacy = { mask, notifs, threshold ->
                                authViewModel.updatePrivacyAndPrefs(mask, notifs, threshold)
                            },
                            onRecordSyncTimestamp = farmViewModel::recordSyncTimestamp,
                            onExportBackupJson = { farmViewModel.exportBackupJson(user.farmName) },
                            onRestoreBackupJson = farmViewModel::restoreBackupJson,
                            onClearAllFarmData = farmViewModel::clearAllFarmData
                        )
                    }
                }
            }
        }
    }

    if (quickCollectEggs) {
        CollectEggsDialog(
            onDismiss = { quickCollectEggs = false },
            onSave = { bird, good, dmg, notes ->
                farmViewModel.addEggRecord(bird, good, dmg, notes)
                quickCollectEggs = false
            }
        )
    }

    if (quickNewSale) {
        NewSaleDialog(
            onDismiss = { quickNewSale = false },
            onSave = { item, name, phone, qty, unit, paid, notes ->
                farmViewModel.addSale(item, name, phone, qty, unit, paid, notes)
                quickNewSale = false
            }
        )
    }

    if (quickUseFeed) {
        UseFeedDialog(
            stocks = farmState.feedStocks,
            onDismiss = { quickUseFeed = false },
            onSave = { stockId, kg, bird, notes ->
                farmViewModel.useFeed(stockId, kg, bird, notes)
                quickUseFeed = false
            }
        )
    }

    if (quickAddExpense) {
        AddFinanceDialog(
            isIncome = false,
            onDismiss = { quickAddExpense = false },
            onSave = { cat, title, amt, notes ->
                farmViewModel.addFinanceRecord(false, cat, title, amt, notes)
                quickAddExpense = false
            }
        )
    }
}
