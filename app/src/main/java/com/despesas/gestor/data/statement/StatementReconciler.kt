package com.despesas.gestor.data.statement

import com.despesas.gestor.data.local.entity.FixedExpenseEntity
import com.despesas.gestor.data.local.entity.ReceiptEntity
import com.despesas.gestor.data.local.entity.TransferEntity
import com.despesas.gestor.data.ocr.ReceiptParser
import com.despesas.gestor.domain.model.BillType
import com.despesas.gestor.domain.model.ExpenseCategory
import kotlin.math.abs

/** Algo já registado na app (fatura, gasto rápido ou conta fixa). */
data class AppEntry(
    val key: String,          // "r:12" (fatura) ou "f:3" (conta fixa)
    val label: String,
    val amount: Double,
    val dateMillis: Long,
    val isBill: Boolean
)

/** Um movimento do extrato que já está registado na app. */
data class MatchedMovement(val movement: BankMovement, val entry: AppEntry)

/** Um gasto do extrato que ainda não está na app, com uma sugestão. */
data class MissingMovement(
    val movement: BankMovement,
    val suggestedName: String,
    val category: ExpenseCategory,
    val bill: BillType?,
    /** Levantamentos e transferências vêm desmarcados (não são gastos em si). */
    val selectedByDefault: Boolean
)

data class Reconciliation(
    val matched: List<MatchedMovement>,
    val missing: List<MissingMovement>,
    /** Registado na app, no período do extrato, mas sem movimento (ex.: dinheiro). */
    val onlyInApp: List<AppEntry>,
    val incomes: List<BankMovement>,
    /**
     * Transferências entre contas (ex.: para a conta da mulher, poupança,
     * Revolut). Aparecem, mas não contam como gasto — o dinheiro vai ser
     * gasto (e registado) a partir da outra conta.
     */
    val transfers: List<MissingMovement> = emptyList(),
    /** Transferências do extrato que já estão guardadas na app. */
    val savedTransfers: Set<BankMovement> = emptySet()
) {
    val unsavedTransfers: List<BankMovement>
        get() = transfers.map { it.movement }.filter { it !in savedTransfers }

    val transfersTotal: Double get() = transfers.sumOf { it.movement.absAmount }

    val expenseCount: Int get() = matched.size + missing.size
    val missingTotal: Double get() = missing.sumOf { it.movement.absAmount }
}

/**
 * Compara o extrato com o que foi registado. Um gasto conta como "já
 * registado" quando existe na app algo com o mesmo valor (ao cêntimo) e data
 * próxima: até 4 dias para faturas (o banco lança o movimento 1–3 dias
 * depois) e até 12 dias para contas fixas (que costumam ter a data do início
 * do mês). Cada registo só pode corresponder a um movimento.
 */
object StatementReconciler {

    private const val DAY = 24L * 60 * 60 * 1000
    private const val RECEIPT_WINDOW = 4 * DAY
    private const val BILL_WINDOW = 12 * DAY

    fun reconcile(
        movements: List<BankMovement>,
        receipts: List<ReceiptEntity>,
        bills: List<FixedExpenseEntity>,
        storedTransfers: List<TransferEntity> = emptyList()
    ): Reconciliation {
        val expenses = movements.filter { it.isExpense }
        val entries = receipts.map {
            AppEntry("r:${it.id}", it.merchant, it.total, it.dateMillis, isBill = false)
        } + bills.map {
            AppEntry("f:${it.id}", it.provider?.let { p -> "${it.name} · $p" } ?: it.name, it.amount, it.dateMillis, isBill = true)
        }

        // Todos os pares possíveis, do mais próximo no tempo para o mais longe.
        data class Candidate(val m: Int, val e: Int, val distance: Long)
        val candidates = ArrayList<Candidate>()
        expenses.forEachIndexed { mi, mov ->
            entries.forEachIndexed { ei, entry ->
                if (abs(mov.absAmount - entry.amount) < 0.005) {
                    val distance = abs(mov.dateMillis - entry.dateMillis)
                    val window = if (entry.isBill) BILL_WINDOW else RECEIPT_WINDOW
                    if (distance <= window) candidates += Candidate(mi, ei, distance)
                }
            }
        }
        candidates.sortBy { it.distance }

        val usedMovements = HashSet<Int>()
        val usedEntries = HashSet<Int>()
        val matched = ArrayList<MatchedMovement>()
        for (c in candidates) {
            if (c.m in usedMovements || c.e in usedEntries) continue
            usedMovements += c.m
            usedEntries += c.e
            matched += MatchedMovement(expenses[c.m], entries[c.e])
        }

        val (transfers, missing) = expenses.indices
            .filter { it !in usedMovements }
            .map { suggest(expenses[it]) }
            .partition { isTransfer(it.movement.description) }

        val onlyInApp = if (movements.isEmpty()) emptyList() else {
            val from = movements.minOf { it.dateMillis }
            val to = movements.maxOf { it.dateMillis } + DAY
            entries.indices
                .filter { it !in usedEntries }
                .map { entries[it] }
                .filter { !it.isBill && it.dateMillis in from until to }
        }

        return Reconciliation(
            matched = matched.sortedByDescending { it.movement.dateMillis },
            missing = missing.sortedByDescending { it.movement.dateMillis },
            onlyInApp = onlyInApp.sortedByDescending { it.dateMillis },
            incomes = movements.filter { !it.isExpense }.sortedByDescending { it.dateMillis },
            transfers = transfers.sortedByDescending { it.movement.dateMillis },
            savedTransfers = matchStored(transfers.map { it.movement }, storedTransfers)
        )
    }

