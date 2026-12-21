package com.despesas.gestor.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.despesas.gestor.data.local.dao.CategoryTotal
import com.despesas.gestor.data.local.entity.IncomeSourceEntity
import com.despesas.gestor.data.local.entity.SavingsGoalEntity
import com.despesas.gestor.util.EffortLevel
import com.despesas.gestor.util.Finance
import com.despesas.gestor.data.repository.GestorRepository
import com.despesas.gestor.util.Dates
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.despesas.gestor.util.Week
import com.despesas.gestor.util.totalsByWeekday
import java.time.LocalDate

data class HomeUiState(
    val monthKey: String = Dates.currentMonthKey(),
    val income: Double = 0.0,
    val receiptsTotal: Double = 0.0,
    val fixedTotal: Double = 0.0,
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val budgets: Map<String, Double> = emptyMap(),
    val weekTotals: List<Double> = List(7) { 0.0 },
    val billsCount: Int = 0,
    val billsPaid: Int = 0,
    val incomeSources: List<IncomeSourceEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    /** Transferências entre contas do mês (não contam como gasto). */
    val transfersTotal: Double = 0.0
) {
    /** Taxa de esforço: peso das contas fixas no rendimento. */
    val effortRate: Double? get() = Finance.effortRate(fixedTotal, income)
    val effortLevel: EffortLevel? get() = effortRate?.let { Finance.effortLevel(it) }

    /** Quanto deve sobrar no fim do mês, ao ritmo de gastos atual (só no mês corrente). */
    val projectedRemaining: Double?
        get() {
            if (!isCurrentMonth || !hasIncome || receiptsTotal <= 0) return null
            val today = LocalDate.now(Dates.zone)
            if (today.dayOfMonth < 3) return null
            return income - Finance.projectedMonthSpend(
                receiptsTotal, fixedTotal, today.dayOfMonth, today.lengthOfMonth()
            )
        }

    val weekTotal: Double get() = weekTotals.sum()
    val todayIndex: Int get() = LocalDate.now(Dates.zone).dayOfWeek.value - 1
    val spent: Double get() = receiptsTotal + fixedTotal
    val remaining: Double get() = income - spent
    val budgetFraction: Float
        get() = if (income > 0) (spent / income).toFloat() else 0f
    val monthLabel: String get() = Dates.monthLabel(monthKey)
    val hasIncome: Boolean get() = income > 0
    val isCurrentMonth: Boolean get() = monthKey == Dates.currentMonthKey()
}

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val repo: GestorRepository) : ViewModel() {

    private val thisWeek = Week.of(LocalDate.now(Dates.zone))

    /** Gastos desta semana e contas do mês, para os cartões-resumo. */
    private val extras = combine(
        repo.observeGoals(),
        combine(
        repo.observeReceiptsBetween(
            Dates.startOfDayMillis(thisWeek.start),
            Dates.startOfDayMillis(thisWeek.end.plusDays(1))
        ),
        repo.selectedMonth.flatMapLatest { repo.observeFixedExpenses(it) }
    ) { week, bills ->
        Triple(
            totalsByWeekday(thisWeek, week.map { Dates.toLocalDate(it.dateMillis) to it.total }),
            bills.size,
            bills.count { it.paid }
        )
    }
    ) { goals, triple -> goals to triple }

    private val transfersTotal = repo.selectedMonth.flatMapLatest { repo.observeTransfersTotal(it) }

    private val monthState = repo.selectedMonth.flatMapLatest { monthKey ->
        combine(
            repo.observeIncomeSources(monthKey),
            repo.observeReceiptsTotal(monthKey),
            repo.observeFixedTotal(monthKey),
            repo.observeCategoryTotals(monthKey),
            repo.observeBudgets()
        ) { income, receipts, fixed, categories, budgets ->
            HomeUiState(
                monthKey = monthKey,
                income = income.sumOf { it.amount },
                incomeSources = income,
                receiptsTotal = receipts,
                fixedTotal = fixed,
                categoryTotals = categories,
                budgets = budgets.associate { it.categoryId to it.amount }
            )
        }
    }

    val state: StateFlow<HomeUiState> = combine(monthState, extras, transfersTotal) { month, (goals, triple), transfers ->
        val (week, count, paid) = triple
        month.copy(
            weekTotals = week, billsCount = count, billsPaid = paid,
            goals = goals, transfersTotal = transfers
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    fun setIncomeSources(sources: List<Pair<String, Double>>) {
        viewModelScope.launch { repo.setIncomeSources(repo.selectedMonth.value, sources) }
    }

    fun previousMonth() = repo.shiftMonth(-1)
    fun nextMonth() = repo.shiftMonth(1)
    fun currentMonth() = repo.goToCurrentMonth()
}
