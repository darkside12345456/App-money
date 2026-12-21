package com.despesas.gestor.ui.screens.statement

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.despesas.gestor.data.repository.GestorRepository
import com.despesas.gestor.data.repository.StatementAddition
import com.despesas.gestor.data.statement.Reconciliation
import com.despesas.gestor.data.statement.StatementException
import com.despesas.gestor.data.statement.StatementReader
import com.despesas.gestor.data.statement.StatementReconciler
import com.despesas.gestor.domain.model.BillType
import com.despesas.gestor.domain.model.ExpenseCategory
import com.despesas.gestor.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Escolha do utilizador para um gasto em falta: categoria ou conta fixa. */
data class MissingChoice(
    val selected: Boolean,
    val category: ExpenseCategory,
    val bill: BillType?
)

data class StatementUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val fileName: String? = null,
    val result: Reconciliation? = null,
    val choices: List<MissingChoice> = emptyList(),
    val addedCount: Int? = null
) {
    val selectedCount: Int get() = choices.count { it.selected }
    val selectedTotal: Double
        get() = result?.missing?.indices
            ?.filter { choices.getOrNull(it)?.selected == true }
            ?.sumOf { result.missing[it].movement.absAmount } ?: 0.0
}

class StatementViewModel(
    private val repo: GestorRepository,
    private val app: Application
) : ViewModel() {

    private val _state = MutableStateFlow(StatementUiState())
    val state: StateFlow<StatementUiState> = _state.asStateFlow()

    fun load(uri: Uri, fileName: String?) {
        _state.value = StatementUiState(loading = true, fileName = fileName)
        viewModelScope.launch {
            try {
                val movements = withContext(Dispatchers.IO) {
                    StatementReader.read(app, uri, Dates.zone)
                }
                val result = repo.reconcileStatement(movements)
                _state.value = StatementUiState(
                    fileName = fileName,
                    result = result,
                    choices = result.missing.map {
                        MissingChoice(it.selectedByDefault, it.category, it.bill)
                    }
                )
            } catch (e: StatementException) {
                _state.value = StatementUiState(error = e.message, fileName = fileName)
            } catch (e: Exception) {
                _state.value = StatementUiState(
                    error = "Não consegui ler este ficheiro. Exporta o extrato em CSV ou Excel (.xlsx).",
                    fileName = fileName
                )
            }
        }
    }

    fun toggle(index: Int) = updateChoice(index) { it.copy(selected = !it.selected) }

    fun setCategory(index: Int, category: ExpenseCategory) =
        updateChoice(index) { it.copy(category = category, bill = null, selected = true) }

    fun setBill(index: Int, bill: BillType) =
        updateChoice(index) { it.copy(bill = bill, selected = true) }

    /** Uma transferência que afinal foi um pagamento: passa a contar como gasto. */
    fun markAsPayment(transferIndex: Int) = _state.update { s ->
        val r = s.result ?: return@update s
        val t = r.transfers.getOrNull(transferIndex) ?: return@update s
        val payment = StatementReconciler.asPayment(t)
        s.copy(
            result = r.copy(
                transfers = r.transfers.filterIndexed { i, _ -> i != transferIndex },
                missing = listOf(payment) + r.missing
            ),
            choices = listOf(MissingChoice(true, payment.category, null)) + s.choices
        )
    }

    /** Um gasto em falta que afinal é uma transferência entre contas: deixa de contar. */
    fun markAsTransfer(missingIndex: Int) = _state.update { s ->
        val r = s.result ?: return@update s
        val m = r.missing.getOrNull(missingIndex) ?: return@update s
        s.copy(
            result = r.copy(
                missing = r.missing.filterIndexed { i, _ -> i != missingIndex },
                transfers = (r.transfers + m).sortedByDescending { it.movement.dateMillis }
            ),
            choices = s.choices.filterIndexed { i, _ -> i != missingIndex }
        )
    }

    fun selectAll(selected: Boolean) = _state.update { s ->
        s.copy(choices = s.choices.map { it.copy(selected = selected) })
    }

    private fun updateChoice(index: Int, change: (MissingChoice) -> MissingChoice) = _state.update { s ->
        s.copy(choices = s.choices.mapIndexed { i, c -> if (i == index) change(c) else c })
    }

    /** Adiciona à app os gastos em falta selecionados e volta a comparar. */
    fun addSelected() {
        val s = _state.value
        val result = s.result ?: return
        val additions = result.missing.mapIndexedNotNull { i, m ->
            val choice = s.choices.getOrNull(i) ?: return@mapIndexedNotNull null
            if (!choice.selected) return@mapIndexedNotNull null
            StatementAddition(
                name = m.suggestedName,
                amount = m.movement.absAmount,
                dateMillis = m.movement.dateMillis,
                categoryId = choice.category.id,
                bill = choice.bill
            )
        }
        if (additions.isEmpty()) return
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val added = repo.addStatementExpenses(additions)
            // Volta a comparar: o que foi adicionado passa a "já registado".
            val movements = result.matched.map { it.movement } + result.missing.map { it.movement } +
                result.transfers.map { it.movement } + result.incomes
            val fresh = repo.reconcileStatement(movements)
            // Mantém como transferência o que o utilizador marcou assim.
            val keptTransfers = result.transfers.map { it.movement }.toSet()
            // e como pagamento as transferências que o utilizador mudou mas não adicionou.
            val all = fresh.missing + fresh.transfers
            val updated = fresh.copy(
                missing = all.filter { it.movement !in keptTransfers }
                    .map { if (StatementReconciler.isTransfer(it.movement.description)) StatementReconciler.asPayment(it) else it }
                    .sortedByDescending { it.movement.dateMillis },
                transfers = all.filter { it.movement in keptTransfers }
                    .sortedByDescending { it.movement.dateMillis }
            )
            _state.value = s.copy(
                loading = false,
                result = updated,
                choices = updated.missing.map { MissingChoice(it.selectedByDefault, it.category, it.bill) },
                addedCount = added
            )
        }
    }

    fun consumeAdded() = _state.update { it.copy(addedCount = null) }

    fun reset() { _state.value = StatementUiState() }
}
