package com.despesas.gestor.ui.screens.statement

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.despesas.gestor.data.statement.AppEntry
import com.despesas.gestor.data.statement.MatchedMovement
import com.despesas.gestor.data.statement.MissingMovement
import com.despesas.gestor.domain.model.BillType
import com.despesas.gestor.domain.model.ExpenseCategory
import com.despesas.gestor.ui.app
import com.despesas.gestor.ui.components.AppCard
import com.despesas.gestor.ui.components.HeroCard
import com.despesas.gestor.ui.components.HeroStat
import com.despesas.gestor.ui.components.IconBadge
import com.despesas.gestor.ui.components.PageContainer
import com.despesas.gestor.ui.components.SectionHeader
import com.despesas.gestor.ui.components.ThinProgressBar
import com.despesas.gestor.ui.components.color
import com.despesas.gestor.ui.components.pagePadding
import com.despesas.gestor.ui.screens.fixed.color
import com.despesas.gestor.util.Dates
import com.despesas.gestor.util.Money

private val Ok = Color(0xFF16A37F)
private val Warn = Color(0xFFE58A00)

@Composable
fun StatementScreen(
    onBack: () -> Unit,
    onOpenTransfers: () -> Unit,
    viewModel: StatementViewModel = viewModel(
        factory = viewModelFactory {
            initializer { val a = app(); StatementViewModel(a.container.repository, a) }
        }
    )
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val name = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull()
            viewModel.load(uri, name)
        }
    }
    val openPicker = {
        picker.launch(
            arrayOf(
                "text/*", "text/csv", "text/comma-separated-values",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.ms-excel", "application/octet-stream"
            )
        )
    }

    LaunchedEffect(state.message) {
        state.message?.takeIf { it.isNotBlank() }?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Box {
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
                    Column {
                        Text(
                            "EXTRATO BANCÁRIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text("Verificar extrato", style = MaterialTheme.typography.headlineSmall)
                    }
                }
                Spacer(Modifier.height(8.dp))

                val result = state.result
                when {
                    state.loading && result == null -> Loading()
                    result == null -> Intro(state.error, onPick = openPicker)
                    else -> {
                        Summary(state)
                        Spacer(Modifier.height(18.dp))
                        MissingSection(state, viewModel)
                        if (result.transfers.isNotEmpty()) {
                            TransfersSection(
                                transfers = result.transfers,
                                saved = result.savedTransfers,
                                onPayment = viewModel::markAsPayment,
                                onSaveAll = viewModel::saveTransfers,
                                onOpenTransfers = onOpenTransfers
                            )
                        }
                        if (result.matched.isNotEmpty()) MatchedSection(result.matched)
                        if (result.onlyInApp.isNotEmpty()) OnlyInAppSection(result.onlyInApp)
                        if (result.incomes.isNotEmpty()) IncomesSection(result.incomes.size, result.incomes.sumOf { it.amount })
                        Spacer(Modifier.height(16.dp))
                        OutlinedButton(onClick = openPicker, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Verificar outro extrato")
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(12.dp))
            Text("A ler o extrato e a comparar…", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Intro(error: String?, onPick: () -> Unit) {
    HeroCard {
        Text(
            "O que já registaste e o que falta",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Importa o extrato do teu banco. A app compara cada movimento com as " +
                "faturas, gastos e contas que registaste e mostra-te o que ficou de fora.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.9f)
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onPick,
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Icon(Icons.Outlined.UploadFile, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Escolher ficheiro do extrato")
        }
    }
    if (error != null) {
        Spacer(Modifier.height(14.dp))
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(12.dp))
                Text(error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    SectionHeader("Como tirar o extrato")
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Step(1, "Entra no homebanking (no site, no PC, costuma ter mais opções).")
            Step(2, "Abre a conta ou o cartão e vai a \"Movimentos\".")
            Step(3, "Escolhe o período (ex.: o último mês) e exporta em CSV ou Excel.")
            Step(4, "Toca no botão acima e escolhe o ficheiro descarregado.")
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(
        "🔒 O ficheiro é lido só no teu telemóvel — nada é enviado para a internet.",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun Step(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text("$n", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun Summary(state: StatementUiState) {
    val r = state.result ?: return
    val total = r.expenseCount
    val done = r.matched.size
    HeroCard {
        Text(
            if (r.missing.isEmpty()) "Está tudo registado 🎉" else "Faltam ${r.missing.size} gasto(s)",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White
        )
        state.fileName?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
        }
        Spacer(Modifier.height(14.dp))
        ThinProgressBar(
            fraction = if (total > 0) done.toFloat() / total else 1f,
            color = Color.White,
            track = Color.White.copy(alpha = 0.22f)
        )
        Spacer(Modifier.height(14.dp))
        Row {
            HeroStat("Gastos no extrato", "$total", Modifier.weight(1f))
            HeroStat("Já registados", "$done", Modifier.weight(1f))
            HeroStat("Em falta", Money.format(r.missingTotal), Modifier.weight(1f))
        }
        if (r.transfers.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "↔ ${r.transfers.size} transferência(s) entre contas (${Money.format(r.transfersTotal)}) não contam como gasto",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun MissingSection(state: StatementUiState, vm: StatementViewModel) {
    val r = state.result ?: return
    if (r.missing.isEmpty()) return
    SectionHeader(
        "Em falta na app (${r.missing.size})",
        action = if (state.selectedCount == r.missing.size) "Desmarcar todos" else "Marcar todos",
        onAction = { vm.selectAll(state.selectedCount != r.missing.size) }
    )
    AppCard {
        Column {
            r.missing.forEachIndexed { i, m ->
                val choice = state.choices.getOrNull(i) ?: return@forEachIndexed
                MissingRow(
                    m, choice,
                    onToggle = { vm.toggle(i) },
                    onCategory = { vm.setCategory(i, it) },
                    onBill = { vm.setBill(i, it) },
                    onTransfer = { vm.markAsTransfer(i) }
                )
                if (i < r.missing.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "Levantamentos vêm desmarcados: o dinheiro só é gasto depois.",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = vm::addSelected,
        enabled = state.selectedCount > 0 && !state.loading,
        modifier = Modifier.fillMaxWidth().height(52.dp)
    ) {
        Text(
            if (state.selectedCount > 0)
                "Adicionar ${state.selectedCount} à app · ${Money.format(state.selectedTotal)}"
            else "Seleciona os gastos a adicionar"
        )
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun MissingRow(
    m: MissingMovement,
    choice: MissingChoice,
    onToggle: () -> Unit,
    onCategory: (ExpenseCategory) -> Unit,
    onBill: (BillType) -> Unit,
    onTransfer: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { onToggle() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = choice.selected, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(
                m.suggestedName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                Dates.formatDate(m.movement.dateMillis),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Box {
                val (label, tint) = choice.bill?.let { "Conta fixa · ${it.label}" to it.color() }
                    ?: (choice.category.displayName to choice.category.color())
                Text(
                    "$label  ▾",
                    style = MaterialTheme.typography.labelMedium,
                    color = tint,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(tint.copy(alpha = 0.12f))
                        .clickable { menu = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    ExpenseCategory.entries.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.displayName) },
                            onClick = { onCategory(c); menu = false }
                        )
                    }
                    HorizontalDivider()
                    BillType.entries.forEach { b ->
                        DropdownMenuItem(
                            text = { Text("Conta fixa · ${b.label}") },
                            onClick = { onBill(b); menu = false }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Não é gasto · transferência entre contas") },
                        onClick = { onTransfer(); menu = false }
                    )
                }
            }
        }
        Text(
            Money.format(m.movement.absAmount),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TransfersSection(
    transfers: List<MissingMovement>,
    saved: Set<com.despesas.gestor.data.statement.BankMovement>,
    onPayment: (Int) -> Unit,
    onSaveAll: () -> Unit,
    onOpenTransfers: () -> Unit
) {
    SectionHeader(
        "Transferências entre contas (${transfers.size})",
        action = "Ver guardadas",
        onAction = onOpenTransfers
    )
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Ficam guardadas para saberes o que movimentaste, mas não contam como gasto: " +
                    "esse dinheiro vai aparecer no extrato da outra conta. Se alguma foi um " +
                    "pagamento, toca em \"É pagamento\".",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            transfers.forEachIndexed { i, t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.SwapHoriz, MaterialTheme.colorScheme.secondary, size = 32.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.suggestedName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${Dates.formatDate(t.movement.dateMillis)} · ${Money.format(t.movement.absAmount)}" +
                                if (t.movement in saved) " · ✓ guardada" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onPayment(i) },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) { Text("É pagamento") }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row {
                Text("Total transferido (não conta)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(Money.format(transfers.sumOf { it.movement.absAmount }), style = MaterialTheme.typography.labelLarge)
            }
            val unsaved = transfers.count { it.movement !in saved }
            if (unsaved > 0) {
                Button(onClick = onSaveAll, modifier = Modifier.fillMaxWidth()) {
                    Text("Guardar $unsaved transferência(s)")
                }
            } else {
                Text(
                    "✓ Todas guardadas na app",
                    style = MaterialTheme.typography.labelLarge,
                    color = Ok
                )
            }
        }
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun MatchedSection(matched: List<MatchedMovement>) {
    var expanded by remember { mutableStateOf(false) }
    val shown = if (expanded) matched else matched.take(5)
    SectionHeader(
        "Já registados (${matched.size})",
        action = if (matched.size > 5) (if (expanded) "Ver menos" else "Ver todos") else null,
        onAction = { expanded = !expanded }
    )
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            shown.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Ok, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.entry.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${Dates.formatDate(m.movement.dateMillis)} · no banco: ${m.movement.description}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(Money.format(m.movement.absAmount), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun OnlyInAppSection(entries: List<AppEntry>) {
    SectionHeader("Na app mas não no extrato (${entries.size})")
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Pagos em dinheiro, com outro cartão, ou com um valor diferente do banco?",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            entries.forEach { e ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.Payments, Warn, size = 32.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            Dates.formatDate(e.dateMillis),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(Money.format(e.amount), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun IncomesSection(count: Int, total: Double) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Outlined.AccountBalance, Ok)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Entradas no extrato", style = MaterialTheme.typography.titleSmall)
                Text(
                    "$count movimento(s) a crédito (ordenado, transferências recebidas…)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(Money.format(total), style = MaterialTheme.typography.titleSmall, color = Ok)
        }
    }
}
