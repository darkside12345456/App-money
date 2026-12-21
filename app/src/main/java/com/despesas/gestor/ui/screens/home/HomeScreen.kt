package com.despesas.gestor.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.despesas.gestor.domain.model.ExpenseCategory
import com.despesas.gestor.ui.components.ActionTile
import com.despesas.gestor.ui.components.AdaptiveColumns
import com.despesas.gestor.ui.components.AppCard
import com.despesas.gestor.ui.components.CategoryAvatar
import com.despesas.gestor.ui.components.HeroCard
import com.despesas.gestor.ui.components.HeroStat
import com.despesas.gestor.ui.components.IconBadge
import com.despesas.gestor.ui.components.MonthBar
import com.despesas.gestor.ui.components.PageContainer
import com.despesas.gestor.ui.components.ScreenHeader
import com.despesas.gestor.ui.components.SectionHeader
import com.despesas.gestor.ui.components.Segment
import com.despesas.gestor.ui.components.StackedCategoryBar
import com.despesas.gestor.ui.components.ThinProgressBar
import com.despesas.gestor.ui.components.WeekBars
import com.despesas.gestor.ui.components.color
import com.despesas.gestor.ui.components.pagePadding
import com.despesas.gestor.ui.repositoryViewModelFactory
import com.despesas.gestor.util.Money
import com.despesas.gestor.util.WEEKDAY_SHORT

@Composable
fun HomeScreen(
    onCapture: () -> Unit,
    onOpenBalance: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenWeek: () -> Unit,
    onOpenBills: () -> Unit,
    viewModel: HomeViewModel = viewModel(
        factory = repositoryViewModelFactory { HomeViewModel(it) }
    )
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        onCapture = onCapture,
        onOpenBalance = onOpenBalance,
        onOpenCategory = onOpenCategory,
        onOpenSettings = onOpenSettings,
        onOpenCategories = onOpenCategories,
        onOpenWeek = onOpenWeek,
        onOpenBills = onOpenBills,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onCurrentMonth = viewModel::currentMonth,
        onSetIncome = viewModel::setIncome
    )
}

