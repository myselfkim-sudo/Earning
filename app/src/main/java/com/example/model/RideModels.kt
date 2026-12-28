package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AppType(val displayName: String, val shortCode: String) {
    PATHAO("Pathao", "PT"),
    INDRIVE("inDrive", "iD"),
    UBER("Uber", "UB"),
    HOMUCH("HowMuch", "HM");

    companion object {
        fun fromRaw(raw: String): AppType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PATHAO
    }
}

enum class ExpenseAppScope(val displayName: String) {
    ALL("General"),
    PATHAO("Pathao"),
    INDRIVE("inDrive"),
    UBER("Uber"),
    HOMUCH("HowMuch");

    companion object {
        fun fromRaw(raw: String): ExpenseAppScope =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ALL
    }
}

enum class PaymentMethod(val displayName: String) {
    CASH("Cash payment"),
    DIGITAL("Mobile payment");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASH
    }
}

enum class ExpenseCategory(val displayName: String) {
    FUEL("Fuel"),
    SERVICE("Servicing"),
    REPAIR("Repair"),
    DATA("Mobile Data"),
    PARKING("Parking / Toll"),
    FOOD("Food / Tea"),
    WASH("Wash"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class DateFilter(val label: String) {
    TODAY("Today"),
    WEEK("7 Days"),
    MONTH("30 Days"),
    ALL("All Time")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class CloudBackupPhase {
    SYNCING,
    SYNCED,
    PENDING,
    ERROR
}

data class SyncSnapshot<T>(
    val items: List<T>,
    val hasPendingWrites: Boolean,
    val isFromCache: Boolean
)

data class BackupSummary(
    val tripCount: Int,
    val expenseCount: Int,
    val backedUpAtMillis: Long
)

data class BackupUiState(
    val phase: CloudBackupPhase = CloudBackupPhase.SYNCING,
    val isManualBackingUp: Boolean = false,
    val lastSyncedMillis: Long? = null,
    val tripCount: Int = 0,
    val expenseCount: Int = 0,
    val errorMessage: String? = null
)

@Keep
@IgnoreExtraProperties
data class RatePreset(
    val commissionPct: Double = 0.0,
    val serviceVatPct: Double = 0.0,
    val govtTaxPct: Double = 5.0,
    val tdsPct: Double = 1.0,
    val insuranceFee: Double = 0.0,
    val fareVatInclusive: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "commissionPct" to commissionPct.coerceIn(0.0, 100.0),
        "serviceVatPct" to serviceVatPct.coerceIn(0.0, 100.0),
        "govtTaxPct" to govtTaxPct.coerceIn(0.0, 100.0),
        "tdsPct" to tdsPct.coerceIn(0.0, 100.0),
        "insuranceFee" to insuranceFee.coerceIn(0.0, 100000.0),
        "fareVatInclusive" to fareVatInclusive
    )

    companion object {
        fun defaultFor(appType: AppType): RatePreset = when (appType) {
            // Pathao (reverse from Passenger Paid):
            // Passenger Paid 428.26 -> Subtotal = 428.26 / 1.05 = 407.87; Govt Tax 5% = 20.39
            // With Insurance 2.00 & optional Bonus 68.26 -> Fare = 337.61
            // Commission 0%, TDS 1% of 407.87 = 4.08; Net Earning = 401.79; Due to Pathao = 26.47
            AppType.PATHAO -> RatePreset(
                commissionPct = 0.0,
                serviceVatPct = 0.0,
                govtTaxPct = 5.0,
                tdsPct = 1.0,
                insuranceFee = 2.0,
                fareVatInclusive = false
            )
            // inDrive (forward from Cash Fare):
            // Fare 556.00; Service 7.96% = 44.26; VAT 13% of 44.26 = 5.75;
            // Fare VAT 5% inclusive (556 * 5 / 105) = 26.48; TDS 1% = 5.56;
            // Total paid = 82.05; My income = 473.95
            AppType.INDRIVE -> RatePreset(
                commissionPct = 7.96,
                serviceVatPct = 13.0,
                govtTaxPct = 5.0,
                tdsPct = 1.0,
                insuranceFee = 0.0,
                fareVatInclusive = true
            )
            // Uber: 100% of entered amount goes to driver earnings (0% fees/tax by default)
            AppType.UBER -> RatePreset(
                commissionPct = 0.0,
                serviceVatPct = 0.0,
                govtTaxPct = 0.0,
                tdsPct = 0.0,
                insuranceFee = 0.0,
                fareVatInclusive = false
            )
            // HowMuch: 100% of entered amount goes to driver earnings (0% fees/tax by default)
            AppType.HOMUCH -> RatePreset(
                commissionPct = 0.0,
                serviceVatPct = 0.0,
                govtTaxPct = 0.0,
                tdsPct = 0.0,
                insuranceFee = 0.0,
                fareVatInclusive = false
            )
        }
    }
}

data class TripCalculation(
    val appType: AppType,
    val fare: Double,
    val pickupBonus: Double,
    val insuranceFee: Double,
    val preset: RatePreset,
    val subtotal: Double,
    val govtTax: Double,
    val customerPays: Double,
    val serviceFee: Double,
    val serviceVat: Double,
    val tds: Double,
    val totalDeductions: Double,
    val netEarning: Double,
    val dueToApp: Double
)

object EarningsCalculator {
    fun round2(value: Double): Double {
        if (!value.isFinite()) return 0.0
        return BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    /**
     * Reverse calculation for Pathao (and any tax-exclusive app when entering Passenger Paid).
     * Given the exact amount the passenger paid, backs out Govt Tax, subtotal, fare, TDS,
     * net driver earning, and amount due back to the app.
     */
    fun calculateFromPassengerPaid(
        appType: AppType,
        passengerPaidRaw: Double,
        pickupBonusRaw: Double,
        insuranceFeeRaw: Double,
        preset: RatePreset
    ): TripCalculation {
        val customerPays = round2(passengerPaidRaw.coerceIn(0.0, 2_500_000.0))
        val bonus = round2(pickupBonusRaw.coerceIn(0.0, 1_000_000.0))
        val insurance = round2(insuranceFeeRaw.coerceIn(0.0, 100_000.0))
        val commPct = preset.commissionPct.coerceIn(0.0, 100.0)
        val serviceVatPct = preset.serviceVatPct.coerceIn(0.0, 100.0)
        val govtTaxPct = preset.govtTaxPct.coerceIn(0.0, 100.0)
        val tdsPct = preset.tdsPct.coerceIn(0.0, 100.0)

        if (customerPays <= 0.0 && bonus <= 0.0) {
            return TripCalculation(
                appType = appType,
                fare = 0.0,
                pickupBonus = 0.0,
                insuranceFee = insurance,
                preset = preset.copy(insuranceFee = insurance),
                subtotal = 0.0,
                govtTax = 0.0,
                customerPays = 0.0,
                serviceFee = 0.0,
                serviceVat = 0.0,
                tds = 0.0,
                totalDeductions = 0.0,
                netEarning = 0.0,
                dueToApp = 0.0
            )
        }

        val effectiveInsurance = if (customerPays > 0.0) insurance.coerceAtMost(customerPays) else 0.0
        val subtotal = if (govtTaxPct > 0.0) {
            round2(customerPays / (1.0 + govtTaxPct / 100.0))
        } else {
            customerPays
        }
        val govtTax = round2((customerPays - subtotal).coerceAtLeast(0.0))
        val driverBasePool = round2((subtotal - effectiveInsurance).coerceAtLeast(0.0))
        val effectiveBonus = bonus.coerceAtMost(driverBasePool)
        val fare = round2((driverBasePool - effectiveBonus).coerceAtLeast(0.0))
        val serviceFee = round2(driverBasePool * commPct / 100.0)
        val serviceVat = round2(serviceFee * serviceVatPct / 100.0)
        val tds = round2(subtotal * tdsPct / 100.0)
        val totalDeductions = round2(serviceFee + serviceVat + tds)
        val netEarning = round2(driverBasePool - totalDeductions)
        val dueToApp = round2((customerPays - netEarning).coerceAtLeast(0.0))

        return TripCalculation(
            appType = appType,
            fare = fare,
            pickupBonus = effectiveBonus,
            insuranceFee = effectiveInsurance,
            preset = preset.copy(insuranceFee = insurance),
            subtotal = subtotal,
            govtTax = govtTax,
            customerPays = customerPays,
            serviceFee = serviceFee,
            serviceVat = serviceVat,
            tds = tds,
            totalDeductions = totalDeductions,
            netEarning = netEarning,
            dueToApp = dueToApp
        )
    }

    fun calculate(
        appType: AppType,
        fareRaw: Double,
        pickupBonusRaw: Double,
        insuranceFeeRaw: Double,
        preset: RatePreset
    ): TripCalculation {
        val fare = round2(fareRaw.coerceIn(0.0, 1_000_000.0))
        val bonus = round2(pickupBonusRaw.coerceIn(0.0, 1_000_000.0))
        val insurance = round2(insuranceFeeRaw.coerceIn(0.0, 100_000.0))
        val commPct = preset.commissionPct.coerceIn(0.0, 100.0)
        val serviceVatPct = preset.serviceVatPct.coerceIn(0.0, 100.0)
        val govtTaxPct = preset.govtTaxPct.coerceIn(0.0, 100.0)
        val tdsPct = preset.tdsPct.coerceIn(0.0, 100.0)

        return if (preset.fareVatInclusive) {
            // inDrive inclusive fare VAT style
            val subtotal = round2(fare + bonus + insurance)
            val customerPays = subtotal
            val serviceFee = round2(fare * commPct / 100.0)
            val serviceVat = round2(serviceFee * serviceVatPct / 100.0)
            val fareVat = if (govtTaxPct > 0.0) {
                round2(fare * govtTaxPct / (100.0 + govtTaxPct))
            } else {
                0.0
            }
            val tds = round2(fare * tdsPct / 100.0)
            val totalDeductions = round2(serviceFee + serviceVat + fareVat + tds)
            val netEarning = round2(fare + bonus - totalDeductions)
            val dueToApp = round2((customerPays - netEarning).coerceAtLeast(0.0))

            TripCalculation(
                appType = appType,
                fare = fare,
                pickupBonus = bonus,
                insuranceFee = insurance,
                preset = preset.copy(insuranceFee = insurance),
                subtotal = subtotal,
                govtTax = fareVat,
                customerPays = customerPays,
                serviceFee = serviceFee,
                serviceVat = serviceVat,
                tds = tds,
                totalDeductions = totalDeductions,
                netEarning = netEarning,
                dueToApp = dueToApp
            )
        } else {
            // Exclusive tax style (or 0%-fee direct 100% earnings for Uber / HowMuch)
            val subtotal = round2(fare + insurance + bonus)
            val govtTax = round2(subtotal * govtTaxPct / 100.0)
            val customerPays = round2(subtotal + govtTax)
            val serviceFee = round2((fare + bonus) * commPct / 100.0)
            val serviceVat = round2(serviceFee * serviceVatPct / 100.0)
            val tds = round2(subtotal * tdsPct / 100.0)
            val totalDeductions = round2(serviceFee + serviceVat + tds)
            val netEarning = round2(fare + bonus - totalDeductions)
            val dueToApp = round2((customerPays - netEarning).coerceAtLeast(0.0))

            TripCalculation(
                appType = appType,
                fare = fare,
                pickupBonus = bonus,
                insuranceFee = insurance,
                preset = preset.copy(insuranceFee = insurance),
                subtotal = subtotal,
                govtTax = govtTax,
                customerPays = customerPays,
                serviceFee = serviceFee,
                serviceVat = serviceVat,
                tds = tds,
                totalDeductions = totalDeductions,
                netEarning = netEarning,
                dueToApp = dueToApp
            )
        }
    }

    fun sampleFor(appType: AppType): Triple<Double, Double, Double> = when (appType) {
        // For Pathao, first value is Passenger Paid (428.26) matching the screenshot!
        AppType.PATHAO -> Triple(428.26, 68.26, 2.00)
        AppType.INDRIVE -> Triple(556.00, 0.00, 0.00)
        AppType.UBER -> Triple(650.00, 0.00, 0.00)
        AppType.HOMUCH -> Triple(340.00, 0.00, 0.00)
    }
}

@Keep
@IgnoreExtraProperties
data class TripRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appType: String = AppType.PATHAO.name,
    val tripRef: String = "",
    val paymentMethod: String = PaymentMethod.CASH.name,
    val fare: Double = 0.0,
    val pickupBonus: Double = 0.0,
    val insuranceFee: Double = 0.0,
    val commissionPct: Double = 0.0,
    val serviceVatPct: Double = 0.0,
    val govtTaxPct: Double = 5.0,
    val tdsPct: Double = 1.0,
    val fareVatInclusive: Boolean = false,
    val customerPays: Double = 0.0,
    val serviceFee: Double = 0.0,
    val serviceVat: Double = 0.0,
    val govtTax: Double = 0.0,
    val tds: Double = 0.0,
    val totalDeductions: Double = 0.0,
    val netEarning: Double = 0.0,
    val dueToApp: Double = 0.0,
    val occurredAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedAppType: AppType get() = AppType.fromRaw(appType)
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val effectiveMillis: Long get() = if (occurredAtMillis > 0L) occurredAtMillis else (createdAt?.toDate()?.time ?: 0L)
}

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = ExpenseCategory.FUEL.name,
    val amount: Double = 0.0,
    val appType: String = ExpenseAppScope.ALL.name,
    val note: String = "",
    val occurredAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: ExpenseCategory get() = ExpenseCategory.fromRaw(category)
    val parsedScope: ExpenseAppScope get() = ExpenseAppScope.fromRaw(appType)
    val effectiveMillis: Long get() = if (occurredAtMillis > 0L) occurredAtMillis else (createdAt?.toDate()?.time ?: 0L)
}

@Keep
@IgnoreExtraProperties
data class AppRateSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nepaliHints: Boolean = true,
    val pathao: RatePreset = RatePreset.defaultFor(AppType.PATHAO),
    val indrive: RatePreset = RatePreset.defaultFor(AppType.INDRIVE),
    val uber: RatePreset = RatePreset.defaultFor(AppType.UBER),
    val homuch: RatePreset = RatePreset.defaultFor(AppType.HOMUCH),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun presetFor(appType: AppType): RatePreset = when (appType) {
        AppType.PATHAO -> pathao
        AppType.INDRIVE -> indrive
        AppType.UBER -> uber
        AppType.HOMUCH -> homuch
    }

