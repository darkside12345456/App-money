package com.despesas.gestor.ui.screens.transfers

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.despesas.gestor.data.local.entity.TransferEntity
import com.despesas.gestor.data.repository.GestorRepository
import com.despesas.gestor.ui.components.AppCard
import com.despesas.gestor.ui.components.EmptyState
import com.despesas.gestor.ui.components.HeroCard
import com.despesas.gestor.ui.components.HeroStat
import com.despesas.gestor.ui.components.IconBadge
import com.despesas.gestor.ui.components.MonthBar
import com.despesas.gestor.ui.components.PageContainer
import com.despesas.gestor.ui.components.pagePadding
import com.despesas.gestor.ui.repositoryViewModelFactory
import com.despesas.gestor.util.Dates
import com.despesas.gestor.util.Money
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class TransfersUiState(
    val monthKey: String = Dates.currentMonthKey(),
    val transfers: List<TransferEntity> = emptyList()
) {
    val total: Double get() = transfers.sumOf { it.amount }
    val monthLabel: String get() = Dates.monthLabel(monthKey)
    val isCurrentMonth: Boolean get() = monthKey == Dates.currentMonthKey()
}

@OptIn(ExperimentalCoroutinesApi::class)
class TransfersViewModel(private val repo: GestorRepository) : ViewModel() {
    val state: StateFlow<TransfersUiState> = repo.selectedMonth.flatMapLatest { month ->
        repo.observeTransfers(month).map { TransfersUiState(month, it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransfersUiState())

    fun add(description: String, amount: Double, day: Int) = viewModelScope.launch {
        val month = YearMonth.parse(state.value.monthKey)
        val date = month.atDay(day.coerceIn(1, month.lengthOfMonth()))
        repo.addTransfer(description, amount, Dates.startOfDayMillis(date))
    }

    fun delete(t: TransferEntity) = viewModelScope.launch { repo.deleteTransfer(t) }
    fun previousMonth() = repo.shiftMonth(-1)
    fun nextMonth() = repo.shiftMonth(1)
    fun currentMonth() = repo.goToCurrentMonth()
}

@Composable
fun TransfersScreen(
    onBack: () -> Unit,
    viewModel: TransfersViewModel = viewModel(factory = repositoryViewModelFactory { TransfersViewModel(it) })
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<TransferEntity?>(null) }

    PageContainer(maxWidth = 860.dp) {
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
                    Text("ENTRE CONTAS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    Text("Transferências", style = MaterialTheme.typography.headlineSmall)
                }
                FilledTonalButton(onClick = { adding = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Nova")
                }
            }
            MonthBar(
                monthLabel = state.monthLabel,
                onPrevious = viewModel::previousMonth,
                onNext = viewModel::nextMonth,
                isCurrentMonth = state.isCurrentMonth,
                onCurrent = viewModel::currentMonth
            )
            Spacer(Modifier.height(8.dp))

            HeroCard {
                Text("Movimentado entre contas", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                Text(Money.format(state.total), style = MaterialTheme.typography.displaySmall, color = Color.White)
                Spacer(Modifier.height(12.dp))
                Row {
                    HeroStat("Transferências", "${state.transfers.size}", Modifier.weight(1f))
                    HeroStat("Conta como gasto?", "Não", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Fica registado para saberes o que movimentaste. O dinheiro é contado quando for gasto na outra conta.",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            Spacer(Modifier.height(16.dp))

            if (state.transfers.isEmpty()) {
                AppCard {
                    EmptyState(
                        title = "Sem transferências neste mês",
                        subtitle = "Aparecem aqui as que guardares ao verificar o extrato, ou as que adicionares à mão.",
                        icon = Icons.Outlined.SwapHoriz
                    )
                }
            } else {
                AppCard {
                    Column {
                        state.transfers.forEachIndexed { i, t ->
                            Row(
                                Modifier.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconBadge(Icons.Outlined.SwapHoriz, MaterialTheme.colorScheme.secondary, size = 36.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(t.description, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        Dates.formatDate(t.dateMillis),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(Money.format(t.amount), style = MaterialTheme.typography.titleSmall)
                                IconButton(onClick = { deleting = t }) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Apagar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (i < state.transfers.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (adding) {
        AddTransferDialog(
            isCurrentMonth = state.isCurrentMonth,
            onDismiss = { adding = false },
            onConfirm = { d, a, day -> viewModel.add(d, a, day); adding = false }
        )
    }
    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Apagar transferência?") },
            text = { Text("${t.description} · ${Money.format(t.amount)}") },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(t); deleting = null }) {
                    Text("Apagar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun AddTransferDialog(
    isCurrentMonth: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Int) -> Unit
) {
    var description by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var day by remember { mutableStateOf(if (isCurrentMonth) LocalDate.now(Dates.zone).dayOfMonth.toString() else "1") }
    val value = amount.replace(',', '.').toDoubleOrNull() ?: 0.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova transferência") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Para onde (ex.: Conta conjunta)") }, singleLine = true
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text("Valor (€)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = day,
                    onValueChange = { day = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Dia do mês") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = value > 0, onClick = { onConfirm(description.trim(), value, day.toIntOrNull() ?: 1) }) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