    /** Que transferências do extrato já estão guardadas (mesmo valor, até 1 dia de diferença). */
    fun matchStored(movements: List<BankMovement>, stored: List<TransferEntity>): Set<BankMovement> {
        val used = HashSet<Long>()
        val out = HashSet<BankMovement>()
        for (m in movements) {
            val hit = stored.firstOrNull {
                it.id !in used && abs(it.amount - m.absAmount) < 0.005 &&
                    abs(it.dateMillis - m.dateMillis) <= DAY
            } ?: continue
            used += hit.id
            out += m
        }
        return out
    }

    private val NOT_A_PURCHASE = listOf("levantamento", "lev ", "lev.", "amortiz", "atm")

    private val TRANSFER_WORDS = listOf(
        "transf", "trf", "transfer", "poupanca", "entre contas", "para conta",
        "conta poupanca", "revolut", "top-up", "topup", "wise", "moey", "n26"
    )

    /** Verdadeiro se a descrição parece uma transferência (não um gasto). */
    fun isTransfer(description: String): Boolean {
        val n = StatementParser.norm(description)
        return TRANSFER_WORDS.any { word ->
            Regex("""(?<![\p{L}])${Regex.escape(word)}""").containsMatchIn(n)
        }
    }

    /** Transformar uma transferência num pagamento (gasto na categoria Pagamentos). */
    fun asPayment(transfer: MissingMovement): MissingMovement = transfer.copy(
        category = ExpenseCategory.PAGAMENTOS,
        bill = null,
        selectedByDefault = true
    )

    fun suggest(movement: BankMovement): MissingMovement {
        val name = cleanDescription(movement.description)
        val normalized = StatementParser.norm(movement.description)
        val bill = BillType.entries.firstOrNull { type ->
            // Só aliases fortes (nomes de empresas/serviços), para evitar
            // falsos positivos em descrições curtas.
            type.matches(name) && name.split(' ').size <= 4
        }
        return MissingMovement(
            movement = movement,
            suggestedName = name,
            category = ReceiptParser.categorize(movement.description),
            bill = bill,
            selectedByDefault = NOT_A_PURCHASE.none { normalized.contains(it) }
        )
    }

    /**
     * Limpa a descrição do banco: "COMPRA 4567 CONTINENTE LISBOA 12/05" →
     * "Continente Lisboa".
     */
    fun cleanDescription(raw: String): String {
        val noise = setOf(
            "compra", "compras", "pag", "pag.", "pagamento", "pagto", "dd", "tpa", "pos",
            "cartao", "cartão", "card", "debito", "débito", "direto", "directo", "mb",
            "multibanco", "c/c", "ref", "ref.", "ent", "ent.", "con", "contactless", "apple", "pay",
            "payment", "to", "de", "trf", "-", "*"
        )
        val words = raw
            .replace(Regex("[*#]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .filter { w -> w.lowercase() !in noise }
            .filter { w -> w.count { it.isDigit() } < 3 } // números de cartão, datas, referências
        val text = words.joinToString(" ").trim().ifBlank { raw.trim() }
        return text.lowercase().split(' ').joinToString(" ") { w ->
            w.replaceFirstChar { it.titlecase() }
        }
    }
}
