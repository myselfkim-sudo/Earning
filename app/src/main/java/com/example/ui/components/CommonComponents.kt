package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppType
import com.example.model.BackupUiState
import com.example.model.CloudBackupPhase
import com.example.model.ExpenseCategory
import com.example.model.FormatUtils
import com.example.ui.theme.LocalRideLedgerExtras
import com.example.ui.theme.MonoFontFamily

@Composable
fun appAccentColors(appType: AppType): Pair<Color, Color> {
    val extras = LocalRideLedgerExtras.current
    return when (appType) {
        AppType.PATHAO -> extras.pathaoFg to extras.pathaoBg
        AppType.INDRIVE -> extras.indriveFg to extras.indriveBg
        AppType.UBER -> extras.uberFg to extras.uberBg
        AppType.HOMUCH -> extras.homuchFg to extras.homuchBg
    }
}

fun appIcon(appType: AppType): ImageVector = when (appType) {
    AppType.PATHAO -> Icons.Filled.TwoWheeler
    AppType.INDRIVE -> Icons.Filled.DirectionsCar
    AppType.UBER -> Icons.Filled.DirectionsCar
    AppType.HOMUCH -> Icons.Filled.TwoWheeler
}

fun expenseCategoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.FUEL -> Icons.Filled.LocalGasStation
    ExpenseCategory.SERVICE -> Icons.Filled.OilBarrel
    ExpenseCategory.REPAIR -> Icons.Filled.Build
    ExpenseCategory.DATA -> Icons.Filled.SignalCellularAlt
    ExpenseCategory.PARKING -> Icons.Filled.LocalParking
    ExpenseCategory.FOOD -> Icons.Filled.Fastfood
    ExpenseCategory.WASH -> Icons.Filled.LocalCarWash
    ExpenseCategory.OTHER -> Icons.Filled.MoreHoriz
}

@Composable
fun PlatformPill(
    appType: AppType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (accentFg, accentBg) = appAccentColors(appType)
    val bgColor = if (selected) accentFg else MaterialTheme.colorScheme.surface
    val fgColor = if (selected) {
        if (appType == AppType.UBER && LocalRideLedgerExtras.current.isDark) Color(0xFF18181B) else Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val borderColor = if (selected) accentFg else MaterialTheme.colorScheme.outline

    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = bgColor,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (selected) fgColor.copy(alpha = 0.18f) else accentBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = appType.shortCode,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    ),
                    color = if (selected) fgColor else accentFg
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = appType.displayName,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PlatformBadge(appType: AppType, size: Dp = 40.dp) {
    val (accentFg, accentBg) = appAccentColors(appType)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(accentBg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = appType.shortCode,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontFamily = MonoFontFamily
            ),
            color = accentFg
        )
    }
}

@Composable
fun ReceiptRow(
    label: String,
    value: String,
    subLabel: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = label,
                style = if (isBold) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                color = if (isBold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = MonoFontFamily,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
    }
}

@Composable
fun DashedDivider(
    color: Color = MaterialTheme.colorScheme.outline,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(1.dp)
    ) {
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        )
    }
}