/** Desenho do ecrã inicial (sem ViewModel, para poder ser pré-visualizado). */
@Composable
fun HomeContent(
    state: HomeUiState,
    onCapture: () -> Unit,
    onOpenBalance: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenWeek: () -> Unit,
    onOpenBills: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onCurrentMonth: () -> Unit,
    onSetIncome: (Double) -> Unit
) {
    var editingIncome by remember { mutableStateOf(false) }

    PageContainer {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = pagePadding())
        ) {
            ScreenHeader(
                title = "Olá! 👋",
                subtitle = "As tuas despesas",
                trailing = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Definições")
                    }
                }
            )
            MonthBar(
                monthLabel = state.monthLabel,
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
                isCurrentMonth = state.isCurrentMonth,
                onCurrent = onCurrentMonth
            )
            Spacer(Modifier.height(8.dp))

            AdaptiveColumns(
                left = {
                    BalanceHero(state, onEditIncome = { editingIncome = true })
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionTile(Icons.Outlined.PhotoCamera, "Fatura", Modifier.weight(1f), onClick = onCapture)
                        ActionTile(
                            Icons.Outlined.CalendarViewWeek, "Semana", Modifier.weight(1f),
                            accent = MaterialTheme.colorScheme.tertiary, onClick = onOpenWeek
                        )
                        ActionTile(
                            Icons.Outlined.ReceiptLong, "Contas", Modifier.weight(1f),
                            accent = Color(0xFF22A57A), onClick = onOpenBills
                        )
                        ActionTile(
                            Icons.Outlined.BarChart, "Balanço", Modifier.weight(1f),
                            accent = Color(0xFF3D7BD9), onClick = onOpenBalance
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                },
                right = {
                    WeekCard(state, onOpenWeek)
                    Spacer(Modifier.height(14.dp))
                    BillsCard(state, onOpenBills)
                    Spacer(Modifier.height(14.dp))
                }
            )

            SectionHeader(
                title = "Gastos por categoria",
                action = "Ver todas",
                onAction = onOpenCategories
            )
            if (state.categoryTotals.isEmpty()) {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Outlined.Category, MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Ainda sem gastos este mês. Tira foto a uma fatura para começar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                CategoryBreakdown(state, onOpenCategory)
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (editingIncome) {
        IncomeDialog(
            current = state.income,
            onDismiss = { editingIncome = false },
            onConfirm = {
                onSetIncome(it)
                editingIncome = false
            }
        )
    }
}

@Composable
private fun BalanceHero(state: HomeUiState, onEditIncome: () -> Unit) {
    HeroCard {
        Text(
            "Sobra do ordenado",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            Money.format(state.remaining),
            style = MaterialTheme.typography.displaySmall,
            color = Color.White
        )
        Spacer(Modifier.height(16.dp))
        ThinProgressBar(
            fraction = state.budgetFraction,
            color = if (state.budgetFraction > 0.9f) Color(0xFFFFB8A3) else Color.White,
            track = Color.White.copy(alpha = 0.22f)
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onEditIncome() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroStat("Ordenado", Money.format(state.income))
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Editar ordenado",
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(14.dp)
                )
            }
            HeroStat("Gasto", Money.format(state.spent), Modifier.weight(1f))
            HeroStat(
                "Usado",
                if (state.hasIncome) "${(state.budgetFraction * 100).toInt()}%" else "—",
                Modifier.weight(0.6f)
            )
        }
        if (!state.hasIncome) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Toca em \"Ordenado\" para definires o teu rendimento mensal.",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun WeekCard(state: HomeUiState, onOpen: () -> Unit) {
    AppCard(Modifier.clip(RoundedCornerShape(22.dp)).clickable { onOpen() }) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Esta semana", style = MaterialTheme.typography.titleMedium)
                    Text(
                        Money.format(state.weekTotal),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            WeekBars(
                totals = state.weekTotals,
                labels = WEEKDAY_SHORT.map { it.take(1) },
                todayIndex = state.todayIndex,
                barAreaHeight = 56,
                showValues = false
            )
        }
    }
}

@Composable
private fun BillsCard(state: HomeUiState, onOpen: () -> Unit) {
    AppCard(Modifier.clip(RoundedCornerShape(22.dp)).clickable { onOpen() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.ReceiptLong, Color(0xFF22A57A))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Contas fixas", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.billsCount == 0) "Regista luz, água, renda, internet…"
                    else "${state.billsPaid} de ${state.billsCount} pagas · ${Money.format(state.fixedTotal)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryBreakdown(state: HomeUiState, onOpenCategory: (String) -> Unit) {
    AppCard {
        Column {
            val segments = state.categoryTotals.map {
                val cat = ExpenseCategory.fromId(it.categoryId)
                Segment(cat.displayName, it.total, cat.color())
            }
            StackedCategoryBar(segments)
            Spacer(Modifier.height(12.dp))
            state.categoryTotals.forEach { ct ->
                val cat = ExpenseCategory.fromId(ct.categoryId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenCategory(cat.id) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryAvatar(cat, size = 38)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cat.displayName, style = MaterialTheme.typography.titleSmall)
                        val budget = state.budgets[ct.categoryId]
                        if (budget != null && budget > 0) {
                            val pct = (ct.total / budget * 100).toInt()
                            val over = ct.total > budget
                            Text(
                                if (over) "⚠ $pct% do orçamento" else "$pct% do orçamento",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (over) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                "${ct.receiptCount} fatura(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        Money.format(ct.total),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun IncomeDialog(
    current: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var text by remember {
        mutableStateOf(if (current > 0) current.toString().replace('.', ',') else "")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rendimento mensal") },
        text = {
            Column {
                Text(
                    "Introduz o teu ordenado. É usado como base do orçamento do mês.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text("Valor (€)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = text.replace(',', '.').toDoubleOrNull() ?: 0.0
                onConfirm(value)
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
