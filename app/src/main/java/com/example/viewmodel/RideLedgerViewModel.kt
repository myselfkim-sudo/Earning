package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RideLedgerRepository
import com.example.model.AppRateSettings
import com.example.model.AppType
import com.example.model.BackupUiState
import com.example.model.CloudBackupPhase
import com.example.model.DateFilter
import com.example.model.EarningsCalculator
import com.example.model.ExpenseAppScope
import com.example.model.ExpenseCategory
import com.example.model.ExpenseRecord
import com.example.model.FormatUtils
import com.example.model.PaymentMethod
import com.example.model.RatePreset
import com.example.model.SyncSnapshot
import com.example.model.TripCalculation
import com.example.model.TripRecord
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CalculatorState(
    val selectedApp: AppType = AppType.PATHAO,
    val fareInput: String = "",
    val bonusInput: String = "",
    val insuranceInput: String = "2.00",
    val tripRefInput: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val usePassengerPaidInput: Boolean = true,
    val overridePreset: RatePreset? = null,
    val showRateEditor: Boolean = false,
    val isSaving: Boolean = false
)

data class AppSummary(
    val appType: AppType,
    val tripCount: Int,
    val grossFare: Double,
    val totalDeductions: Double,
    val netEarning: Double,
    val dueToApp: Double
)

data class LedgerSummary(
    val filter: DateFilter,
    val filteredTrips: List<TripRecord>,
    val filteredExpenses: List<ExpenseRecord>,
    val totalGrossFare: Double,
    val totalDeductions: Double,
    val totalNetEarning: Double,
    val totalDueToApp: Double,
    val totalExpenses: Double,
    val takeHomeProfit: Double,
    val appSummaries: List<AppSummary>
)

