package com.despesas.gestor.ui.screens.home

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapHoriz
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
import androidx.compose.runtime.mutableStateListOf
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
import com.despesas.gestor.ui.screens.goals.progress
import com.despesas.gestor.util.EffortLevel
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
    onOpenGoals: () -> Unit,
    onOpenStatement: () -> Unit,
    onOpenTransfers: () -> Unit,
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
        onOpenGoals = onOpenGoals,
        onOpenStatement = onOpenStatement,
        onOpenTransfers = onOpenTransfers,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onCurrentMonth = viewModel::currentMonth,
        onSetIncomeSources = viewModel::setIncomeSources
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
    onOpenGoals: () -> Unit,
    onOpenStatement: () -> Unit,
    onOpenTransfers: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onCurrentMonth: () -> Unit,
    onSetIncomeSources: (List<Pair<String, Double>>) -> Unit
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
                    GoalsCard(state, onOpenGoals)
                    Spacer(Modifier.height(14.dp))
                    StatementCard(onOpenStatement)
                    Spacer(Modifier.height(14.dp))
                    TransfersCard(state, onOpenTransfers)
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
        IncomeSourcesDialog(
            current = state.incomeSources.map { it.name to it.amount },
            onDismiss = { editingIncome = false },
            onConfirm = {
                onSetIncomeSources(it)
                editingIncome = false
            }
        )
    }
}

@Composable
private fun BalanceHero(state: HomeUiState, onEditIncome: () -> Unit) {
    HeroCard {
        Text(
            "Sobra do rendimento",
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
                HeroStat(
                    if (state.incomeSources.size > 1) "Rendimento · ${state.incomeSources.size}" else "Rendimento",
                    Money.format(state.income)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Editar rendimento",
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
                "Toca em \"Rendimento\" para definires o que entra por mês (podes juntar vários).",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
        state.projectedRemaining?.let { projected ->
            Spacer(Modifier.height(12.dp))
            Text(
                if (projected >= 0) "📈 A este ritmo, no fim do mês sobram ~${Money.format(projected)}"
                else "📉 A este ritmo, no fim do mês faltam ~${Money.format(-projected)}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.9f)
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
                val rate = state.effortRate
                val level = state.effortLevel
                if (rate != null && level != null && state.fixedTotal > 0) {
                    Spacer(Modifier.height(4.dp))
                    EffortPill(rate, level)
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Etiqueta colorida com a taxa de esforço (contas fixas / rendimento). */
@Composable
fun EffortPill(rate: Double, level: EffortLevel) {
    val color = when (level) {
        EffortLevel.HEALTHY -> Color(0xFF16A37F)
        EffortLevel.ATTENTION -> Color(0xFFE58A00)
        EffortLevel.HIGH -> MaterialTheme.colorScheme.error
    }
    Text(
        "Taxa de esforço ${(rate * 100).toInt()}% · ${level.label}",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun GoalsCard(state: HomeUiState, onOpen: () -> Unit) {
    AppCard(Modifier.clip(RoundedCornerShape(22.dp)).clickable { onOpen() }) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.Savings, MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Objetivos de poupança", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (state.goals.isEmpty()) "Cria um objetivo: férias, carro, emergência…"
                        else "${Money.format(state.goals.sumOf { it.saved })} poupados",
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
            state.goals.take(2).forEach { goal ->
                Spacer(Modifier.height(12.dp))
                Row {
                    Text(goal.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Text(
                        "${Money.format(goal.saved)} / ${Money.format(goal.target)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                ThinProgressBar(fraction = goal.progress, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Composable
private fun StatementCard(onOpen: () -> Unit) {
    AppCard(Modifier.clip(RoundedCornerShape(22.dp)).clickable { onOpen() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.AccountBalance, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Verificar extrato", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Importa o extrato do banco e vê o que falta registar",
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
private fun TransfersCard(state: HomeUiState, onOpen: () -> Unit) {
    AppCard(Modifier.clip(RoundedCornerShape(22.dp)).clickable { onOpen() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.SwapHoriz, MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Transferências entre contas", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.transfersTotal > 0) "${Money.format(state.transfersTotal)} movimentados · não contam como gasto"
                    else "Guardadas à parte, sem contar como gasto",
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

/** Editor das fontes de rendimento do mês (ordenados, subsídios, extras…). */
@Composable
fun IncomeSourcesDialog(
    current: List<Pair<String, Double>>,
    onDismiss: () -> Unit,
    onConfirm: (List<Pair<String, Double>>) -> Unit
) {
    val rows = remember {
        mutableStateListOf<Pair<String, String>>().apply {
            if (current.isEmpty()) add("Ordenado" to "")
            else current.forEach { (n, a) -> add(n to Money.plain(a)) }
        }
    }
    val total = rows.sumOf { it.second.replace(',', '.').toDoubleOrNull() ?: 0.0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rendimento do mês") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Junta tudo o que entra por mês: o teu ordenado, o da tua mulher, subsídios, extras…",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                rows.forEachIndexed { i, (name, amount) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { rows[i] = it to amount },
                            label = { Text("Nome") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { v ->
                                rows[i] = name to v.filter { c -> c.isDigit() || c == ',' || c == '.' }
                            },
                            label = { Text("€") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { rows.removeAt(i) }, enabled = rows.size > 1) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Remover")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                TextButton(onClick = { rows.add("" to "") }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Adicionar rendimento")
                }
                Text(
                    "Total: ${Money.format(total)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Repete-se nos meses seguintes até o alterares.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(rows.map { (n, a) -> n.trim() to (a.replace(',', '.').toDoubleOrNull() ?: 0.0) })
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
