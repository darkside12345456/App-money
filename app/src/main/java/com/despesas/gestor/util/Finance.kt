package com.despesas.gestor.util

/** Classificação da taxa de esforço (peso das contas fixas no rendimento). */
enum class EffortLevel(val label: String, val advice: String) {
    HEALTHY("Saudável", "As contas fixas têm um peso confortável no rendimento."),
    ATTENTION("Atenção", "As contas fixas já pesam bastante. Evita novos compromissos."),
    HIGH("Elevada", "Mais de metade do rendimento vai para contas fixas.")
}

object Finance {

    /** Taxa de esforço: contas fixas / rendimento (0.0–1.0+), ou null sem rendimento. */
    fun effortRate(fixedTotal: Double, income: Double): Double? =
        if (income > 0) fixedTotal / income else null

    /** Até 35% saudável, até 50% atenção, acima disso elevada (referência do Banco de Portugal). */
    fun effortLevel(rate: Double): EffortLevel = when {
        rate <= 0.35 -> EffortLevel.HEALTHY
        rate <= 0.50 -> EffortLevel.ATTENTION
        else -> EffortLevel.HIGH
    }

    /**
     * Previsão do total gasto no fim do mês: as contas fixas contam por
     * inteiro e os gastos do dia-a-dia projetam-se ao ritmo atual.
     */
    fun projectedMonthSpend(
        variableSpent: Double,
        fixedTotal: Double,
        dayOfMonth: Int,
        daysInMonth: Int
    ): Double {
        val day = dayOfMonth.coerceIn(1, daysInMonth)
        return fixedTotal + variableSpent / day * daysInMonth
    }

    /**
     * Poupança média por mês a partir de meses já fechados (rendimento − gasto).
     * Ignora meses sem qualquer gasto registado.
     */
    fun averageMonthlySavings(months: List<Pair<Double, Double>>): Double? {
        val valid = months.filter { (income, spent) -> income > 0 && spent > 0 }
        if (valid.isEmpty()) return null
        return valid.sumOf { (income, spent) -> income - spent } / valid.size
    }
}