class RideLedgerViewModel(
    private val repository: RideLedgerRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _calculatorState = MutableStateFlow(CalculatorState())
    val calculatorState: StateFlow<CalculatorState> = _calculatorState.asStateFlow()

    private val _dateFilter = MutableStateFlow(DateFilter.TODAY)
    val dateFilter: StateFlow<DateFilter> = _dateFilter.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _manualBackupState = MutableStateFlow(
        Pair<Boolean, Pair<Long?, String?>>(false, null to null)
    )

    private val tripsSyncState: StateFlow<UiState<SyncSnapshot<TripRecord>>> =
        repository.observeTripsWithSync(currentUserId)
            .map<SyncSnapshot<TripRecord>, UiState<SyncSnapshot<TripRecord>>> { UiState.Success(it) }
            .onEach { state ->
                if (state is UiState.Success && !state.data.hasPendingWrites && !state.data.isFromCache) {
                    _manualBackupState.update { (busy, pair) ->
                        busy to (System.currentTimeMillis() to null)
                    }
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing trips", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load trips"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val expensesSyncState: StateFlow<UiState<SyncSnapshot<ExpenseRecord>>> =
        repository.observeExpensesWithSync(currentUserId)
            .map<SyncSnapshot<ExpenseRecord>, UiState<SyncSnapshot<ExpenseRecord>>> { UiState.Success(it) }
            .onEach { state ->
                if (state is UiState.Success && !state.data.hasPendingWrites && !state.data.isFromCache) {
                    _manualBackupState.update { (busy, _) ->
                        busy to (System.currentTimeMillis() to null)
                    }
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing expenses", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load expenses"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val tripsState: StateFlow<UiState<List<TripRecord>>> = tripsSyncState
        .map { ui ->
            when (ui) {
                is UiState.Loading -> UiState.Loading
                is UiState.Success -> UiState.Success(ui.data.items)
                is UiState.Error -> ui
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val expensesState: StateFlow<UiState<List<ExpenseRecord>>> = expensesSyncState
        .map { ui ->
            when (ui) {
                is UiState.Loading -> UiState.Loading
                is UiState.Success -> UiState.Success(ui.data.items)
                is UiState.Error -> ui
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val backupState: StateFlow<BackupUiState> = combine(
        tripsSyncState,
        expensesSyncState,
        _manualBackupState
    ) { tripsUi, expensesUi, (isManual, meta) ->
        val (lastSynced, manualError) = meta
        val tripSnap = (tripsUi as? UiState.Success)?.data
        val expSnap = (expensesUi as? UiState.Success)?.data
        val hasError = manualError != null || tripsUi is UiState.Error || expensesUi is UiState.Error
        val errorMsg = manualError
            ?: (tripsUi as? UiState.Error)?.message
            ?: (expensesUi as? UiState.Error)?.message
        val hasPending = (tripSnap?.hasPendingWrites == true) || (expSnap?.hasPendingWrites == true)
        val isFromCache = (tripSnap?.isFromCache == true) || (expSnap?.isFromCache == true)
        val phase = when {
            isManual -> CloudBackupPhase.SYNCING
            hasError -> CloudBackupPhase.ERROR
            tripSnap == null || expSnap == null -> CloudBackupPhase.SYNCING
            hasPending || isFromCache -> CloudBackupPhase.PENDING
            else -> CloudBackupPhase.SYNCED
        }
        BackupUiState(
            phase = phase,
            isManualBackingUp = isManual,
            lastSyncedMillis = lastSynced,
            tripCount = tripSnap?.items?.size ?: 0,
            expenseCount = expSnap?.items?.size ?: 0,
            errorMessage = errorMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = BackupUiState()
    )

    val rateSettingsState: StateFlow<AppRateSettings> =
        repository.observeRateSettings(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing rate settings; using defaults", firestoreError ?: error)
                emit(AppRateSettings.defaults(currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = AppRateSettings.defaults(currentUserId)
            )

    val currentCalculation: StateFlow<TripCalculation> = combine(
        _calculatorState,
        rateSettingsState
    ) { calc, settings ->
        val activePreset = calc.overridePreset ?: settings.presetFor(calc.selectedApp)
        val primaryAmount = parseAmount(calc.fareInput)
        val bonus = parseAmount(calc.bonusInput)
        val insurance = if (calc.insuranceInput.isBlank()) 0.0 else parseAmount(calc.insuranceInput)
        if (calc.selectedApp == AppType.PATHAO && calc.usePassengerPaidInput) {
            EarningsCalculator.calculateFromPassengerPaid(
                appType = calc.selectedApp,
                passengerPaidRaw = primaryAmount,
                pickupBonusRaw = bonus,
                insuranceFeeRaw = insurance,
                preset = activePreset
            )
        } else {
            EarningsCalculator.calculate(
                appType = calc.selectedApp,
                fareRaw = primaryAmount,
                pickupBonusRaw = bonus,
                insuranceFeeRaw = insurance,
                preset = activePreset
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = EarningsCalculator.calculate(
            AppType.PATHAO,
            0.0,
            0.0,
            2.0,
            RatePreset.defaultFor(AppType.PATHAO)
        )
    )

    val ledgerSummary: StateFlow<LedgerSummary> = combine(
        tripsState,
        expensesState,
        _dateFilter
    ) { tripsUi, expensesUi, filter ->
        val allTrips = (tripsUi as? UiState.Success)?.data.orEmpty()
        val allExpenses = (expensesUi as? UiState.Success)?.data.orEmpty()
        val startMillis = FormatUtils.startOfFilterMillis(filter)

        val filteredTrips = if (filter == DateFilter.ALL) {
            allTrips
        } else {
            allTrips.filter { it.effectiveMillis >= startMillis }
        }
        val filteredExpenses = if (filter == DateFilter.ALL) {
            allExpenses
        } else {
            allExpenses.filter { it.effectiveMillis >= startMillis }
        }

        val totalGross = filteredTrips.sumOf { it.fare + it.pickupBonus }
        val totalDeductions = filteredTrips.sumOf { it.totalDeductions }
        val totalNet = filteredTrips.sumOf { it.netEarning }
        val totalDue = filteredTrips.sumOf { it.dueToApp }
        val totalExp = filteredExpenses.sumOf { it.amount }

        val summaries = AppType.entries.map { app ->
            val appTrips = filteredTrips.filter { it.parsedAppType == app }
            AppSummary(
                appType = app,
                tripCount = appTrips.size,
                grossFare = appTrips.sumOf { it.fare + it.pickupBonus },
                totalDeductions = appTrips.sumOf { it.totalDeductions },
                netEarning = appTrips.sumOf { it.netEarning },
                dueToApp = appTrips.sumOf { it.dueToApp }
            )
        }

        LedgerSummary(
            filter = filter,
            filteredTrips = filteredTrips,
            filteredExpenses = filteredExpenses,
            totalGrossFare = totalGross,
            totalDeductions = totalDeductions,
            totalNetEarning = totalNet,
            totalDueToApp = totalDue,
            totalExpenses = totalExp,
            takeHomeProfit = totalNet - totalExp,
            appSummaries = summaries
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = LedgerSummary(
            filter = DateFilter.TODAY,
            filteredTrips = emptyList(),
            filteredExpenses = emptyList(),
            totalGrossFare = 0.0,
            totalDeductions = 0.0,
            totalNetEarning = 0.0,
            totalDueToApp = 0.0,
            totalExpenses = 0.0,
            takeHomeProfit = 0.0,
            appSummaries = AppType.entries.map {
                AppSummary(it, 0, 0.0, 0.0, 0.0, 0.0)
            }
        )
    )

    fun selectApp(appType: AppType) {
        val preset = rateSettingsState.value.presetFor(appType)
        _calculatorState.update {
            it.copy(
                selectedApp = appType,
                usePassengerPaidInput = appType == AppType.PATHAO,
                overridePreset = null,
                insuranceInput = if (preset.insuranceFee > 0.0) formatInput(preset.insuranceFee) else ""
            )
        }
    }

    fun setUsePassengerPaidInput(usePassengerPaid: Boolean) {
        _calculatorState.update { it.copy(usePassengerPaidInput = usePassengerPaid) }
    }

    fun updateFare(value: String) {
        _calculatorState.update { it.copy(fareInput = sanitizeDecimalInput(value)) }
    }

    fun updateBonus(value: String) {
        _calculatorState.update { it.copy(bonusInput = sanitizeDecimalInput(value)) }
    }

    fun updateInsurance(value: String) {
        _calculatorState.update { it.copy(insuranceInput = sanitizeDecimalInput(value)) }
    }

    fun updateTripRef(value: String) {
        _calculatorState.update { it.copy(tripRefInput = value.take(120)) }
    }

    fun updatePaymentMethod(method: PaymentMethod) {
        _calculatorState.update { it.copy(paymentMethod = method) }
    }

    fun toggleRateEditor() {
        _calculatorState.update { it.copy(showRateEditor = !it.showRateEditor) }
    }

    fun updateInlinePreset(transform: (RatePreset) -> RatePreset) {
        _calculatorState.update { state ->
            val current = state.overridePreset ?: rateSettingsState.value.presetFor(state.selectedApp)
            state.copy(overridePreset = transform(current))
        }
    }

    fun clearInlineOverride() {
        _calculatorState.update { it.copy(overridePreset = null) }
    }

    fun loadSampleTrip() {
        val app = _calculatorState.value.selectedApp
        val (primaryAmount, bonus, ins) = EarningsCalculator.sampleFor(app)
        val defaultPreset = RatePreset.defaultFor(app)
        _calculatorState.update {
            it.copy(
                fareInput = formatInput(primaryAmount),
                bonusInput = if (bonus > 0.0) formatInput(bonus) else "",
                insuranceInput = if (ins > 0.0) formatInput(ins) else "",
                tripRefInput = when (app) {
                    AppType.PATHAO -> "K8D62L"
                    AppType.INDRIVE -> "JP Rd → TIA Airport"
                    AppType.UBER -> "City Ride"
                    AppType.HOMUCH -> "HM-1042"
                },
                paymentMethod = PaymentMethod.CASH,
                usePassengerPaidInput = app == AppType.PATHAO,
                overridePreset = defaultPreset
            )
        }
    }

    fun resetCalculatorInputs() {
        val app = _calculatorState.value.selectedApp
        val preset = rateSettingsState.value.presetFor(app)
        _calculatorState.update {
            it.copy(
                fareInput = "",
                bonusInput = "",
                insuranceInput = if (preset.insuranceFee > 0.0) formatInput(preset.insuranceFee) else "",
                tripRefInput = "",
                overridePreset = null
            )
        }
    }

    fun setDateFilter(filter: DateFilter) {
        _dateFilter.value = filter
    }

    fun saveCurrentTrip() {
        val calcState = _calculatorState.value
        val calc = currentCalculation.value
        if (calc.fare <= 0.0 && calc.pickupBonus <= 0.0) {
            emitMessage("Enter a fare amount before saving.")
            return
        }
        viewModelScope.launch {
            _calculatorState.update { it.copy(isSaving = true) }
            val result = repository.addTrip(
                userId = currentUserId,
                calc = calc,
                tripRef = calcState.tripRefInput,
                paymentMethod = calcState.paymentMethod
            )
            _calculatorState.update { it.copy(isSaving = false) }
            result.onSuccess {
                emitMessage("Saved ${calc.appType.displayName} trip · ${FormatUtils.formatNpr(calc.netEarning)}")
                resetCalculatorInputs()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not save trip. Try again.")
            }
        }
    }

    fun deleteTrip(tripId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteTrip(currentUserId, tripId)
            _isBusy.value = false
            result.onSuccess {
                emitMessage("Trip deleted")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not delete trip")
            }
        }
    }

    fun saveExpense(
        editingId: String?,
        category: ExpenseCategory,
        amountRaw: String,
        appScope: ExpenseAppScope,
        note: String,
        onSaved: () -> Unit
    ) {
        val amount = parseAmount(amountRaw)
        if (amount <= 0.0 || amount > 1_000_000.0) {
            emitMessage("Enter a valid expense amount.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (editingId.isNullOrBlank()) {
                repository.addExpense(currentUserId, category, amount, appScope, note)
            } else {
                repository.updateExpense(currentUserId, editingId, category, amount, appScope, note)
            }
            _isBusy.value = false
            result.onSuccess {
                emitMessage(if (editingId == null) "Expense added" else "Expense updated")
                onSaved()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not save expense")
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteExpense(currentUserId, expenseId)
            _isBusy.value = false
            result.onSuccess {
                emitMessage("Expense deleted")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not delete expense")
            }
        }
    }

    fun saveRatePreset(appType: AppType, preset: RatePreset) {
        viewModelScope.launch {
            _isBusy.value = true
            val updated = rateSettingsState.value.withPreset(appType, preset)
            val result = repository.saveRateSettings(currentUserId, updated)
            _isBusy.value = false
            result.onSuccess {
                if (_calculatorState.value.selectedApp == appType) {
                    _calculatorState.update {
                        it.copy(
                            overridePreset = null,
                            insuranceInput = if (preset.insuranceFee > 0.0) formatInput(preset.insuranceFee) else ""
                        )
                    }
                }
                emitMessage("${appType.displayName} rates updated")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not update rates")
            }
        }
    }

    fun toggleNepaliHints(enabled: Boolean) {
        viewModelScope.launch {
            val updated = rateSettingsState.value.copy(nepaliHints = enabled)
            repository.saveRateSettings(currentUserId, updated)
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Could not save preference")
                }
        }
    }

    fun resetAllRatesToDefault() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.resetRatesToDefault(currentUserId)
            _isBusy.value = false
            result.onSuccess {
                _calculatorState.update { it.copy(overridePreset = null) }
                emitMessage("Rates reset to Nepal defaults")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not reset rates")
            }
        }
    }

    fun backupNow() {
        if (_manualBackupState.value.first) return
        viewModelScope.launch {
            val prevLast = _manualBackupState.value.second.first
            _manualBackupState.value = true to (prevLast to null)
            val result = repository.syncBackupNow(currentUserId)
            result.onSuccess { summary ->
                _manualBackupState.value = false to (summary.backedUpAtMillis to null)
                emitMessage(
                    "Cloud backup complete · ${summary.tripCount} trips & ${summary.expenseCount} expenses synced"
                )
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not complete cloud backup."
                _manualBackupState.value = false to (prevLast to msg)
                emitMessage(msg)
            }
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _messages.emit(message)
        }
    }

    companion object {
        private const val TAG = "RideLedgerVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        fun sanitizeDecimalInput(input: String): String {
            val filtered = input.filter { it.isDigit() || it == '.' }
            val dotIndex = filtered.indexOf('.')
            return if (dotIndex >= 0) {
                val intPart = filtered.substring(0, dotIndex).take(7)
                val decPart = filtered.substring(dotIndex + 1).replace(".", "").take(2)
                "$intPart.$decPart"
            } else {
                filtered.take(7)
            }
        }

        fun parseAmount(input: String): Double =
            input.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0

        private fun formatInput(value: Double): String =
            if (value % 1.0 == 0.0) value.toLong().toString() else String.format("%.2f", value)
    }
}
