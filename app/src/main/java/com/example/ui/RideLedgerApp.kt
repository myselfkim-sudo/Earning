package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.RideLedgerRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.calculator.CalculatorScreen
import com.example.ui.expenses.ExpensesScreen
import com.example.ui.ledger.LedgerScreen
import com.example.ui.rates.RatesScreen
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.RideLedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CALC(R.string.nav_calculator, Icons.Filled.Calculate, Icons.Outlined.Calculate, "nav_calc"),
    EXPENSES(R.string.nav_expenses, Icons.Filled.LocalGasStation, Icons.Outlined.LocalGasStation, "nav_expenses"),
    LEDGER(R.string.nav_ledger, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_ledger"),
    RATES(R.string.nav_rates, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_rates")
}

@Composable
fun AppContent(
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val isFirebaseReady = remember(context) {
        try {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        } catch (_: Exception) {
            false
        }
    }

    if (!isFirebaseReady) {
        MissingFirebaseConfigScreen()
        return
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedShell(
                currentUserId = uid,
                userName = user.displayName,
                userEmail = user.email,
                themeMode = themeMode,
                isDarkTheme = isDarkTheme,
                onThemeModeChange = onThemeModeChange
            )
        }
    }
}

@Composable
private fun MissingFirebaseConfigScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = "Missing cloud configuration",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Firebase Config Missing",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "This APK was built without app/google-services.json, so Google Sign-In and cloud backup could not start.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "How to fix:\n1. Open app/google-services.json in AI Studio\n2. Copy its text into GitHub → Settings → Secrets and variables → Actions → New secret named GOOGLE_SERVICES_JSON\n3. Re-run Actions → Build APK and install the new APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userName: String?,
    userEmail: String?,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RideLedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RideLedgerViewModel(RideLedgerRepository(db), currentUserId)
            }
        }
    )

    val calcState by viewModel.calculatorState.collectAsStateWithLifecycle()
    val calculation by viewModel.currentCalculation.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val ledgerSummary by viewModel.ledgerSummary.collectAsStateWithLifecycle()
    val rateSettings by viewModel.rateSettingsState.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val dateFilter by viewModel.dateFilter.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.CALC) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentTab != AppTab.CALC) {
        currentTab = AppTab.CALC
    }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
            ) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    AppTab.entries.forEach { tab ->
                        val selected = tab == currentTab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    modifier = Modifier.weight(1f).imePadding()
                ) { padding ->
                    ScreenContent(
                        tab = currentTab,
                        viewModel = viewModel,
                        calcState = calcState,
                        calculation = calculation,
                        expensesState = expensesState,
                        ledgerSummary = ledgerSummary,
                        rateSettings = rateSettings,
                        backupState = backupState,
                        dateFilter = dateFilter,
                        isBusy = isBusy,
                        themeMode = themeMode,
                        isDarkTheme = isDarkTheme,
                        userName = userName,
                        userEmail = userEmail,
                        onThemeModeChange = onThemeModeChange,
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                        onSignOut = {
                            signOut(credentialManager, scope)
                        },
                        modifier = Modifier.padding(padding)
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.systemBars,
                bottomBar = {
                    if (!isImeVisible) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            AppTab.entries.forEach { tab ->
                                val selected = tab == currentTab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                ScreenContent(
                    tab = currentTab,
                    viewModel = viewModel,
                    calcState = calcState,
                    calculation = calculation,
                    expensesState = expensesState,
                    ledgerSummary = ledgerSummary,
                    rateSettings = rateSettings,
                    backupState = backupState,
                    dateFilter = dateFilter,
                    isBusy = isBusy,
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    userName = userName,
                    userEmail = userEmail,
                    onThemeModeChange = onThemeModeChange,
                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                    onSignOut = {
                        signOut(credentialManager, scope)
                    },
                    modifier = Modifier.padding(padding).imePadding()
                )
            }
        }
    }
}

@Composable
private fun ScreenContent(
    tab: AppTab,
    viewModel: RideLedgerViewModel,
    calcState: com.example.viewmodel.CalculatorState,
    calculation: com.example.model.TripCalculation,
    expensesState: com.example.model.UiState<List<com.example.model.ExpenseRecord>>,
    ledgerSummary: com.example.viewmodel.LedgerSummary,
    rateSettings: com.example.model.AppRateSettings,
    backupState: com.example.model.BackupUiState,
    dateFilter: com.example.model.DateFilter,
    isBusy: Boolean,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    userName: String?,
    userEmail: String?,
    onThemeModeChange: (ThemeMode) -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (tab) {
        AppTab.CALC -> CalculatorScreen(
            state = calcState,
            calculation = calculation,
            nepaliHints = rateSettings.nepaliHints,
            isDarkTheme = isDarkTheme,
            onQuickToggleTheme = {
                onThemeModeChange(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
            },
            onSelectApp = viewModel::selectApp,
            onFareChange = viewModel::updateFare,
            onBonusChange = viewModel::updateBonus,
            onDiscountChange = viewModel::updateDiscount,
            onTipChange = viewModel::updateTip,
            onInsuranceChange = viewModel::updateInsurance,
            onDateChange = viewModel::updateTripDate,
            onTripRefChange = viewModel::updateTripRef,
            onPaymentMethodChange = viewModel::updatePaymentMethod,
            onToggleRateEditor = viewModel::toggleRateEditor,
            onUpdatePreset = viewModel::updateInlinePreset,
            onClearOverride = viewModel::clearInlineOverride,
            onLoadSample = viewModel::loadSampleTrip,
            onReset = viewModel::resetCalculatorInputs,
            onSaveTrip = viewModel::saveCurrentTrip,
            modifier = modifier
        )
        AppTab.EXPENSES -> ExpensesScreen(
            expensesUiState = expensesState,
            dateFilter = dateFilter,
            isBusy = isBusy,
            onFilterChange = viewModel::setDateFilter,
            onSaveExpense = viewModel::saveExpense,
            onDeleteExpense = viewModel::deleteExpense,
            modifier = modifier
        )
        AppTab.LEDGER -> LedgerScreen(
            summary = ledgerSummary,
            backupState = backupState,
            nepaliHints = rateSettings.nepaliHints,
            driverName = userName,
            driverEmail = userEmail,
            onFilterChange = viewModel::setDateFilter,
            onStepDay = viewModel::stepLedgerDay,
            onSelectDay = viewModel::selectLedgerDay,
            onBackupNow = viewModel::backupNow,
            onDeleteTrip = viewModel::deleteTrip,
            onDeleteExpense = viewModel::deleteExpense,
            onShowMessage = onShowMessage,
            modifier = modifier
        )
        AppTab.RATES -> RatesScreen(
            settings = rateSettings,
            backupState = backupState,
            themeMode = themeMode,
            userName = userName,
            userEmail = userEmail,
            isBusy = isBusy,
            onThemeModeChange = onThemeModeChange,
            onBackupNow = viewModel::backupNow,
            onSavePreset = viewModel::saveRatePreset,
            onToggleNepaliHints = viewModel::toggleNepaliHints,
            onResetAll = viewModel::resetAllRatesToDefault,
            onSignOut = onSignOut,
            modifier = modifier
        )
    }
}
