package com.example.ui.expenses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DateFilter
import com.example.model.ExpenseAppScope
import com.example.model.ExpenseCategory
import com.example.model.ExpenseRecord
import com.example.model.FormatUtils
import com.example.model.UiState
import com.example.ui.components.DateSelectorRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.expenseCategoryIcon
import com.example.ui.theme.LocalRideLedgerExtras
import com.example.ui.theme.MonoFontFamily
import com.example.viewmodel.RideLedgerViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpensesScreen(
    expensesUiState: UiState<List<ExpenseRecord>>,
    dateFilter: DateFilter,
    isBusy: Boolean,
    onFilterChange: (DateFilter) -> Unit,
    onSaveExpense: (
        editingId: String?,
        category: ExpenseCategory,
        amountRaw: String,
        appScope: ExpenseAppScope,
        note: String,
        occurredAtMillis: Long,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteExpense: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalRideLedgerExtras.current
    var showSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseRecord?>(null) }

    val allExpenses = (expensesUiState as? UiState.Success)?.data.orEmpty()
    val filteredExpenses = remember(allExpenses, dateFilter) {
        allExpenses.filter { FormatUtils.matchesFilter(it.effectiveMillis, dateFilter) }
    }
    val totalAmount = remember(filteredExpenses) { filteredExpenses.sumOf { it.amount } }
    val topCategory = remember(filteredExpenses) {
        filteredExpenses
            .groupBy { it.parsedCategory }
            .maxByOrNull { (_, list) -> list.sumOf { it.amount } }
            ?.key
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Expenses",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Log fuel, servicing, data & daily riding costs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Period filter chips
            item {
                val periodFilters = remember {
                    listOf(DateFilter.TODAY, DateFilter.WEEK, DateFilter.MONTH, DateFilter.ALL)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(periodFilters) { filter ->
                        FilterChip(
                            selected = filter == dateFilter,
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

            // Expense Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = extras.deductionBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            extras.deductionFg.copy(alpha = 0.25f),
                            RoundedCornerShape(22.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Expenses (${dateFilter.label})",
                                style = MaterialTheme.typography.labelLarge,
                                color = extras.deductionFg.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = FormatUtils.formatNpr(totalAmount),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 28.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = extras.deductionFg
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${filteredExpenses.size} entries" +
                                    (topCategory?.let { " · Top: ${it.displayName}" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.deductionFg.copy(alpha = 0.78f)
                            )
                        }
                        Button(
                            onClick = {
                                editingExpense = null
                                showSheet = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extras.deductionFg,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("quick_add_expense_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
            }

            // Content state
            when (expensesUiState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.LocalGasStation,
                            title = "Could not load expenses",
                            subtitle = expensesUiState.message
                        )
                    }
                }
                is UiState.Success -> {
                    if (filteredExpenses.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.LocalGasStation,
                                title = "No expenses logged",
                                subtitle = "Tap Add to track petrol, oil change, mobile data, parking, or tea so your profit stays accurate."
                            )
                        }
                    } else {
                        items(filteredExpenses, key = { it.id.ifBlank { "${it.effectiveMillis}_${it.amount}" } }) { exp ->
                            ExpenseItemCard(
                                expense = exp,
                                onEdit = {
                                    editingExpense = exp
                                    showSheet = true
                                },
                                onDelete = { onDeleteExpense(exp.id) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingExpense = null
                showSheet = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_expense")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add expense")
        }
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var category by remember(editingExpense) {
            mutableStateOf(editingExpense?.parsedCategory ?: ExpenseCategory.FUEL)
        }
        var amountText by remember(editingExpense) {
            mutableStateOf(editingExpense?.let { formatAmountInput(it.amount) } ?: "")
        }
        var scope by remember(editingExpense) {
            mutableStateOf(editingExpense?.parsedScope ?: ExpenseAppScope.ALL)
        }
        var note by remember(editingExpense) {
            mutableStateOf(editingExpense?.note ?: "")
        }
        var selectedDateMillis by remember(editingExpense) {
            mutableStateOf(editingExpense?.effectiveMillis?.takeIf { it > 0L } ?: System.currentTimeMillis())
        }

        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (editingExpense == null) "Add Expense" else "Edit Expense",
                    style = MaterialTheme.typography.headlineSmall
                )

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.displayName) },
                            leadingIcon = {
                                Icon(
                                    imageVector = expenseCategoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = RideLedgerViewModel.sanitizeDecimalInput(it) },
                    label = { Text("Amount (NPR)") },
                    prefix = {
                        Text(
                            "NPR ",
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                Text(
                    text = "Linked App",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpenseAppScope.entries.forEach { item ->
                        FilterChip(
                            selected = scope == item,
                            onClick = { scope = item },
                            label = { Text(item.displayName) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                DateSelectorRow(
                    selectedMillis = selectedDateMillis,
                    onDateSelected = { selectedDateMillis = it },
                    testTagPrefix = "expense_date",
                    label = "Expense Date"
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("e.g. Petrol at Kapan pump") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_note_input")
                )

                Button(
                    onClick = {
                        onSaveExpense(
                            editingExpense?.id,
                            category,
                            amountText,
                            scope,
                            note,
                            selectedDateMillis
                        ) { showSheet = false }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_expense_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(if (editingExpense == null) "Save Expense" else "Update Expense")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseItemCard(
    expense: ExpenseRecord,
    onEdit: () -> Unit,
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
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(extras.deductionBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = expenseCategoryIcon(expense.parsedCategory),
                    contentDescription = expense.parsedCategory.displayName,
                    tint = extras.deductionFg,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.parsedCategory.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = buildString {
                        append(expense.parsedScope.displayName)
                        append(" · ")
                        append(FormatUtils.formatDateTime(expense.effectiveMillis))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (expense.note.isNotBlank()) {
                    Text(
                        text = expense.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.cd_edit_item),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_item),
                    tint = extras.deductionFg,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun formatAmountInput(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format("%.2f", value)
