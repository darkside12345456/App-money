package com.despesas.gestor.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Uma semana de segunda a domingo. */
data class Week(val start: LocalDate) {
    val end: LocalDate get() = start.plusDays(6)
    val days: List<LocalDate> get() = (0..6).map { start.plusDays(it.toLong()) }

    fun previous() = Week(start.minusWeeks(1))
    fun next() = Week(start.plusWeeks(1))

    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

    /** Ex.: "15 – 21 dez" ou "29 dez – 4 jan". */
    val label: String
        get() {
            val pt = Locale("pt", "PT")
            val dm = DateTimeFormatter.ofPattern("d MMM", pt)
            val d = DateTimeFormatter.ofPattern("d", pt)
            return if (start.month == end.month) "${d.format(start)} – ${dm.format(end)}"
            else "${dm.format(start)} – ${dm.format(end)}"
        }

    companion object {
        fun of(date: LocalDate): Week =
            Week(date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
    }
}

/** Iniciais dos dias em português, de segunda a domingo. */
val WEEKDAY_SHORT = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

/**
 * Soma os valores por dia da semana (índice 0 = segunda). Função pura usada
 * pelo gráfico semanal.
 */
fun totalsByWeekday(week: Week, entries: List<Pair<LocalDate, Double>>): List<Double> {
    val totals = DoubleArray(7)
    for ((date, value) in entries) {
        if (date in week) totals[date.dayOfWeek.value - 1] += value
    }
    return totals.toList()
}