    fun withPreset(appType: AppType, preset: RatePreset): AppRateSettings = when (appType) {
        AppType.PATHAO -> copy(pathao = preset)
        AppType.INDRIVE -> copy(indrive = preset)
        AppType.UBER -> copy(uber = preset)
        AppType.HOMUCH -> copy(homuch = preset)
    }

    companion object {
        fun defaults(userId: String = ""): AppRateSettings = AppRateSettings(userId = userId)
    }
}

object FormatUtils {
    private val decimalFormat = DecimalFormat("#,##0.00")
    private val pctFormat = DecimalFormat("0.##")
    private val dateTimeFormat = SimpleDateFormat("MMM dd, hh:mm a", Locale.US)
    private val shortDateFormat = SimpleDateFormat("MMM dd", Locale.US)

    fun formatAmount(amount: Double): String = decimalFormat.format(amount)

    fun formatNpr(amount: Double): String = "NPR ${decimalFormat.format(amount)}"

    fun formatRs(amount: Double): String = "रू${decimalFormat.format(amount)}"

    fun formatPct(pct: Double): String = "${pctFormat.format(pct)}%"

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "Just now"
        return dateTimeFormat.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return "Today"
        return shortDateFormat.format(Date(millis))
    }

    fun startOfFilterMillis(filter: DateFilter): Long {
        val cal = Calendar.getInstance()
        return when (filter) {
            DateFilter.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            DateFilter.WEEK -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            DateFilter.MONTH -> {
                cal.add(Calendar.DAY_OF_YEAR, -29)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            DateFilter.ALL -> 0L
        }
    }
}
