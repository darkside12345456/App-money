package com.despesas.gestor.ui.screens.weekly

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.despesas.gestor.data.local.entity.ReceiptEntity
import com.despesas.gestor.domain.model.ExpenseCategory
import com.despesas.gestor.ui.components.AdaptiveColumns
import com.despesas.gestor.ui.components.AppCard
import com.despesas.gestor.ui.components.CategoryAvatar
import com.despesas.gestor.ui.components.EmptyState
import com.despesas.gestor.ui.components.HeroCard
import com.despesas.gestor.ui.components.HeroStat
import com.despesas.gestor.ui.components.PageContainer
import com.despesas.gestor.ui.components.ScreenHeader
import com.despesas.gestor.ui.components.SectionHeader
import com.despesas.gestor.ui.components.WeekBars
import com.despesas.gestor.ui.components.pagePadding
import com.despesas.gestor.ui.repositoryViewModelFactory
import com.despesas.gestor.util.Dates
import com.despesas.gestor.util.Money
import com.despesas.gestor.util.WEEKDAY_SHORT
import com.despesas.gestor.util.Week
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Composable
fun WeeklyScreen(
    onOpenReceipt: (Long) -> Unit,
    viewModel: WeeklyViewModel = viewModel(
        factory = repositoryViewModelFactory { WeeklyViewModel(it) }
    )
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    WeeklyContent(
        state = state,
        onPreviousWeek = viewModel::previousWeek,
        onNextWeek = viewModel::nextWeek,
        onCurrentWeek = viewModel::currentWeek,
        onAddExpense = viewModel::addQuickExpense,
        onOpenReceipt = onOpenReceipt
    )
}

/** Desenho do ecrã da semana (sem ViewModel, para poder ser pré-visualizado). */
@Composable
fun WeeklyContent(
    state: WeeklyUiState,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onCurrentWeek: () -> Unit,
    onAddExpense: (String, Double, String, LocalDate) -> Unit,
    onOpenReceipt: (Long) -> Unit
) {
    var selectedDay by rememberSaveable { mutableStateOf<Int?>(null) }
    var showAdd by remember { mutableStateOf(false) }

    PageContainer {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = pagePadding())
        ) {
            ScreenHeader(
                title = "A tua semana",
                subtitle = "Despesas semanais",
                trailing = {
                    FilledTonalButton(onClick = { showAdd = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Gasto")
                    }
                }
            )
            WeekSelector(
                week = state.week,
                isCurrent = state.isCurrentWeek,
                onPrevious = { selectedDay = null; onPreviousWeek() },
                onNext = { selectedDay = null; onNextWeek() },
                onCurrent = { selectedDay = null; onCurrentWeek() }
            )
            Spacer(Modifier.height(12.dp))

            AdaptiveColumns(
                left = {
                    WeekHero(state)
                    Spacer(Modifier.height(16.dp))
                    AppCard {
                        Column {
                            Text("Por dia", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Toca num dia para ver só esses gastos",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            WeekBars(
                                totals = state.dailyTotals,
                                labels = WEEKDAY_SHORT,
                                todayIndex = state.todayIndex,
                                selectedIndex = selectedDay,
                                onSelect = { i -> selectedDay = if (selectedDay == i) null else i }
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                },
                right = {
                    ExpenseList(
                        state = state,
                        selectedDay = selectedDay,
                        onClearDay = { selectedDay = null },
                        onOpenReceipt = onOpenReceipt
                    )
                    Spacer(Modifier.height(24.dp))
                }
            )
        }
    }

    if (showAdd) {
        QuickExpenseDialog(
            week = state.week,
            defaultDay = selectedDay ?: state.todayIndex ?: 0,
            onDismiss = { showAdd = false },
            onConfirm = { desc, amount, category, day ->
                onAddExpense(desc, amount, category.id, day)
                showAdd = false
            }
        )
    }
}

@Composable
private fun WeekSelector(
    week: Week,
    isCurrent: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCurrent: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Semana anterior")
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(week.label, style = MaterialTheme.typography.titleMedium)
            Text(
                if (isCurrent) "Esta semana" else "Voltar a esta semana",
                style = MaterialTheme.typography.labelMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary,
                modifier = if (isCurrent) Modifier else Modifier.clickable { onCurrent() }
            )
        }
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Semana seguinte")
        }
    }
}

