package com.example.ui.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BackupUiState
import com.example.model.DateFilter
import com.example.model.ExpenseRecord
import com.example.model.FormatUtils
import com.example.model.RatePreset
import com.example.model.TripCalculation
import com.example.model.TripRecord
import com.example.pdf.PdfReportGenerator
import kotlinx.coroutines.launch
import com.example.ui.calculator.ReceiptBreakdownCard
import com.example.ui.components.CloudBackupStrip
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricMiniStat
import com.example.ui.components.PlatformBadge
import com.example.ui.components.appAccentColors
import com.example.ui.components.expenseCategoryIcon
import com.example.ui.theme.LocalRideLedgerExtras
import com.example.ui.theme.MonoFontFamily
import com.example.viewmodel.AppSummary
import com.example.viewmodel.LedgerSummary

private enum class ActivityFilter(val label: String) {
    ALL("All"),
    TRIPS("Trips"),
    EXPENSES("Expenses")
}

private sealed class ActivityEntry(val key: String, val timestamp: Long) {
    data class Trip(val record: TripRecord) : ActivityEntry("t_${record.id}", record.effectiveMillis)
    data class Expense(val record: ExpenseRecord) : ActivityEntry("e_${record.id}", record.effectiveMillis)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(
    summary: LedgerSummary,
    backupState: BackupUiState,
    nepaliHints: Boolean,
    driverName: String?,
    driverEmail: String?,
    onFilterChange: (DateFilter) -> Unit,
    onStepDay: (Int) -> Unit,
    onSelectDay: (Long) -> Unit,
    onBackupNow: () -> Unit,
    onDeleteTrip: (String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalRideLedgerExtras.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activityFilter by remember { mutableStateOf(ActivityFilter.ALL) }
    var selectedTrip by remember { mutableStateOf<TripRecord?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            isExportingPdf = true
            scope.launch {
                val result = PdfReportGenerator.writeReportToUri(
                    context = context,
                    uri = uri,
                    summary = summary,
                    driverName = driverName,
                    driverEmail = driverEmail
                )
                isExportingPdf = false
                result.onSuccess {
                    onShowMessage("PDF report saved (${summary.periodLabel})")
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "Could not save PDF report.")
                }
            }
        }
    }

    val visibleDailyGroups = remember(summary.dailyGroups, activityFilter) {
        summary.dailyGroups.mapNotNull { group ->
            val items = buildList {
                if (activityFilter != ActivityFilter.EXPENSES) {
                    group.trips.forEach { add(ActivityEntry.Trip(it)) }
                }
                if (activityFilter != ActivityFilter.TRIPS) {
                    group.expenses.forEach { add(ActivityEntry.Expense(it)) }
                }
            }.sortedByDescending { it.timestamp }
            if (items.isEmpty()) null else group to items
        }
    }

