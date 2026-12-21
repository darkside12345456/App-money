package com.despesas.gestor.ui.screens.fixed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.House
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.despesas.gestor.data.local.entity.FixedExpenseEntity
import com.despesas.gestor.domain.model.BillType
import com.despesas.gestor.ui.components.AppCard
import com.despesas.gestor.ui.components.HeroCard
import com.despesas.gestor.ui.components.HeroStat
import com.despesas.gestor.ui.components.IconBadge
import com.despesas.gestor.ui.components.MonthBar
import com.despesas.gestor.ui.components.PageContainer
import com.despesas.gestor.ui.components.ScreenHeader
import com.despesas.gestor.ui.components.SectionHeader
import com.despesas.gestor.ui.components.ThinProgressBar
import com.despesas.gestor.ui.components.pagePadding
import com.despesas.gestor.ui.repositoryViewModelFactory
import com.despesas.gestor.ui.theme.LocalWideLayout
import com.despesas.gestor.util.Money
import kotlinx.coroutines.launch

/** Ícone de cada conta habitual. */
fun BillType.icon(): ImageVector = when (this) {
    BillType.AGUA -> Icons.Outlined.WaterDrop
    BillType.LUZ -> Icons.Outlined.Bolt
    BillType.GAS -> Icons.Outlined.LocalFireDepartment
    BillType.RENDA -> Icons.Outlined.House
    BillType.INTERNET -> Icons.Outlined.Wifi
    BillType.TELEMOVEL -> Icons.Outlined.Smartphone
    BillType.STREAMING -> Icons.Outlined.LiveTv
}

/** Cor de cada conta habitual. */
fun BillType.color(): Color = when (this) {
    BillType.AGUA -> Color(0xFF2F8FE0)
    BillType.LUZ -> Color(0xFFE5A100)
    BillType.GAS -> Color(0xFFFF7A59)
    BillType.RENDA -> Color(0xFF4F6BED)
    BillType.INTERNET -> Color(0xFF0FB5A6)
    BillType.TELEMOVEL -> Color(0xFF3D7BD9)
    BillType.STREAMING -> Color(0xFFE5484D)
}

/** O que está a ser editado no diálogo. */
private data class BillEdit(val type: BillType?, val existing: FixedExpenseEntity?)

@Composable
fun FixedExpensesScreen(
    viewModel: FixedExpensesViewModel = viewModel(
        factory = repositoryViewModelFactory { FixedExpensesViewModel(it) }
    )
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FixedContent(
        state = state,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onCurrentMonth = viewModel::currentMonth,
        onSaveBill = viewModel::saveBill,
        onTogglePaid = viewModel::togglePaid,
        onDelete = viewModel::delete,
        onCopyRecurring = viewModel::copyRecurring
    )
}