@Composable
private fun WeekHero(state: WeeklyUiState) {
    HeroCard {
        Text(
            "Gasto nesta semana",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            Money.format(state.total),
            style = MaterialTheme.typography.displaySmall,
            color = Color.White
        )
        Spacer(Modifier.height(10.dp))
        val change = state.changeVsPrevious
        if (change != null) {
            val up = change > 0
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (up) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = null,
                    tint = if (up) Color(0xFFFFB8A3) else Color(0xFFA8F0D2),
                    modifier = Modifier.width(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${abs(change).toInt()}% ${if (up) "acima" else "abaixo"} da semana anterior",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(16.dp))
        } else {
            Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.fillMaxWidth()) {
            HeroStat("Média por dia", Money.format(state.dailyAverage), Modifier.weight(1f))
            HeroStat("Semana anterior", Money.format(state.previousTotal), Modifier.weight(1f))
            HeroStat("Gastos", state.receipts.size.toString(), Modifier.weight(0.6f))
        }
    }
}

@Composable
private fun ExpenseList(
    state: WeeklyUiState,
    selectedDay: Int?,
    onClearDay: () -> Unit,
    onOpenReceipt: (Long) -> Unit
) {
    val dayFormat = remember { DateTimeFormatter.ofPattern("EEEE, d MMM", Locale("pt", "PT")) }
    val visible = state.receipts.filter { r ->
        selectedDay == null || Dates.toLocalDate(r.dateMillis) == state.week.days[selectedDay]
    }

    SectionHeader(
        title = if (selectedDay == null) "Gastos da semana"
        else "Gastos de ${WEEKDAY_SHORT[selectedDay].lowercase()}",
        action = if (selectedDay != null) "Ver todos" else null,
        onAction = onClearDay
    )

    if (visible.isEmpty()) {
        AppCard {
            EmptyState(
                title = "Sem gastos aqui",
                subtitle = "Tira foto a uma fatura ou carrega em \"+ Gasto\" para registar um gasto rápido.",
                icon = Icons.Outlined.CalendarMonth
            )
        }
        return
    }

    val byDay = visible.groupBy { Dates.toLocalDate(it.dateMillis) }.toSortedMap(compareByDescending { it })
    byDay.forEach { (day, list) ->
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                dayFormat.format(day).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                Money.format(list.sumOf { it.total }),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AppCard {
            Column {
                list.forEachIndexed { index, r ->
                    ExpenseRow(r, onClick = { onOpenReceipt(r.id) })
                    if (index < list.lastIndex) Spacer(Modifier.height(4.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ExpenseRow(receipt: ReceiptEntity, onClick: () -> Unit) {
    val category = ExpenseCategory.fromId(receipt.categoryId)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryAvatar(category, size = 40)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                receipt.merchant,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                category.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            Money.format(receipt.total),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickExpenseDialog(
    week: Week,
    defaultDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, ExpenseCategory, LocalDate) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.RESTAURACAO) }
    var dayIndex by remember { mutableStateOf(defaultDay.coerceIn(0, 6)) }
    val value = amount.replace(',', '.').toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gasto rápido") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text("Valor (€)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição (ex.: café, táxi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Categoria", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpenseCategory.entries.forEach { c ->
                        FilterChip(
                            selected = c == category,
                            onClick = { category = c },
                            label = { Text(c.displayName) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Dia", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEKDAY_SHORT.forEachIndexed { i, d ->
                        FilterChip(
                            selected = i == dayIndex,
                            onClick = { dayIndex = i },
                            label = { Text(d) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = value > 0.0,
                onClick = { onConfirm(description, value, category, week.days[dayIndex]) }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
