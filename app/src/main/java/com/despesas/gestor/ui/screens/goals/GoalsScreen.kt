package com.despesas.gestor.ui.screens.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.despesas.gestor.data.local.entity.SavingsGoalEntity
import com.despesas.gestor.data.repository.GestorRepository
import com.despesas.gestor.ui.components.AppCard
import com.despesas.gestor.ui.components.EmptyState
import com.despesas.gestor.ui.components.HeroCard
import com.despesas.gestor.ui.components.HeroStat
import com.despesas.gestor.ui.components.IconBadge
import com.despesas.gestor.ui.components.PageContainer
import com.despesas.gestor.ui.components.ThinProgressBar
import com.despesas.gestor.ui.components.pagePadding
import com.despesas.gestor.ui.repositoryViewModelFactory
import com.despesas.gestor.ui.theme.LocalWideLayout
import com.despesas.gestor.util.Dates
import com.despesas.gestor.util.Money
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

// --- Lógica ------------------------------------------------------------------

/** Quanto falta juntar por mês para chegar ao objetivo dentro do prazo. */
fun monthlyNeeded(goal: SavingsGoalEntity, today: YearMonth = YearMonth.now(Dates.zone)): Double? {
    val deadline = goal.deadlineMillis ?: return null
    val remaining = goal.target - goal.saved
    if (remaining <= 0) return 0.0
    val end = YearMonth.from(Dates.toLocalDate(deadline))
    val months = (end.year - today.year) * 12 + (end.monthValue - today.monthValue) + 1
    return remaining / months.coerceAtLeast(1)
}

val SavingsGoalEntity.progress: Float
    get() = if (target > 0) (saved / target).toFloat().coerceIn(0f, 1f) else 0f

private val monthYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale("pt", "PT"))

fun formatDeadline(millis: Long): String = Dates.toLocalDate(millis).format(monthYear)

class GoalsViewModel(private val repo: GestorRepository) : ViewModel() {
    val goals: StateFlow<List<SavingsGoalEntity>> = repo.observeGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(goal: SavingsGoalEntity) = viewModelScope.launch { repo.saveGoal(goal) }
    fun add(goal: SavingsGoalEntity, amount: Double) = viewModelScope.launch { repo.addToGoal(goal, amount) }
    fun delete(goal: SavingsGoalEntity) = viewModelScope.launch { repo.deleteGoal(goal) }
}

// --- Ecrã ----------------------------------------------------------------------

