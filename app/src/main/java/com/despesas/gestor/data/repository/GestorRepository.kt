package com.despesas.gestor.data.repository

import android.content.Context
import android.net.Uri
import com.despesas.gestor.data.backup.BackupCodec
import com.despesas.gestor.data.backup.BackupData
import com.despesas.gestor.data.backup.BudgetDto
import com.despesas.gestor.data.backup.FixedDto
import com.despesas.gestor.data.backup.IncomeDto
import com.despesas.gestor.data.backup.ReceiptDto
import com.despesas.gestor.data.backup.ReceiptItemDto
import com.despesas.gestor.data.backup.ShoppingItemDto
import com.despesas.gestor.data.backup.ShoppingListDto
import com.despesas.gestor.data.local.AppDatabase
import com.despesas.gestor.data.local.dao.CategoryTotal
import com.despesas.gestor.data.local.dao.MonthTotal
import com.despesas.gestor.data.local.dao.ReceiptWithItems
import com.despesas.gestor.data.local.entity.BudgetEntity
import com.despesas.gestor.data.local.entity.FixedExpenseEntity
import com.despesas.gestor.data.local.entity.IncomeSourceEntity
import com.despesas.gestor.data.local.entity.SavingsGoalEntity
import com.despesas.gestor.data.backup.GoalDto
import com.despesas.gestor.data.backup.TransferDto
import com.despesas.gestor.data.local.entity.TransferEntity
import com.despesas.gestor.data.statement.BankMovement
import com.despesas.gestor.data.statement.Reconciliation
import com.despesas.gestor.data.statement.StatementReconciler
import com.despesas.gestor.util.notifications.BudgetAlerts
import kotlinx.coroutines.flow.map
import com.despesas.gestor.data.local.entity.ReceiptEntity
import com.despesas.gestor.data.local.entity.ReceiptItemEntity
import com.despesas.gestor.data.local.entity.ShoppingItemEntity
import com.despesas.gestor.data.local.entity.ShoppingListEntity
import com.despesas.gestor.data.ocr.OcrService
import com.despesas.gestor.data.ocr.ParsedReceipt
import com.despesas.gestor.util.Dates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.YearMonth

/** Um gasto do extrato a acrescentar à app. */
data class StatementAddition(
    val name: String,
    val amount: Double,
    val dateMillis: Long,
    val categoryId: String,
    val bill: com.despesas.gestor.domain.model.BillType?
)

/**
 * Ponto único de acesso a dados: base de dados local (Room) + OCR.
 * Os ViewModels dependem apenas desta classe.
 */
class GestorRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val ocr: OcrService,
    private val aiReader: com.despesas.gestor.data.ai.GeminiReceiptReader? = null
) {
    private val incomeDao = db.incomeDao()
    private val receiptDao = db.receiptDao()
    private val fixedDao = db.fixedExpenseDao()
    private val shoppingDao = db.shoppingDao()
    private val budgetDao = db.budgetDao()
    private val goalDao = db.goalDao()
    private val transferDao = db.transferDao()
    private val budgetAlerts = BudgetAlerts(context)

    // Emite sempre que o utilizador altera dados (não em importações remotas),
    // para a sincronização de casal saber quando enviar para a nuvem.
    private val _dataChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val dataChanged: SharedFlow<Unit> = _dataChanged.asSharedFlow()
    private fun notifyChanged() { _dataChanged.tryEmit(Unit) }

    // --- Mês selecionado (partilhado entre ecrãs) ------------------------------
    private val _selectedMonth = MutableStateFlow(Dates.currentMonthKey())
    val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

    fun showMonth(monthKey: String) { _selectedMonth.value = monthKey }

    fun shiftMonth(delta: Long) {
        _selectedMonth.value = YearMonth.parse(_selectedMonth.value).plusMonths(delta).toString()
    }

    fun goToCurrentMonth() { _selectedMonth.value = Dates.currentMonthKey() }

    // --- Rendimento ------------------------------------------------------------

    /**
     * Fontes de rendimento do mês (ou do mês anterior mais recente que as
     * tenha — o ordenado repete-se automaticamente até ser alterado).
     */
    fun observeIncomeSources(monthKey: String): Flow<List<IncomeSourceEntity>> =
        incomeDao.observeEffective(monthKey)

    /** Rendimento total do mês: a soma de todas as fontes. */
    fun observeEffectiveIncome(monthKey: String): Flow<Double> =
        incomeDao.observeEffective(monthKey).map { list -> list.sumOf { it.amount } }

    /** Substitui as fontes de rendimento do mês (nome + valor). */
    suspend fun setIncomeSources(monthKey: String, sources: List<Pair<String, Double>>) {
        incomeDao.replaceMonth(
            monthKey,
            sources.filter { it.second > 0 }.map { (name, amount) ->
                IncomeSourceEntity(monthKey = monthKey, name = name.ifBlank { "Rendimento" }, amount = amount)
            }
        )
        notifyChanged()
    }

    // --- Objetivos de poupança -------------------------------------------------
    fun observeGoals(): Flow<List<SavingsGoalEntity>> = goalDao.observeAll()

    suspend fun saveGoal(goal: SavingsGoalEntity) {
        if (goal.id == 0L) goalDao.insert(goal) else goalDao.update(goal)
        notifyChanged()
    }

    /** Junta (ou retira, se negativo) dinheiro a um objetivo. */
    suspend fun addToGoal(goal: SavingsGoalEntity, amount: Double) {
        goalDao.update(goal.copy(saved = (goal.saved + amount).coerceAtLeast(0.0)))
        notifyChanged()
    }

    suspend fun deleteGoal(goal: SavingsGoalEntity) {
        goalDao.delete(goal)
        notifyChanged()
    }

    // --- Alertas de orçamento --------------------------------------------------

    /** Avisa (notificação) quando uma categoria ou o mês passam 80% / 100%. */
    private suspend fun checkBudgets(monthKey: String, categoryId: String) {
        runCatching {
            val budget = budgetDao.get(categoryId)?.amount ?: 0.0
            val categorySpent = receiptDao.categoryTotal(monthKey, categoryId)
            val income = incomeDao.effectiveTotal(monthKey)
            val monthSpent = receiptDao.monthTotal(monthKey) + fixedDao.monthTotal(monthKey)
            budgetAlerts.check(monthKey, categoryId, categorySpent, budget, monthSpent, income)
        }
    }

    // --- Extrato bancário ------------------------------------------------------

    /**
     * Compara os movimentos do extrato com o que já está registado na app
     * (faturas, gastos rápidos e contas fixas) e diz o que falta.
     */
    suspend fun reconcileStatement(movements: List<BankMovement>): Reconciliation {
        if (movements.isEmpty()) return StatementReconciler.reconcile(movements, emptyList(), emptyList())
        val day = 24L * 60 * 60 * 1000
        val from = movements.minOf { it.dateMillis } - 7 * day
        val to = movements.maxOf { it.dateMillis } + 8 * day
        return StatementReconciler.reconcile(
            movements,
            receiptDao.getBetween(from, to),
            fixedDao.getBetween(from, to),
            transferDao.getBetween(from, to)
        )
    }

    /**
     * Adiciona os gastos do extrato que faltavam: como conta fixa (já paga)
     * quando é uma conta da casa, ou como gasto rápido na categoria escolhida.
     */
    suspend fun addStatementExpenses(items: List<StatementAddition>): Int {
        for (item in items) {
            if (item.bill != null) {
                addFixedExpense(
                    name = item.bill.label,
                    provider = item.name,
                    amount = item.amount,
                    dateMillis = item.dateMillis,
                    paid = true,
                    recurring = false
                )
            } else {
                addQuickExpense(item.name, item.amount, item.categoryId, item.dateMillis)
            }
        }
        return items.size
    }

    // --- Transferências entre contas (não contam como gasto) -------------------
    fun observeTransfers(monthKey: String): Flow<List<TransferEntity>> = transferDao.observeMonth(monthKey)
    fun observeTransfersTotal(monthKey: String): Flow<Double> = transferDao.observeMonthTotal(monthKey)

    suspend fun addTransfer(description: String, amount: Double, dateMillis: Long) {
        transferDao.insert(
            TransferEntity(
                description = description.ifBlank { "Transferência" },
                amount = amount,
                dateMillis = dateMillis,
                monthKey = Dates.monthKey(dateMillis)
            )
        )
        notifyChanged()
    }

    suspend fun deleteTransfer(transfer: TransferEntity) {
        transferDao.delete(transfer)
        notifyChanged()
    }

    /** Apaga a transferência guardada correspondente a um movimento do extrato. */
    suspend fun removeStoredTransfer(movement: BankMovement) {
        val day = 24L * 60 * 60 * 1000
        transferDao.deleteMatching(movement.absAmount, movement.dateMillis - day, movement.dateMillis + day)
        notifyChanged()
    }

    /** Guarda as transferências do extrato que ainda não estavam guardadas. */
    suspend fun saveStatementTransfers(items: List<BankMovement>): Int {
        items.forEach {
            addTransfer(
                StatementReconciler.cleanDescription(it.description),
                it.absAmount,
                it.dateMillis
            )
        }
        return items.size
    }

    // --- Faturas / OCR ---------------------------------------------------------

    /**
     * Lê a foto e devolve a fatura já estruturada (sem gravar).
     * Se a leitura por IA estiver ligada e funcionar, usa-a; caso contrário,
     * recorre à leitura local no dispositivo (ML Kit).
     */
    suspend fun scanReceipt(uri: Uri): ParsedReceipt {
        aiReader?.read(uri)?.let { return it }
        val lines = ocr.recognize(uri)
        return com.despesas.gestor.data.ocr.ReceiptParser.parse(lines)
    }

    /** Grava uma fatura (e os seus itens) na base de dados. */
    suspend fun saveReceipt(
        merchant: String,
        categoryId: String,
        total: Double,
        dateMillis: Long,
        items: List<ReceiptItemEntity>,
        imagePath: String?,
        rawText: String?
    ): Long {
        val receipt = ReceiptEntity(
            merchant = merchant,
            categoryId = categoryId,
            total = total,
            dateMillis = dateMillis,
            monthKey = Dates.monthKey(dateMillis),
            imagePath = imagePath,
            rawText = rawText
        )
        val id = receiptDao.insertReceiptWithItems(receipt, items)
        notifyChanged()
        checkBudgets(receipt.monthKey, receipt.categoryId)
        return id
    }

    suspend fun updateReceipt(receipt: ReceiptEntity) {
        receiptDao.updateReceipt(receipt)
        notifyChanged()
    }

    suspend fun deleteReceipt(receipt: ReceiptEntity) {
        receiptDao.deleteReceipt(receipt)
        notifyChanged()
    }

    suspend fun getReceiptWithItems(id: Long): ReceiptWithItems? =
        receiptDao.getReceiptWithItems(id)

    /** Atualiza uma fatura existente e substitui os seus itens. */
    suspend fun updateReceiptWithItems(
        receipt: ReceiptEntity,
        items: List<ReceiptItemEntity>
    ) {
        val fixed = receipt.copy(monthKey = Dates.monthKey(receipt.dateMillis))
        receiptDao.updateReceiptWithItems(fixed, items)
        notifyChanged()
        checkBudgets(fixed.monthKey, fixed.categoryId)
    }

    fun observeCategoryTotals(monthKey: String): Flow<List<CategoryTotal>> =
        receiptDao.observeCategoryTotals(monthKey)

    fun observeReceiptsForCategory(monthKey: String, categoryId: String): Flow<List<ReceiptEntity>> =
        receiptDao.observeReceiptsForCategory(monthKey, categoryId)

    fun observeReceiptWithItems(id: Long): Flow<ReceiptWithItems?> =
        receiptDao.observeReceiptWithItems(id)

    /** Gastos entre duas datas (ex.: a semana atual), mais recentes primeiro. */
    fun observeReceiptsBetween(startMillis: Long, endMillis: Long): Flow<List<ReceiptEntity>> =
        receiptDao.observeReceiptsBetween(startMillis, endMillis)

    /**
     * Regista um gasto rápido (sem fatura/fotografia): descrição, valor,
     * categoria e dia. Fica guardado como uma fatura sem itens.
     */
    suspend fun addQuickExpense(
        description: String,
        amount: Double,
        categoryId: String,
        dateMillis: Long
    ): Long = saveReceipt(
        merchant = description.ifBlank { "Gasto" },
        categoryId = categoryId,
        total = amount,
        dateMillis = dateMillis,
        items = emptyList(),
        imagePath = null,
        rawText = null
    )

    fun observeReceiptsTotal(monthKey: String): Flow<Double> =
        receiptDao.observeMonthTotal(monthKey)

    fun observeRecentMonthTotals(limit: Int = 6): Flow<List<MonthTotal>> =
        receiptDao.observeRecentMonthTotals(limit)

    // --- Despesas fixas --------------------------------------------------------
    fun observeFixedExpenses(monthKey: String): Flow<List<FixedExpenseEntity>> =
        fixedDao.observe(monthKey)

    fun observeFixedTotal(monthKey: String): Flow<Double> = fixedDao.observeMonthTotal(monthKey)

    fun observeRecentFixedMonthTotals(limit: Int = 6): Flow<List<MonthTotal>> =
        fixedDao.observeRecentMonthTotals(limit)

    suspend fun addFixedExpense(
        name: String,
        provider: String?,
        amount: Double,
        dateMillis: Long,
        paid: Boolean,
        recurring: Boolean
    ) {
        fixedDao.insert(
            FixedExpenseEntity(
                name = name,
                provider = provider,
                amount = amount,
                dateMillis = dateMillis,
                monthKey = Dates.monthKey(dateMillis),
                paid = paid,
                recurring = recurring
            )
        )
        notifyChanged()
    }

    suspend fun updateFixedExpense(expense: FixedExpenseEntity) {
        fixedDao.update(expense)
        notifyChanged()
    }

    suspend fun deleteFixedExpense(expense: FixedExpenseEntity) {
        fixedDao.delete(expense)
        notifyChanged()
    }

    /**
     * Copia as contas marcadas como recorrentes do mês anterior mais recente
     * para [monthKey] (por pagar). Devolve quantas foram criadas.
     */
    suspend fun copyRecurringInto(monthKey: String): Int {
        val previous = fixedDao.getRecurringBefore(monthKey)
        if (previous.isEmpty()) return 0
        val monthStart = Dates.startOfDayMillis(YearMonth.parse(monthKey).atDay(1))
        val newOnes = previous.map {
            it.copy(
                id = 0,
                monthKey = monthKey,
                dateMillis = monthStart,
                paid = false
            )
        }
        fixedDao.insertAll(newOnes)
        notifyChanged()
        return newOnes.size
    }

    // --- Orçamentos ------------------------------------------------------------
    fun observeBudgets(): Flow<List<BudgetEntity>> = budgetDao.observeAll()
    suspend fun setBudget(categoryId: String, amount: Double) {
        if (amount <= 0.0) budgetDao.delete(categoryId)
        else budgetDao.upsert(BudgetEntity(categoryId, amount))
        notifyChanged()
    }

    // --- Cópia de segurança ----------------------------------------------------

    /** Serializa toda a base de dados para uma string JSON. */
    suspend fun exportBackup(): String {
        val data = BackupData(
            version = BackupCodec.CURRENT_VERSION,
            exportedAt = System.currentTimeMillis(),
            income = incomeDao.getAll().map { IncomeDto(it.monthKey, it.amount, it.name, it.id) },
            receipts = receiptDao.getAllReceipts().map {
                ReceiptDto(it.id, it.merchant, it.categoryId, it.total, it.dateMillis, it.monthKey, it.imagePath, it.rawText)
            },
            items = receiptDao.getAllItems().map {
                ReceiptItemDto(it.id, it.receiptId, it.name, it.price, it.quantity)
            },
            fixed = fixedDao.getAll().map {
                FixedDto(it.id, it.name, it.provider, it.amount, it.dateMillis, it.monthKey, it.paid, it.recurring)
            },
            budgets = budgetDao.getAll().map { BudgetDto(it.categoryId, it.amount) },
            shoppingLists = shoppingDao.getAllLists().map { ShoppingListDto(it.id, it.name, it.createdAtMillis) },
            shoppingItems = shoppingDao.getAllItems().map { ShoppingItemDto(it.id, it.listId, it.name, it.checked) },
            goals = goalDao.getAll().map {
                GoalDto(it.id, it.name, it.target, it.saved, it.deadlineMillis, it.createdAtMillis)
            },
            transfers = transferDao.getAll().map {
                TransferDto(it.id, it.description, it.amount, it.dateMillis, it.monthKey)
            }
        )
        return BackupCodec.encode(data)
    }

    /** Substitui todos os dados pelos de uma cópia de segurança. */
    suspend fun importBackup(json: String) {
        val data = BackupCodec.decode(json)
        db.clearAllTables()
        incomeDao.insertAll(data.income.map { IncomeSourceEntity(it.id, it.monthKey, it.name, it.amount) })
        transferDao.insertAll(data.transfers.map {
            TransferEntity(it.id, it.description, it.amount, it.dateMillis, it.monthKey)
        })
        goalDao.insertAll(data.goals.map {
            SavingsGoalEntity(it.id, it.name, it.target, it.saved, it.deadlineMillis, it.createdAtMillis)
        })
        receiptDao.insertReceiptsRestore(data.receipts.map {
            ReceiptEntity(it.id, it.merchant, it.categoryId, it.total, it.dateMillis, it.monthKey, it.imagePath, it.rawText)
        })
        receiptDao.insertItemsRestore(data.items.map {
            ReceiptItemEntity(it.id, it.receiptId, it.name, it.price, it.quantity)
        })
        fixedDao.insertAll(data.fixed.map {
            FixedExpenseEntity(it.id, it.name, it.provider, it.amount, it.dateMillis, it.monthKey, it.paid, it.recurring)
        })
        budgetDao.insertAll(data.budgets.map { BudgetEntity(it.categoryId, it.amount) })
        shoppingDao.insertListsRestore(data.shoppingLists.map {
            ShoppingListEntity(it.id, it.name, it.createdAtMillis)
        })
        shoppingDao.insertItemsRestore(data.shoppingItems.map {
            ShoppingItemEntity(it.id, it.listId, it.name, it.checked)
        })
    }

    /** Contas por pagar do mês, para notificações. */
    suspend fun unpaidBills(monthKey: String): List<FixedExpenseEntity> =
        fixedDao.getAll().filter { it.monthKey == monthKey && !it.paid }

    // --- Listas de compras -----------------------------------------------------
    fun observeShoppingLists(): Flow<List<ShoppingListEntity>> = shoppingDao.observeLists()
    fun observeShoppingListSummaries(): Flow<List<com.despesas.gestor.data.local.dao.ShoppingListSummary>> =
        shoppingDao.observeListSummaries()
    fun observeShoppingList(id: Long): Flow<ShoppingListEntity?> = shoppingDao.observeList(id)
    fun observeShoppingItems(listId: Long): Flow<List<ShoppingItemEntity>> =
        shoppingDao.observeItems(listId)
    fun observeItemCount(listId: Long): Flow<Int> = shoppingDao.observeItemCount(listId)
    fun observeCheckedCount(listId: Long): Flow<Int> = shoppingDao.observeCheckedCount(listId)

    suspend fun createShoppingList(name: String): Long {
        val id = shoppingDao.insertList(
            ShoppingListEntity(name = name, createdAtMillis = System.currentTimeMillis())
        )
        notifyChanged()
        return id
    }
    suspend fun deleteShoppingList(list: ShoppingListEntity) {
        shoppingDao.deleteList(list)
        notifyChanged()
    }
    suspend fun addShoppingItem(listId: Long, name: String) {
        shoppingDao.insertItem(ShoppingItemEntity(listId = listId, name = name))
        notifyChanged()
    }
    suspend fun updateShoppingItem(item: ShoppingItemEntity) {
        shoppingDao.updateItem(item)
        notifyChanged()
    }
    suspend fun deleteShoppingItem(item: ShoppingItemEntity) {
        shoppingDao.deleteItem(item)
        notifyChanged()
    }
}