    val maxAppNet = remember(summary.appSummaries) {
        (summary.appSummaries.maxOfOrNull { it.netEarning } ?: 0.0).coerceAtLeast(1.0)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Ledger & Summary",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Net profit after app fees, taxes & expenses",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Cloud backup status strip with quick Backup button
            item {
                CloudBackupStrip(
                    backupState = backupState,
                    onBackupNow = onBackupNow
                )
            }

            // Period filter row (Today uses per-day arrow switcher below)
            item {
                val ledgerFilters = remember {
                    listOf(DateFilter.TODAY, DateFilter.WEEK, DateFilter.MONTH, DateFilter.ALL)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ledgerFilters) { filter ->
                        FilterChip(
                            selected = filter == summary.filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            // Per-day arrow stepper (shown on Today tab to step day-by-day)
            if (summary.filter == DateFilter.TODAY) {
                item {
                    DayNavigatorBar(
                        selectedDayMillis = summary.selectedDayMillis,
                        onPrevDay = { onStepDay(-1) },
                        onNextDay = { onStepDay(1) },
                        onPickDay = onSelectDay
                    )
                }
            }

            // Take-Home Profit Hero Card
            item {
                val profitPositive = summary.takeHomeProfit >= 0.0
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = if (profitPositive) {
                                    listOf(Color(0xFF055A43), Color(0xFF0A8562))
                                } else {
                                    listOf(Color(0xFF991B1B), Color(0xFFC81E1E))
                                }
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Text(
                            text = "Take-Home Profit (${summary.periodLabel})",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = FormatUtils.formatNpr(summary.takeHomeProfit),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 34.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${summary.filteredTrips.size} trips · ${summary.filteredExpenses.size} expenses",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Visual allocation bar (Profit vs Expenses vs App Fees/Tax)
                        ProfitBreakdownBar(
                            netProfit = summary.takeHomeProfit.coerceAtLeast(0.0),
                            expenses = summary.totalExpenses.coerceAtLeast(0.0),
                            fees = summary.totalDeductions.coerceAtLeast(0.0)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LedgerHeroMetric("Earnings", FormatUtils.formatAmount(summary.totalNetEarning), Color(0xFFA7F3D0))
                            LedgerHeroMetric("Expenses", FormatUtils.formatAmount(summary.totalExpenses), Color(0xFFFECACA))
                            LedgerHeroMetric("Due to Apps", FormatUtils.formatAmount(summary.totalDueToApp), Color(0xFFFDE68A))
                        }
                    }
                }
            }

            // Export PDF Statement button
            item {
                Button(
                    onClick = {
                        pdfLauncher.launch(PdfReportGenerator.suggestFileName(summary))
                    },
                    enabled = !isExportingPdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("download_pdf_button")
                ) {
                    if (isExportingPdf) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.generating_pdf))
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.download_pdf_button)} (${summary.periodLabel})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Platform Breakdown Card with horizontal bars
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Earnings by App",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        summary.appSummaries.forEach { appSummary ->
                            AppSummaryRow(
                                summary = appSummary,
                                ratio = (appSummary.netEarning / maxAppNet).toFloat().coerceIn(0f, 1f)
                            )
                        }
                    }
                }
            }

            // Activity Filter Header (Date-wise breakdown)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daily Activity",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (visibleDailyGroups.isNotEmpty()) {
                        Text(
                            text = "${visibleDailyGroups.size} ${if (visibleDailyGroups.size == 1) "day" else "days"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActivityFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activityFilter == filter,
                            onClick = { activityFilter = filter },
                            label = { Text(filter.label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }

            if (visibleDailyGroups.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = "No activity yet",
                        subtitle = "Calculate and save a ride trip or log an expense to see your day-by-day summary here."
                    )
                }
            } else {
                visibleDailyGroups.forEach { (group, dayEntries) ->
                    item(key = "day_header_${group.dayStartMillis}") {
                        DaySummaryHeaderCard(group = group)
                    }
                    items(dayEntries, key = { it.key }) { entry ->
                        when (entry) {
                            is ActivityEntry.Trip -> TripActivityCard(
                                trip = entry.record,
                                onClick = { selectedTrip = entry.record },
                                onDelete = { onDeleteTrip(entry.record.id) }
                            )
                            is ActivityEntry.Expense -> ExpenseActivityCard(
                                expense = entry.record,
                                onDelete = { onDeleteExpense(entry.record.id) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    // Trip Receipt Detail Bottom Sheet
    selectedTrip?.let { trip ->
        val (accentFg, accentBg) = appAccentColors(trip.parsedAppType)
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val calc = TripCalculation(
            appType = trip.parsedAppType,
            fare = trip.fare,
            pickupBonus = trip.pickupBonus,
            tip = trip.tip,
            discount = trip.discount,
            insuranceFee = trip.insuranceFee,
            preset = RatePreset(
                commissionPct = trip.commissionPct,
                serviceVatPct = trip.serviceVatPct,
                govtTaxPct = trip.govtTaxPct,
                tdsPct = trip.tdsPct,
                insuranceFee = trip.insuranceFee,
                fareVatInclusive = trip.fareVatInclusive
            ),
            subtotal = trip.fare + trip.pickupBonus + trip.insuranceFee,
            govtTax = trip.govtTax,
            customerPays = trip.customerPays,
            serviceFee = trip.serviceFee,
            serviceVat = trip.serviceVat,
            tds = trip.tds,
            totalDeductions = trip.totalDeductions,
            netEarning = trip.netEarning,
            dueToApp = trip.dueToApp,
            appOwesDriver = trip.appOwesDriver
        )
        ModalBottomSheet(
            onDismissRequest = { selectedTrip = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = FormatUtils.formatDateTime(trip.effectiveMillis),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                ReceiptBreakdownCard(
                    calc = calc,
                    tripRef = trip.tripRef,
                    paymentMethod = trip.parsedPaymentMethod,
                    nepaliHints = nepaliHints,
                    accentFg = accentFg,
                    accentBg = accentBg,
                    settlementFg = extras.settlementFg,
                    settlementBg = extras.settlementBg,
                    positiveFg = extras.positiveFg,
                    deductionFg = extras.deductionFg
                )
            }
        }
    }
}

@Composable
private fun ProfitBreakdownBar(
    netProfit: Double,
    expenses: Double,
    fees: Double
) {
    val total = (netProfit + expenses + fees).takeIf { it > 0.0 } ?: 1.0
    val profitFrac = (netProfit / total).toFloat()
    val expenseFrac = (expenses / total).toFloat()
    val feeFrac = (fees / total).toFloat()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(6.dp))
    ) {
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            size = size,
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        var startX = 0f
        if (profitFrac > 0f) {
            val w = size.width * profitFrac
            drawRect(color = Color(0xFF6EE7B7), topLeft = androidx.compose.ui.geometry.Offset(startX, 0f), size = Size(w, size.height))
            startX += w
        }
        if (expenseFrac > 0f) {
            val w = size.width * expenseFrac
            drawRect(color = Color(0xFFFCA5A5), topLeft = androidx.compose.ui.geometry.Offset(startX, 0f), size = Size(w, size.height))
            startX += w
        }
        if (feeFrac > 0f) {
            val w = size.width * feeFrac
            drawRect(color = Color(0xFFFCD34D), topLeft = androidx.compose.ui.geometry.Offset(startX, 0f), size = Size(w, size.height))
        }
    }
}

@Composable
private fun LedgerHeroMetric(label: String, value: String, color: Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f)
        )
        Text(
            text = "NPR $value",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = color
        )
    }
}