@Composable
fun GoalsScreen(
    onBack: () -> Unit,
    viewModel: GoalsViewModel = viewModel(factory = repositoryViewModelFactory { GoalsViewModel(it) })
) {
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<SavingsGoalEntity?>(null) }

    PageContainer(maxWidth = 960.dp) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = pagePadding())
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                }
                Column(Modifier.weight(1f)) {
                    Text("POUPANÇA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    Text("Objetivos", style = MaterialTheme.typography.headlineSmall)
                }
                FilledTonalButton(onClick = { creating = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Novo")
                }
            }
            Spacer(Modifier.height(8.dp))

            if (goals.isEmpty()) {
                AppCard {
                    EmptyState(
                        title = "Ainda sem objetivos",
                        subtitle = "Cria um objetivo (férias, carro, fundo de emergência…) e vai juntando dinheiro.",
                        icon = Icons.Outlined.Flag
                    )
                }
            } else {
                val saved = goals.sumOf { it.saved }
                val target = goals.sumOf { it.target }
                HeroCard {
                    Text("Total poupado", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                    Text(Money.format(saved), style = MaterialTheme.typography.displaySmall, color = Color.White)
                    Spacer(Modifier.height(14.dp))
                    ThinProgressBar(
                        fraction = if (target > 0) (saved / target).toFloat() else 0f,
                        color = Color.White,
                        track = Color.White.copy(alpha = 0.22f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Row {
                        HeroStat("Objetivos", "${goals.size}", Modifier.weight(1f))
                        HeroStat("Meta total", Money.format(target), Modifier.weight(1f))
                        HeroStat("Falta", Money.format((target - saved).coerceAtLeast(0.0)), Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(16.dp))
                val columns = if (LocalWideLayout.current) 2 else 1
                goals.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { goal ->
                            Box(Modifier.weight(1f)) {
                                GoalCard(goal, onAdd = { adding = goal }, onEdit = { editing = goal })
                            }
                        }
                        if (row.size < columns) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (creating || editing != null) {
        GoalDialog(
            goal = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { viewModel.save(it); creating = false; editing = null },
            onDelete = editing?.let { g -> { viewModel.delete(g); editing = null } }
        )
    }
    adding?.let { goal ->
        AddMoneyDialog(
            goal = goal,
            onDismiss = { adding = null },
            onConfirm = { viewModel.add(goal, it); adding = null }
        )
    }
}

@Composable
fun GoalCard(goal: SavingsGoalEntity, onAdd: () -> Unit, onEdit: () -> Unit) {
    AppCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.Savings, MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(goal.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        goal.deadlineMillis?.let { "Até ${formatDeadline(it)}" } ?: "Sem prazo",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "${(goal.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(12.dp))
            ThinProgressBar(fraction = goal.progress, color = MaterialTheme.colorScheme.tertiary, height = 10)
            Spacer(Modifier.height(8.dp))
            Text(
                "${Money.format(goal.saved)} de ${Money.format(goal.target)}",
                style = MaterialTheme.typography.bodyMedium
            )
            val needed = monthlyNeeded(goal)
            val remaining = goal.target - goal.saved
            Text(
                when {
                    remaining <= 0 -> "Objetivo atingido! 🎉"
                    needed != null -> "Faltam ${Money.format(remaining)} · junta ${Money.format(needed)}/mês"
                    else -> "Faltam ${Money.format(remaining)}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (remaining <= 0) Color(0xFF16A37F) else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("Juntar dinheiro") }
                OutlinedButton(onClick = onEdit) { Text("Editar") }
            }
        }
    }
}

private fun parseValue(text: String): Double? = text.replace(',', '.').toDoubleOrNull()

private fun decimalFilter(text: String) = text.filter { it.isDigit() || it == ',' || it == '.' }

@Composable
private fun GoalDialog(
    goal: SavingsGoalEntity?,
    onDismiss: () -> Unit,
    onSave: (SavingsGoalEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(goal?.name.orEmpty()) }
    var target by remember { mutableStateOf(goal?.target?.let { Money.plain(it) }.orEmpty()) }
    var saved by remember { mutableStateOf(goal?.saved?.takeIf { it > 0 }?.let { Money.plain(it) }.orEmpty()) }
    var deadline by remember {
        mutableStateOf(goal?.deadlineMillis?.let { YearMonth.from(Dates.toLocalDate(it)) })
    }
    val thisMonth = YearMonth.now(Dates.zone)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (goal == null) "Novo objetivo" else "Editar objetivo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Nome (ex.: Férias)") }, singleLine = true
                )
                OutlinedTextField(
                    value = target, onValueChange = { target = decimalFilter(it) },
                    label = { Text("Quanto queres juntar (€)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = saved, onValueChange = { saved = decimalFilter(it) },
                    label = { Text("Já tens (€)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text("Prazo", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = deadline == null,
                        onClick = { deadline = if (deadline == null) thisMonth.plusMonths(6) else null },
                        label = { Text("Sem prazo") }
                    )
                    Spacer(Modifier.width(8.dp))
                    if (deadline != null) {
                        IconButton(onClick = { deadline = deadline?.minusMonths(1)?.takeIf { it >= thisMonth } ?: thisMonth }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Mês anterior")
                        }
                        Text(
                            deadline!!.atDay(1).format(monthYear),
                            style = MaterialTheme.typography.titleSmall
                        )
                        IconButton(onClick = { deadline = deadline?.plusMonths(1) }) {
                            Icon(Icons.Filled.Add, contentDescription = "Mês seguinte")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && (parseValue(target) ?: 0.0) > 0,
                onClick = {
                    val base = goal ?: SavingsGoalEntity(
                        name = "", target = 0.0, createdAtMillis = System.currentTimeMillis()
                    )
                    onSave(
                        base.copy(
                            name = name.trim(),
                            target = parseValue(target) ?: 0.0,
                            saved = parseValue(saved) ?: 0.0,
                            deadlineMillis = deadline?.let { Dates.startOfDayMillis(it.atEndOfMonth()) }
                        )
                    )
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Apagar", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )
}

@Composable
private fun AddMoneyDialog(
    goal: SavingsGoalEntity,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var value by remember { mutableStateOf("") }
    var withdraw by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(goal.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !withdraw, onClick = { withdraw = false }, label = { Text("Juntar") })
                    FilterChip(selected = withdraw, onClick = { withdraw = true }, label = { Text("Retirar") })
                }
                OutlinedTextField(
                    value = value, onValueChange = { value = decimalFilter(it) },
                    label = { Text("Valor (€)") }, singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text(
                    "Tens ${Money.format(goal.saved)} de ${Money.format(goal.target)}.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = (parseValue(value) ?: 0.0) > 0,
                onClick = {
                    val v = parseValue(value) ?: 0.0
                    onConfirm(if (withdraw) -v else v)
                }
            ) { Text("Confirmar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