/** Desenho do ecrã das contas (sem ViewModel, para poder ser pré-visualizado). */
@Composable
fun FixedContent(
    state: FixedUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onCurrentMonth: () -> Unit,
    onSaveBill: (FixedExpenseEntity?, String, String?, Double, Boolean, Boolean) -> Unit,
    onTogglePaid: (FixedExpenseEntity) -> Unit,
    onDelete: (FixedExpenseEntity) -> Unit,
    onCopyRecurring: ((Int) -> Unit) -> Unit
) {
    var editing by remember { mutableStateOf<BillEdit?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val columns = if (LocalWideLayout.current) 4 else 2

    Box(Modifier.fillMaxSize()) {
        PageContainer {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = pagePadding())
            ) {
                ScreenHeader(title = "Contas fixas", subtitle = "Contas da casa")
                MonthBar(
                    monthLabel = state.monthLabel,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth,
                    isCurrentMonth = state.isCurrentMonth,
                    onCurrent = onCurrentMonth
                )
                Spacer(Modifier.height(8.dp))
                SummaryHero(state)
                Spacer(Modifier.height(16.dp))

                SectionHeader(
                    title = "As tuas contas",
                    action = "Copiar do mês anterior",
                    onAction = {
                        onCopyRecurring { created ->
                            scope.launch {
                                snackbar.showSnackbar(
                                    if (created > 0) "$created conta(s) copiada(s) do mês anterior"
                                    else "Não há contas recorrentes para copiar"
                                )
                            }
                        }
                    }
                )
                BillType.entries.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { type ->
                            val expense = state.bills[type]
                            BillTile(
                                type = type,
                                expense = expense,
                                modifier = Modifier.weight(1f),
                                onClick = { editing = BillEdit(type, expense) },
                                onTogglePaid = { expense?.let(onTogglePaid) }
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                SectionHeader(
                    title = "Outras contas",
                    action = "+ Adicionar",
                    onAction = { editing = BillEdit(null, null) }
                )
                if (state.otherBills.isEmpty()) {
                    Text(
                        "Seguros, ginásio, condomínio… adiciona aqui qualquer outra conta mensal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                } else {
                    AppCard {
                        Column {
                            state.otherBills.forEach { expense ->
                                OtherBillRow(
                                    expense = expense,
                                    onClick = { editing = BillEdit(null, expense) },
                                    onTogglePaid = { onTogglePaid(expense) }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    editing?.let { edit ->
        BillDialog(
            edit = edit,
            onDismiss = { editing = null },
            onSave = { name, provider, amount, paid, recurring ->
                onSaveBill(edit.existing, name, provider, amount, paid, recurring)
                editing = null
            },
            onDelete = edit.existing?.let { existing ->
                {
                    onDelete(existing)
                    editing = null
                }
            }
        )
    }
}

@Composable
private fun SummaryHero(state: FixedUiState) {
    HeroCard {
        Text(
            "Total das contas do mês",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f)
        )
        Spacer(Modifier.height(4.dp))
        Text(Money.format(state.total), style = MaterialTheme.typography.displaySmall, color = Color.White)
        Spacer(Modifier.height(14.dp))
        val fraction = if (state.total > 0) (state.paidTotal / state.total).toFloat() else 0f
        ThinProgressBar(
            fraction = fraction,
            color = Color.White,
            track = Color.White.copy(alpha = 0.22f)
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            HeroStat("Pagas", "${state.paidCount} de ${state.expenses.size}", Modifier.weight(1f))
            HeroStat("Já pago", Money.format(state.paidTotal), Modifier.weight(1f))
            HeroStat("Por pagar", Money.format(state.total - state.paidTotal), Modifier.weight(1f))
        }
    }
}

@Composable
private fun BillTile(
    type: BillType,
    expense: FixedExpenseEntity?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onTogglePaid: () -> Unit
) {
    val set = expense != null
    Surface(
        modifier = modifier.clip(RoundedCornerShape(22.dp)).clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        color = if (set) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(
            1.dp,
            if (set) type.color().copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(type.icon(), type.color(), size = 40.dp)
                Spacer(Modifier.weight(1f))
                if (expense != null) PaidDot(paid = expense.paid, onClick = onTogglePaid)
            }
            Spacer(Modifier.height(14.dp))
            Text(type.label, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            if (expense != null) {
                Text(
                    Money.format(expense.amount),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    expense.provider ?: if (expense.paid) "Paga" else "Por pagar",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    "+ Definir valor",
                    style = MaterialTheme.typography.labelLarge,
                    color = type.color()
                )
                Text(
                    " ",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

/** Círculo que indica (e alterna) se a conta está paga. */
@Composable
private fun PaidDot(paid: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (paid) MaterialTheme.colorScheme.primary else Color.Transparent)
            .then(
                if (paid) Modifier else Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (paid) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Paga",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun OtherBillRow(
    expense: FixedExpenseEntity,
    onClick: () -> Unit,
    onTogglePaid: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(Icons.Outlined.ReceiptLong, MaterialTheme.colorScheme.secondary, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(expense.name, style = MaterialTheme.typography.titleSmall)
            Text(
                expense.provider ?: if (expense.paid) "Paga" else "Por pagar",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            Money.format(expense.amount),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(12.dp))
        PaidDot(paid = expense.paid, onClick = onTogglePaid)
    }
}

@Composable
private fun BillDialog(
    edit: BillEdit,
    onDismiss: () -> Unit,
    onSave: (String, String?, Double, Boolean, Boolean) -> Unit,
    onDelete: (() -> Unit)?
) {
    val existing = edit.existing
    var name by remember { mutableStateOf(existing?.name ?: edit.type?.label ?: "") }
    var amount by remember {
        mutableStateOf(existing?.amount?.let { String.format("%.2f", it).replace('.', ',') } ?: "")
    }
    var provider by remember { mutableStateOf(existing?.provider ?: "") }
    var paid by remember { mutableStateOf(existing?.paid ?: false) }
    var recurring by remember { mutableStateOf(existing?.recurring ?: true) }
    val value = amount.replace(',', '.').toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = edit.type?.let { type -> { IconBadge(type.icon(), type.color()) } },
        title = { Text(edit.type?.label ?: if (existing != null) "Editar conta" else "Nova conta") },
        text = {
            Column {
                if (edit.type == null) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nome (ex.: Seguro do carro)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text("Valor deste mês (€)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = provider,
                    onValueChange = { provider = it },
                    label = { Text("Fornecedor (opcional, ex.: EDP, MEO)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = paid, onClick = { paid = !paid }, label = { Text("Já paga") })
                    FilterChip(
                        selected = recurring,
                        onClick = { recurring = !recurring },
                        label = { Text("Todos os meses") }
                    )
                }
                if (onDelete != null) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = onDelete) {
                        Text("Remover deste mês", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = value > 0.0 && name.isNotBlank(),
                onClick = { onSave(name.trim(), provider.trim().ifBlank { null }, value, paid, recurring) }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