@Composable
private fun AppSummaryRow(
    summary: AppSummary,
    ratio: Float
) {
    val (accentFg, _) = appAccentColors(summary.appType)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformBadge(appType = summary.appType, size = 34.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.appType.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${summary.tripCount} trips · Fees ${FormatUtils.formatAmount(summary.totalDeductions)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MetricMiniStat(
                label = "Net",
                amount = summary.netEarning,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
        ) {
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            if (ratio > 0f) {
                drawRoundRect(
                    color = accentFg,
                    size = Size(size.width * ratio, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun TripActivityCard(
    trip: TripRecord,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val extras = LocalRideLedgerExtras.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformBadge(appType = trip.parsedAppType, size = 42.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trip.tripRef.ifBlank { "${trip.parsedAppType.displayName} Trip" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("Fare ${FormatUtils.formatAmount(trip.fare)}")
                        if (trip.discount > 0.0) {
                            append(" · Disc ${FormatUtils.formatAmount(trip.discount)}")
                        }
                        if (trip.tip > 0.0) {
                            append(" · Tip ${FormatUtils.formatAmount(trip.tip)}")
                        }
                        append(" · ${FormatUtils.formatDateTime(trip.effectiveMillis)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+ ${FormatUtils.formatAmount(trip.netEarning)}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = extras.positiveFg
                )
                if (trip.appOwesDriver > 0.0) {
                    Text(
                        text = "Pays ${FormatUtils.formatAmount(trip.appOwesDriver)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = extras.positiveFg
                    )
                } else if (trip.dueToApp > 0.0) {
                    Text(
                        text = "Due ${FormatUtils.formatAmount(trip.dueToApp)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = extras.settlementFg
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_item),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ExpenseActivityCard(
    expense: ExpenseRecord,
    onDelete: () -> Unit
) {
    val extras = LocalRideLedgerExtras.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(extras.deductionBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = expenseCategoryIcon(expense.parsedCategory),
                    contentDescription = expense.parsedCategory.displayName,
                    tint = extras.deductionFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.parsedCategory.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = (if (expense.note.isNotBlank()) "${expense.note} · " else "") +
                        FormatUtils.formatDateTime(expense.effectiveMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "- ${FormatUtils.formatAmount(expense.amount)}",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = extras.deductionFg
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_item),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DaySummaryHeaderCard(
    group: com.example.viewmodel.DailyLedgerGroup
) {
    val extras = LocalRideLedgerExtras.current
    val profitColor = if (group.dayProfit >= 0.0) extras.positiveFg else extras.deductionFg
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(14.dp)
            )
            .testTag("day_header_${group.dayStartMillis}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${group.trips.size} trips · ${group.expenses.size} expenses",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Day Profit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatNpr(group.dayProfit),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = profitColor
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Earn ${FormatUtils.formatAmount(group.totalEarning)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = extras.positiveFg
                )
                Text(
                    text = "Exp ${FormatUtils.formatAmount(group.totalExpenses)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = extras.deductionFg
                )
                Text(
                    text = "Due ${FormatUtils.formatAmount(group.totalDueToApp)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (group.totalDueToApp > 0.0) extras.settlementFg else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayNavigatorBar(
    selectedDayMillis: Long,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onPickDay: (Long) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val todayStart = FormatUtils.startOfTodayMillis()
    val isToday = FormatUtils.isSameDay(selectedDayMillis, todayStart)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .testTag("ledger_day_navigator")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPrevDay,
                modifier = Modifier.testTag("ledger_prev_day")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous day",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showDatePicker = true }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarToday,
                    contentDescription = stringResource(R.string.cd_pick_date),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = FormatUtils.friendlyDayLabel(selectedDayMillis),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isToday) "Tap < for previous days" else "Tap arrows or date to jump",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onNextDay,
                enabled = !isToday,
                modifier = Modifier.testTag("ledger_next_day")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next day",
                    tint = if (isToday) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }

    if (showDatePicker) {
        val localCal = remember(selectedDayMillis) {
            java.util.Calendar.getInstance().apply { timeInMillis = selectedDayMillis }
        }
        val initialUtcMillis = remember(selectedDayMillis) {
            java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    localCal.get(java.util.Calendar.YEAR),
                    localCal.get(java.util.Calendar.MONTH),
                    localCal.get(java.util.Calendar.DAY_OF_MONTH),
                    12, 0, 0
                )
            }.timeInMillis
        }
        val maxSelectableUtc = remember {
            val nowLocal = java.util.Calendar.getInstance()
            java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    nowLocal.get(java.util.Calendar.YEAR),
                    nowLocal.get(java.util.Calendar.MONTH),
                    nowLocal.get(java.util.Calendar.DAY_OF_MONTH),
                    23, 59, 59
                )
                set(java.util.Calendar.MILLISECOND, 999)
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= maxSelectableUtc
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            onPickDay(FormatUtils.combineUtcDateWithCurrentTime(utcMillis))
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("ledger_date_confirm")
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}


