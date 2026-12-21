package com.despesas.gestor.ui.screens.weekly

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.despesas.gestor.data.local.entity.ReceiptEntity
import com.despesas.gestor.data.repository.GestorRepository
import com.despesas.gestor.util.Dates
import com.despesas.gestor.util.Week
import com.despesas.gestor.util.totalsByWeekday
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class WeeklyUiState(
    val week: Week = Week.of(LocalDate.now(Dates.zone)),
    val receipts: List<ReceiptEntity> = emptyList(),
    val previousTotal: Double = 0.0
) {
    val total: Double get() = receipts.sumOf { it.total }
    val dailyTotals: List<Double>
        get() = totalsByWeekday(week, receipts.map { Dates.toLocalDate(it.dateMillis) to it.total })

    val isCurrentWeek: Boolean get() = LocalDate.now(Dates.zone) in week

    /** Índice (0 = segunda) do dia de hoje, se estiver nesta semana. */
    val todayIndex: Int?
        get() = LocalDate.now(Dates.zone).takeIf { it in week }?.let { it.dayOfWeek.value - 1 }

    /** Média por dia: até hoje na semana atual, os 7 dias nas outras. */
    val dailyAverage: Double
        get() {
            val days = (todayIndex?.plus(1)) ?: 7
            return if (days > 0) total / days else 0.0
        }

    /** Variação face à semana anterior, em percentagem (null sem base). */
    val changeVsPrevious: Double?
        get() = if (previousTotal > 0.0) (total - previousTotal) / previousTotal * 100 else null
}

@OptIn(ExperimentalCoroutinesApi::class)
class WeeklyViewModel(private val repo: GestorRepository) : ViewModel() {

    private val week = MutableStateFlow(Week.of(LocalDate.now(Dates.zone)))

    val state: StateFlow<WeeklyUiState> = week.flatMapLatest { w ->
        val prev = w.previous()
        combine(
            repo.observeReceiptsBetween(startOf(w.start), startOf(w.end.plusDays(1))),
            repo.observeReceiptsBetween(startOf(prev.start), startOf(prev.end.plusDays(1)))
        ) { current, previous ->
            WeeklyUiState(week = w, receipts = current, previousTotal = previous.sumOf { it.total })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WeeklyUiState())

    fun previousWeek() { week.value = week.value.previous() }
    fun nextWeek() { week.value = week.value.next() }
    fun currentWeek() { week.value = Week.of(LocalDate.now(Dates.zone)) }

    fun addQuickExpense(description: String, amount: Double, categoryId: String, day: LocalDate) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            repo.addQuickExpense(description.trim(), amount, categoryId, startOf(day))
        }
    }

    private fun startOf(date: LocalDate) = Dates.startOfDayMillis(date)
}
