package com.example.ui.calculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppType
import com.example.model.FormatUtils
import com.example.model.PaymentMethod
import com.example.model.RatePreset
import com.example.model.TripCalculation
import com.example.ui.components.DashedDivider
import com.example.ui.components.DateSelectorRow
import com.example.ui.components.PlatformPill
import com.example.ui.components.ReceiptRow
import com.example.ui.components.appAccentColors
import com.example.ui.theme.LocalRideLedgerExtras
import com.example.ui.theme.MonoFontFamily
import com.example.viewmodel.CalculatorState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalculatorScreen(
    state: CalculatorState,
    calculation: TripCalculation,
    nepaliHints: Boolean,
    isDarkTheme: Boolean,
    onQuickToggleTheme: () -> Unit,
    onSelectApp: (AppType) -> Unit,
    onFareChange: (String) -> Unit,
    onBonusChange: (String) -> Unit,
    onDiscountChange: (String) -> Unit,
    onTipChange: (String) -> Unit,
    onInsuranceChange: (String) -> Unit,
    onDateChange: (Long) -> Unit,
    onTripRefChange: (String) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    onToggleRateEditor: () -> Unit,
    onUpdatePreset: ((RatePreset) -> RatePreset) -> Unit,
    onClearOverride: () -> Unit,
    onLoadSample: () -> Unit,
    onReset: () -> Unit,
    onSaveTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalRideLedgerExtras.current
    val (accentFg, accentBg) = appAccentColors(state.selectedApp)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    val fareRequester = remember { BringIntoViewRequester() }
    val bonusRequester = remember { BringIntoViewRequester() }
    val discountRequester = remember { BringIntoViewRequester() }
    val tipRequester = remember { BringIntoViewRequester() }
    val refRequester = remember { BringIntoViewRequester() }

    val isAllEarnedPreset = calculation.preset.commissionPct == 0.0 &&
        calculation.preset.serviceVatPct == 0.0 &&
        calculation.preset.govtTaxPct == 0.0 &&
        calculation.preset.tdsPct == 0.0 &&
        calculation.preset.insuranceFee == 0.0 &&
        calculation.pickupBonus == 0.0 &&
        calculation.insuranceFee == 0.0

    val isPathaoReverse = state.selectedApp == AppType.PATHAO
    val tripDateLabel = FormatUtils.shortFriendlyDate(state.selectedDateMillis)
    val isNonTodayDate = !FormatUtils.isSameDay(state.selectedDateMillis, System.currentTimeMillis())

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = if (isImeVisible) 6.dp else 12.dp,
                bottom = if (isImeVisible) 24.dp else 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (isImeVisible) 10.dp else 14.dp)
        ) {
            // Item 0: Header row (compact when keyboard is open)
            item {
                AnimatedVisibility(visible = !isImeVisible) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Earning Calculator",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = when (state.selectedApp) {
                                    AppType.PATHAO -> "Enter passenger paid amount for exact earning"
                                    AppType.INDRIVE -> "Enter cash fare received for exact earning"
                                    else -> "Enter amount — 100% counted as your earning"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(14.dp)
                            )
                        ) {
                            IconButton(
                                onClick = onQuickToggleTheme,
                                modifier = Modifier.testTag("quick_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = stringResource(R.string.cd_toggle_theme),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Item 1: 4-App Selector Row: Pathao, inDrive, Uber, HowMuch
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlatformPill(
                            appType = AppType.PATHAO,
                            selected = state.selectedApp == AppType.PATHAO,
                            onClick = { onSelectApp(AppType.PATHAO) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_chip_pathao")
                        )
                        PlatformPill(
                            appType = AppType.INDRIVE,
                            selected = state.selectedApp == AppType.INDRIVE,
                            onClick = { onSelectApp(AppType.INDRIVE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_chip_indrive")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlatformPill(
                            appType = AppType.UBER,
                            selected = state.selectedApp == AppType.UBER,
                            onClick = { onSelectApp(AppType.UBER) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_chip_uber")
                        )
                        PlatformPill(
                            appType = AppType.HOMUCH,
                            selected = state.selectedApp == AppType.HOMUCH,
                            onClick = { onSelectApp(AppType.HOMUCH) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("app_chip_homuch")
                        )
                    }
                }
            }

            // Item 2: Live Hero Net Earning Card (scales compactly while typing!)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (isImeVisible) 18.dp else 24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF055A43),
                                    Color(0xFF0B7D5D)
                                )
                            )
                        )
                        .padding(
                            horizontal = if (isImeVisible) 16.dp else 20.dp,
                            vertical = if (isImeVisible) 12.dp else 20.dp
                        )
                ) {
                    if (isImeVisible) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "My Earning · ${state.selectedApp.displayName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = if (state.selectedApp == AppType.PATHAO && nepaliHints) {
                                        FormatUtils.formatRs(calculation.netEarning)
                                    } else {
                                        FormatUtils.formatNpr(calculation.netEarning)
                                    },
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.testTag("hero_net_earning")
                                )
                            }
                            if (calculation.appOwesDriver > 0.0) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "${state.selectedApp.displayName} Pays ${FormatUtils.formatAmount(calculation.appOwesDriver)}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color(0xFFA7F3D0),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else if (calculation.dueToApp > 0.0) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Due ${FormatUtils.formatAmount(calculation.dueToApp)}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color(0xFFFDE68A),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (state.selectedApp == AppType.PATHAO && nepaliHints) {
                                        "My Earning · ट्रिपको कमाई"
                                    } else {
                                        "My Income · ${state.selectedApp.displayName}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = if (isAllEarnedPreset) "100% Earned" else state.paymentMethod.displayName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = if (state.selectedApp == AppType.PATHAO && nepaliHints) {
                                    FormatUtils.formatRs(calculation.netEarning)
                                } else {
                                    FormatUtils.formatNpr(calculation.netEarning)
                                },
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 36.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White,
                                modifier = Modifier.testTag("hero_net_earning")
                            )

                            if (calculation.tip > 0.0 || isNonTodayDate) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = buildString {
                                        if (calculation.tip > 0.0) {
                                            append("Includes +${FormatUtils.formatNpr(calculation.tip)} tip (0% fee)")
                                        }
                                        if (calculation.tip > 0.0 && isNonTodayDate) append(" · ")
                                        if (isNonTodayDate) append("Date: $tripDateLabel")
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFA7F3D0)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                HeroMetric(
                                    label = "Customer Pays",
                                    value = FormatUtils.formatNpr(calculation.customerPays)
                                )
                                HeroMetric(
                                    label = "Total Fees/Tax",
                                    value = FormatUtils.formatNpr(calculation.totalDeductions)
                                )
                                if (calculation.appOwesDriver > 0.0) {
                                    HeroMetric(
                                        label = "${state.selectedApp.displayName} Pays",
                                        value = FormatUtils.formatNpr(calculation.appOwesDriver),
                                        valueColor = Color(0xFFA7F3D0)
                                    )
                                } else {
                                    HeroMetric(
                                        label = "Due to App",
                                        value = FormatUtils.formatNpr(calculation.dueToApp),
                                        valueColor = Color(0xFFFDE68A)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Item 3: Inputs Card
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Trip Amounts (NPR)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = onLoadSample,
                                    modifier = Modifier.testTag("load_sample_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoFixHigh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Sample")
                                }
                                TextButton(
                                    onClick = onReset,
                                    modifier = Modifier.testTag("reset_calculator_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Clear")
                                }
                            }
                        }

                        // Uber & HowMuch 100% earned callout
                        if (isAllEarnedPreset && (state.selectedApp == AppType.UBER || state.selectedApp == AppType.HOMUCH)) {
                            Surface(
                                color = extras.positiveBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = extras.positiveFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "All amount entered on ${state.selectedApp.displayName} counts as your earning.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = extras.positiveFg
                                    )
                                }
                            }
                        }

                        // Primary Fare / Passenger Paid input
                        OutlinedTextField(
                            value = state.fareInput,
                            onValueChange = onFareChange,
                            label = {
                                Text(
                                    when {
                                        isPathaoReverse -> if (nepaliHints) {
                                            "Passenger Paid (कस्टमरले तिरेको)"
                                        } else {
                                            "Passenger Paid"
                                        }
                                        state.selectedApp == AppType.PATHAO -> if (nepaliHints) {
                                            "Trip Fare (यात्रा भाडा)"
                                        } else {
                                            "Trip Fare"
                                        }
                                        state.selectedApp == AppType.INDRIVE -> "Fare Received (Cash)"
                                        else -> "Amount Earned"
                                    }
                                )
                            },
                            supportingText = if (isPathaoReverse) {
                                {
                                    Text(
                                        text = "Auto-removes ${FormatUtils.formatPct(calculation.preset.govtTaxPct)} Govt Tax, insurance & ${FormatUtils.formatPct(calculation.preset.tdsPct)} TDS",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            } else null,
                            prefix = {
                                Text(
                                    if (state.selectedApp == AppType.PATHAO && nepaliHints) "रू " else "NPR ",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            },
                            placeholder = { Text("0.00") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentFg,
                                focusedLabelColor = accentFg
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(fareRequester)
                                .onFocusEvent { focus ->
                                    if (focus.isFocused) {
                                        scope.launch {
                                            delay(120)
                                            fareRequester.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("fare_input")
                        )

                        // Bonus & Insurance row (always optional)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = state.bonusInput,
                                onValueChange = onBonusChange,
                                label = {
                                    Text(
                                        if (state.selectedApp == AppType.PATHAO && nepaliHints) {
                                            "Bonus (पिकअप)"
                                        } else {
                                            "Bonus (optional)"
                                        }
                                    )
                                },
                                placeholder = { Text("0.00") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .bringIntoViewRequester(bonusRequester)
                                    .onFocusEvent { focus ->
                                        if (focus.isFocused) {
                                            scope.launch {
                                                delay(120)
                                                bonusRequester.bringIntoView()
                                            }
                                        }
                                    }
                                    .testTag("bonus_input")
                            )
                            OutlinedTextField(
                                value = state.insuranceInput,
                                onValueChange = onInsuranceChange,
                                label = {
                                    Text(
                                        if (state.selectedApp == AppType.PATHAO && nepaliHints) {
                                            "Insurance (ईन्स्योरेन्स)"
                                        } else {
                                            "Insurance / Fee"
                                        }
                                    )
                                },
                                placeholder = { Text("0.00") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusEvent { focus ->
                                        if (focus.isFocused) {
                                            scope.launch {
                                                delay(120)
                                                bonusRequester.bringIntoView()
                                            }
                                        }
                                    }
                                    .testTag("insurance_input")
                            )
                        }

                        // Optional Pathao Promo Discount (reduces Customer Pays, keeps fare/tax/TDS on full bill)
                        if (state.selectedApp == AppType.PATHAO) {
                            OutlinedTextField(
                                value = state.discountInput,
                                onValueChange = onDiscountChange,
                                label = {
                                    Text(
                                        if (nepaliHints) {
                                            "Discount (छुट — optional)"
                                        } else {
                                            "Discount (optional)"
                                        }
                                    )
                                },
                                supportingText = {
                                    Text(
                                        text = "Promo discount added back to calculate full fare, tax & Pathao payout",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                prefix = {
                                    Text(
                                        if (nepaliHints) "- रू " else "- NPR ",
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = extras.deductionFg
                                    )
                                },
                                placeholder = { Text("0.00") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentFg,
                                    focusedLabelColor = accentFg
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(discountRequester)
                                    .onFocusEvent { focus ->
                                        if (focus.isFocused) {
                                            scope.launch {
                                                delay(120)
                                                discountRequester.bringIntoView()
                                            }
                                        }
                                    }
                                    .testTag("discount_input")
                            )
                        }

                        // Optional Passenger Tip (added directly to driver income, never alters formula/fees)
                        OutlinedTextField(
                            value = state.tipInput,
                            onValueChange = onTipChange,
                            label = {
                                Text(
                                    if (state.selectedApp == AppType.PATHAO && nepaliHints) {
                                        "Tip (टिप्स — optional)"
                                    } else {
                                        "Tip (optional)"
                                    }
                                )
                            },
                            supportingText = {
                                Text(
                                    text = "Added 100% to your earning — does not affect tax, TDS, or due to app",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            prefix = {
                                Text(
                                    if (state.selectedApp == AppType.PATHAO && nepaliHints) "रू " else "NPR ",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            },
                            placeholder = { Text("0.00") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = extras.positiveFg,
                                focusedLabelColor = extras.positiveFg
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(tipRequester)
                                .onFocusEvent { focus ->
                                    if (focus.isFocused) {
                                        scope.launch {
                                            delay(120)
                                            tipRequester.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("tip_input")
                        )

                        // Date selector for logging forgotten past trips
                        DateSelectorRow(
                            selectedMillis = state.selectedDateMillis,
                            onDateSelected = onDateChange,
                            testTagPrefix = "trip_date",
                            label = "Trip Date"
                        )

                        // Trip ref & payment mode
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PaymentMethod.entries.forEach { method ->
                                val selected = state.paymentMethod == method
                                FilterChip(
                                    selected = selected,
                                    onClick = { onPaymentMethodChange(method) },
                                    label = { Text(method.displayName) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Payments,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.tripRefInput,
                            onValueChange = onTripRefChange,
                            label = { Text("Trip ID or Route (optional)") },
                            placeholder = { Text("e.g. K8D62L or JP Rd → Airport") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(refRequester)
                                .onFocusEvent { focus ->
                                    if (focus.isFocused) {
                                        scope.launch {
                                            delay(120)
                                            refRequester.bringIntoView()
                                        }
                                    }
                                }
                                .testTag("trip_ref_input")
                        )

                        // Expandable inline rate tweaks
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .clickable(onClick = onToggleRateEditor)
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (state.overridePreset != null) {
                                            "Custom Trip Rates (Active)"
                                        } else {
                                            "Tax & Commission Rates"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Comm ${FormatUtils.formatPct(calculation.preset.commissionPct)} · " +
                                            "VAT/Tax ${FormatUtils.formatPct(calculation.preset.govtTaxPct)} · " +
                                            "TDS ${FormatUtils.formatPct(calculation.preset.tdsPct)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (state.showRateEditor) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (state.showRateEditor) "Collapse rates" else "Expand rates",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(
                            visible = state.showRateEditor,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            InlineRateEditor(
                                preset = calculation.preset,
                                hasOverride = state.overridePreset != null,
                                onUpdatePreset = onUpdatePreset,
                                onClearOverride = onClearOverride
                            )
                        }
                    }
                }
            }

            // Item 4: Authentic Receipt Breakdown Card
            item {
                ReceiptBreakdownCard(
                    calc = calculation,
                    tripRef = state.tripRefInput,
                    paymentMethod = state.paymentMethod,
                    nepaliHints = nepaliHints,
                    accentFg = accentFg,
                    accentBg = accentBg,
                    settlementFg = extras.settlementFg,
                    settlementBg = extras.settlementBg,
                    positiveFg = extras.positiveFg,
                    deductionFg = extras.deductionFg
                )
            }

            // Item 5: Save Trip Button
            item {
                Button(
                    onClick = onSaveTrip,
                    enabled = !state.isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_trip_button")
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isNonTodayDate) {
                                "Save ${state.selectedApp.displayName} ($tripDateLabel) · ${FormatUtils.formatNpr(calculation.netEarning)}"
                            } else {
                                "Save ${state.selectedApp.displayName} Trip · ${FormatUtils.formatNpr(calculation.netEarning)}"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun HeroMetric(
    label: String,
    value: String,
    valueColor: Color = Color.White
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
    }
}

@Composable
private fun InlineRateEditor(
    preset: RatePreset,
    hasOverride: Boolean,
    onUpdatePreset: ((RatePreset) -> RatePreset) -> Unit,
    onClearOverride: () -> Unit
) {
    var commText by remember(preset.commissionPct) { mutableStateOf(formatRate(preset.commissionPct)) }
    var serviceVatText by remember(preset.serviceVatPct) { mutableStateOf(formatRate(preset.serviceVatPct)) }
    var taxText by remember(preset.govtTaxPct) { mutableStateOf(formatRate(preset.govtTaxPct)) }
    var tdsText by remember(preset.tdsPct) { mutableStateOf(formatRate(preset.tdsPct)) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = commText,
                onValueChange = { raw ->
                    commText = raw
                    raw.toDoubleOrNull()?.let { v ->
                        onUpdatePreset { it.copy(commissionPct = v.coerceIn(0.0, 100.0)) }
                    }
                },
                label = { Text("Service Comm %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = serviceVatText,
                onValueChange = { raw ->
                    serviceVatText = raw
                    raw.toDoubleOrNull()?.let { v ->
                        onUpdatePreset { it.copy(serviceVatPct = v.coerceIn(0.0, 100.0)) }
                    }
                },
                label = { Text("Service VAT %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = taxText,
                onValueChange = { raw ->
                    taxText = raw
                    raw.toDoubleOrNull()?.let { v ->
                        onUpdatePreset { it.copy(govtTaxPct = v.coerceIn(0.0, 100.0)) }
                    }
                },
                label = { Text("Govt Tax / VAT %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = tdsText,
                onValueChange = { raw ->
                    tdsText = raw
                    raw.toDoubleOrNull()?.let { v ->
                        onUpdatePreset { it.copy(tdsPct = v.coerceIn(0.0, 100.0)) }
                    }
                },
                label = { Text("Govt TDS %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Fare VAT included in fare",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                )
                Text(
                    text = if (preset.fareVatInclusive) "inDrive style (5/105 of fare)" else "Pathao style (5% Govt Tax)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = preset.fareVatInclusive,
                onCheckedChange = { checked ->
                    onUpdatePreset { it.copy(fareVatInclusive = checked) }
                }
            )
        }
        if (hasOverride) {
            OutlinedButton(
                onClick = onClearOverride,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Use Saved Default Rates")
            }
        }
    }
}

@Composable
fun ReceiptBreakdownCard(
    calc: TripCalculation,
    tripRef: String,
    paymentMethod: PaymentMethod,
    nepaliHints: Boolean,
    accentFg: Color,
    accentBg: Color,
    settlementFg: Color,
    settlementBg: Color,
    positiveFg: Color,
    deductionFg: Color,
    modifier: Modifier = Modifier
) {
    val isPathaoHint = calc.appType == AppType.PATHAO && nepaliHints
    val money: (Double) -> String = { if (isPathaoHint) FormatUtils.formatRs(it) else FormatUtils.formatNpr(it) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = "Receipt breakdown",
                            tint = accentFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "${calc.appType.displayName} Receipt",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        if (tripRef.isNotBlank()) {
                            Text(
                                text = tripRef,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Surface(
                    color = accentBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = when {
                            calc.totalDeductions == 0.0 && calc.dueToApp == 0.0 -> "100% Net"
                            calc.preset.fareVatInclusive -> "VAT Incl."
                            else -> "Tax Excl."
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))

            // Section 1: Customer Billing / Received
            Text(
                text = if (calc.preset.fareVatInclusive) "I RECEIVED" else {
                    if (isPathaoHint) "CUSTOMER BILL · शुल्क विवरण" else "CUSTOMER BILL"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))

            ReceiptRow(
                label = if (isPathaoHint) "Fare (शुल्कहरू)" else "Fare",
                value = money(calc.fare)
            )
            if (calc.insuranceFee > 0.0) {
                ReceiptRow(
                    label = if (isPathaoHint) "Insurance Fee (ईन्स्योरेन्स शुल्क)" else "Insurance / Booking Fee",
                    value = money(calc.insuranceFee)
                )
            }
            if (calc.pickupBonus > 0.0) {
                ReceiptRow(
                    label = if (isPathaoHint) "Pickup Bonus (पिकअप बोनस)" else "Pickup / Surge Bonus",
                    value = "+ ${money(calc.pickupBonus)}",
                    valueColor = positiveFg
                )
            }
            if (!calc.preset.fareVatInclusive && calc.preset.govtTaxPct > 0.0) {
                DashedDivider()
                ReceiptRow(
                    label = if (isPathaoHint) "Subtotal (उप योगफल)" else "Subtotal",
                    value = money(calc.subtotal),
                    isBold = true
                )
                ReceiptRow(
                    label = "Govt Tax (${FormatUtils.formatPct(calc.preset.govtTaxPct)})",
                    value = money(calc.govtTax)
                )
            }
            if (calc.discount > 0.0) {
                ReceiptRow(
                    label = if (isPathaoHint) "Discount (छुट)" else "Discount",
                    value = "- ${money(calc.discount)}",
                    valueColor = deductionFg
                )
            }
            DashedDivider()
            ReceiptRow(
                label = if (calc.preset.fareVatInclusive) {
                    "Total received (${paymentMethod.displayName})"
                } else {
                    if (isPathaoHint) "Customer Pays (कस्टमरले तिर्नपर्ने)" else "Customer Pays"
                },
                value = money(calc.customerPays),
                isBold = true
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            // Section 2: Deductions / Earning Breakdown
            Text(
                text = if (calc.preset.fareVatInclusive) "I PAID (DEDUCTIONS)" else {
                    if (isPathaoHint) "DRIVER EARNING · कमाई विवरण" else "EARNING BREAKDOWN"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))

            if (!calc.preset.fareVatInclusive) {
                ReceiptRow(
                    label = if (isPathaoHint) "Trip Fare (यात्रा भाडा)" else "Trip Fare",
                    value = money(calc.fare)
                )
                if (calc.pickupBonus > 0.0) {
                    ReceiptRow(
                        label = if (isPathaoHint) "Pickup Bonus (पिकअप बोनस)" else "Pickup Bonus",
                        value = money(calc.pickupBonus),
                        valueColor = positiveFg
                    )
                }
            }

            if (calc.serviceFee > 0.0 || calc.preset.commissionPct > 0.0 || calc.appType == AppType.PATHAO) {
                ReceiptRow(
                    label = "${calc.appType.displayName} Service Fee (${FormatUtils.formatPct(calc.preset.commissionPct)})",
                    value = if (calc.serviceFee > 0.0) "- ${money(calc.serviceFee)}" else money(0.0),
                    valueColor = if (calc.serviceFee > 0.0) deductionFg else positiveFg
                )
            }

            if (calc.serviceVat > 0.0 || calc.preset.serviceVatPct > 0.0) {
                ReceiptRow(
                    label = "VAT on Service Fee (${FormatUtils.formatPct(calc.preset.serviceVatPct)})",
                    value = if (calc.serviceVat > 0.0) "- ${money(calc.serviceVat)}" else money(0.0),
                    valueColor = if (calc.serviceVat > 0.0) deductionFg else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (calc.preset.fareVatInclusive && calc.govtTax > 0.0) {
                ReceiptRow(
                    label = "Fare VAT (${FormatUtils.formatPct(calc.preset.govtTaxPct)} incl.)",
                    value = "- ${money(calc.govtTax)}",
                    valueColor = deductionFg
                )
            }

            if (calc.tds > 0.0 || calc.preset.tdsPct > 0.0) {
                ReceiptRow(
                    label = "Govt TDS (${FormatUtils.formatPct(calc.preset.tdsPct)})",
                    subLabel = if (!calc.preset.fareVatInclusive) {
                        "${FormatUtils.formatPct(calc.preset.tdsPct)} of ${money(calc.subtotal)}"
                    } else null,
                    value = if (calc.tds > 0.0) "- ${money(calc.tds)}" else money(0.0),
                    valueColor = if (calc.tds > 0.0) deductionFg else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (calc.preset.fareVatInclusive && calc.totalDeductions > 0.0) {
                DashedDivider()
                ReceiptRow(
                    label = "Total paid",
                    value = "- ${money(calc.totalDeductions)}",
                    valueColor = deductionFg,
                    isBold = true
                )
            }

            if (calc.tip > 0.0) {
                ReceiptRow(
                    label = if (isPathaoHint) "Passenger Tip (टिप्स)" else "Passenger Tip",
                    subLabel = "100% yours · excluded from fees & tax",
                    value = "+ ${money(calc.tip)}",
                    valueColor = positiveFg
                )
            }

            DashedDivider()
            ReceiptRow(
                label = if (isPathaoHint) "My Income (ट्रिपको कमाई)" else "My Income",
                value = money(calc.netEarning),
                valueColor = positiveFg,
                isBold = true
            )

            if (calc.appOwesDriver > 0.0) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = positiveFg.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_will_pay_driver_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = positiveFg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isPathaoHint) {
                                    "Pathao will pay you (पाउने रकम)"
                                } else {
                                    "${calc.appType.displayName} will pay you"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = positiveFg
                            )
                        }
                        Text(
                            text = money(calc.appOwesDriver),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = positiveFg
                        )
                    }
                }
            } else if (calc.dueToApp > 0.0) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = settlementBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = settlementFg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isPathaoHint) {
                                    "You owe Pathao (तिर्नुपर्ने छ)"
                                } else {
                                    "Due to ${calc.appType.displayName}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = settlementFg
                            )
                        }
                        Text(
                            text = money(calc.dueToApp),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = settlementFg
                        )
                    }
                }
            }
        }
    }
}

private fun formatRate(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
