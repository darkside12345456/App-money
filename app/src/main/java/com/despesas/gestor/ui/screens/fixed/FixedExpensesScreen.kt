package com.despesas.gestor.ui.screens.fixed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.despesas.gestor.data.local.entity.FixedExpenseEntity
import com.despesas.gestor.data.repository.GestorRepository
import com.despesas.gestor.domain.model.BillType
import com.despesas.gestor.util.Dates
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class FixedUiState(
    val monthKey: String,
    val expenses: List<FixedExpenseEntity>
) {
    val monthLabel: String get() = Dates.monthLabel(monthKey)
    val isCurrentMonth: Boolean get() = monthKey == Dates.currentMonthKey()

    /** A despesa registada este mês para cada conta habitual (ou null). */
    val bills: Map<BillType, FixedExpenseEntity?>
        get() = BillType.entries.associateWith { type -> expenses.firstOrNull { type.matches(it.name) } }

    /** Contas que não são de nenhum dos tipos habituais. */
    val otherBills: List<FixedExpenseEntity>
        get() = expenses.filter { BillType.of(it.name) == null }

    val total: Double get() = expenses.sumOf { it.amount }
    val paidTotal: Double get() = expenses.filter { it.paid }.sumOf { it.amount }
    val paidCount: Int get() = expenses.count { it.paid }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FixedExpensesViewModel(private val repo: GestorRepository) : ViewModel() {

    val state: StateFlow<FixedUiState> = repo.selectedMonth.flatMapLatest { monthKey ->
        repo.observeFixedExpenses(monthKey).map { FixedUiState(monthKey, it) }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        FixedUiState(Dates.currentMonthKey(), emptyList())
    )

    /**
     * Grava o valor de uma conta: atualiza a do mês se já existir, senão cria
     * uma nova (recorrente por defeito, para poder ser copiada no mês seguinte).
     */
    fun saveBill(
        existing: FixedExpenseEntity?,
        name: String,
        provider: String?,
        amount: Double,
        paid: Boolean,
        recurring: Boolean
    ) {
        viewModelScope.launch {
            if (existing != null) {
                repo.updateFixedExpense(
                    existing.copy(name = name, provider = provider, amount = amount, paid = paid, recurring = recurring)
                )
            } else {
                repo.addFixedExpense(name, provider, amount, dateInSelectedMonth(), paid, recurring)
            }
        }
    }

    fun togglePaid(expense: FixedExpenseEntity) {
        viewModelScope.launch { repo.updateFixedExpense(expense.copy(paid = !expense.paid)) }
    }

    fun delete(expense: FixedExpenseEntity) {
        viewModelScope.launch { repo.deleteFixedExpense(expense) }
    }

    /** Copia contas recorrentes do mês anterior para o mês selecionado. */
    fun copyRecurring(onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val created = repo.copyRecurringInto(repo.selectedMonth.value)
            onResult(created)
        }
    }

    fun previousMonth() = repo.shiftMonth(-1)
    fun nextMonth() = repo.shiftMonth(1)
    fun currentMonth() = repo.goToCurrentMonth()

    /** Hoje, se for o mês selecionado; caso contrário o dia 1 desse mês. */
    private fun dateInSelectedMonth(): Long {
        val month = YearMonth.parse(repo.selectedMonth.value)
        val today = LocalDate.now(Dates.zone)
        val day = if (YearMonth.from(today) == month) today else month.atDay(1)
        return Dates.startOfDayMillis(day)
    }
}