@Composable
fun MetricMiniStat(
    label: String,
    amount: Double,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = FormatUtils.formatNpr(amount),
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun backupStatusVisuals(state: BackupUiState): Triple<ImageVector, Color, Color> {
    val extras = LocalRideLedgerExtras.current
    return when (state.phase) {
        CloudBackupPhase.SYNCED -> Triple(Icons.Filled.CloudDone, extras.positiveFg, MaterialTheme.colorScheme.primaryContainer)
        CloudBackupPhase.SYNCING -> Triple(Icons.Filled.CloudSync, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        CloudBackupPhase.PENDING -> Triple(Icons.Filled.CloudUpload, extras.settlementFg, extras.settlementBg)
        CloudBackupPhase.ERROR -> Triple(Icons.Filled.CloudOff, extras.deductionFg, extras.deductionBg)
    }
}

@Composable
fun CloudBackupCard(
    backupState: BackupUiState,
    userEmail: String?,
    onBackupNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, fgColor, bgColor) = backupStatusVisuals(backupState)
    val headline = when (backupState.phase) {
        CloudBackupPhase.SYNCED -> "Auto-Backup On · Synced"
        CloudBackupPhase.SYNCING -> if (backupState.isManualBackingUp) "Backing up to cloud…" else "Syncing with cloud…"
        CloudBackupPhase.PENDING -> "Pending Cloud Upload"
        CloudBackupPhase.ERROR -> "Cloud Backup Offline"
    }
    val detail = buildString {
        append("${backupState.tripCount} trips · ${backupState.expenseCount} expenses")
        backupState.lastSyncedMillis?.let { millis ->
            append(" · Last: ${FormatUtils.formatDateTime(millis)}")
        }
    }
    val hint = when (backupState.phase) {
        CloudBackupPhase.ERROR -> backupState.errorMessage
            ?: "Your entries stay safe on this phone and will auto-backup when online."
        else -> "Every trip & expense saves automatically to ${userEmail ?: "your Google account"}."
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor),
                    contentAlignment = Alignment.Center
                ) {
                    if (backupState.isManualBackingUp) {
                        CircularProgressIndicator(
                            color = fgColor,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = stringResource(R.string.cd_cloud_backup_status),
                            tint = fgColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = if (backupState.phase == CloudBackupPhase.ERROR) fgColor else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onBackupNow,
                enabled = !backupState.isManualBackingUp,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("backup_now_button")
            ) {
                if (backupState.isManualBackingUp) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.backup_backing_up))
                } else {
                    Icon(
                        imageVector = Icons.Filled.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.backup_now_button))
                }
            }
        }
    }
}

@Composable
fun CloudBackupStrip(
    backupState: BackupUiState,
    onBackupNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, fgColor, bgColor) = backupStatusVisuals(backupState)
    val label = when (backupState.phase) {
        CloudBackupPhase.SYNCED -> "Auto-backed up"
        CloudBackupPhase.SYNCING -> if (backupState.isManualBackingUp) "Backing up…" else "Syncing…"
        CloudBackupPhase.PENDING -> "Pending upload"
        CloudBackupPhase.ERROR -> "Offline · Will auto-sync"
    }
    val subLabel = backupState.lastSyncedMillis?.let {
        "Synced ${FormatUtils.formatDateTime(it)}"
    } ?: "Tap Backup to verify cloud save"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                if (backupState.isManualBackingUp) {
                    CircularProgressIndicator(
                        color = fgColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = stringResource(R.string.cd_cloud_backup_status),
                        tint = fgColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onBackupNow,
                enabled = !backupState.isManualBackingUp,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("ledger_backup_button")
            ) {
                Text(
                    text = if (backupState.isManualBackingUp) "Syncing" else stringResource(R.string.backup_short_button),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateSelectorRow(
    selectedMillis: Long,
    onDateSelected: (Long) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
    label: String? = "Date"
) {
    var showDatePicker by remember { mutableStateOf(false) }

    val isToday = FormatUtils.isSameDay(selectedMillis, System.currentTimeMillis())
    val yesterdayMillis = remember {
        java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis
    }
    val isYesterday = FormatUtils.isSameDay(selectedMillis, yesterdayMillis)
    val isCustomDate = !isToday && !isYesterday

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = isToday,
                onClick = {
                    onDateSelected(System.currentTimeMillis())
                },
                label = {
                    Text(
                        text = stringResource(R.string.date_today),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("${testTagPrefix}_today")
            )
            FilterChip(
                selected = isYesterday,
                onClick = {
                    val cal = java.util.Calendar.getInstance()
                    cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                    onDateSelected(cal.timeInMillis)
                },
                label = {
                    Text(
                        text = stringResource(R.string.date_yesterday),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("${testTagPrefix}_yesterday")
            )
            FilterChip(
                selected = isCustomDate,
                onClick = { showDatePicker = true },
                label = {
                    Text(
                        text = if (isCustomDate) {
                            FormatUtils.formatShortDate(selectedMillis)
                        } else {
                            stringResource(R.string.date_pick)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = stringResource(R.string.cd_pick_date),
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("${testTagPrefix}_pick")
            )
        }
    }

    if (showDatePicker) {
        val localCal = remember(selectedMillis) {
            java.util.Calendar.getInstance().apply { timeInMillis = selectedMillis }
        }
        val initialUtcMillis = remember(selectedMillis) {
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
                            onDateSelected(FormatUtils.combineUtcDateWithCurrentTime(utcMillis))
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_confirm")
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

