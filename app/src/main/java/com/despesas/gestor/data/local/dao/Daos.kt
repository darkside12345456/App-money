package com.despesas.gestor.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.despesas.gestor.data.local.entity.BudgetEntity
import com.despesas.gestor.data.local.entity.FixedExpenseEntity
import com.despesas.gestor.data.local.entity.IncomeSourceEntity
import com.despesas.gestor.data.local.entity.SavingsGoalEntity
import com.despesas.gestor.data.local.entity.TransferEntity
import com.despesas.gestor.data.local.entity.ReceiptEntity
import com.despesas.gestor.data.local.entity.ReceiptItemEntity
import com.despesas.gestor.data.local.entity.ShoppingItemEntity
import com.despesas.gestor.data.local.entity.ShoppingListEntity
import kotlinx.coroutines.flow.Flow

/** Total gasto agrupado por categoria (resultado de agregação). */
data class CategoryTotal(
    val categoryId: String,
    val total: Double,
    val receiptCount: Int
)

/** Total gasto num dado mês (para comparação entre meses). */
data class MonthTotal(
    val monthKey: String,
    val total: Double
)

/** Uma lista de compras com contagem de itens (total e marcados). */
data class ShoppingListSummary(
    val id: Long,
    val name: String,
    val createdAtMillis: Long,
    val itemCount: Int,
    val checkedCount: Int
)

/** Uma fatura com todos os seus itens. */
data class ReceiptWithItems(
    @Embedded val receipt: ReceiptEntity,
    @Relation(parentColumn = "id", entityColumn = "receiptId")
    val items: List<ReceiptItemEntity>
)

@Dao
interface IncomeDao {
    /**
     * As fontes de rendimento do mês, ou as do mês mais recente antes dele que
     * tenha fontes (carry-over: o ordenado repete-se até ser alterado).
     */
    @Query(
        """
        SELECT * FROM income_sources
        WHERE monthKey = (SELECT MAX(monthKey) FROM income_sources WHERE monthKey <= :monthKey)
        ORDER BY id
        """
    )
    fun observeEffective(monthKey: String): Flow<List<IncomeSourceEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(amount), 0) FROM income_sources
        WHERE monthKey = (SELECT MAX(monthKey) FROM income_sources WHERE monthKey <= :monthKey)
        """
    )
    suspend fun effectiveTotal(monthKey: String): Double

    @Query("DELETE FROM income_sources WHERE monthKey = :monthKey")
    suspend fun deleteMonth(monthKey: String)

    @Insert
    suspend fun insert(items: List<IncomeSourceEntity>)

    /** Substitui todas as fontes de rendimento de um mês. */
    @Transaction
    suspend fun replaceMonth(monthKey: String, items: List<IncomeSourceEntity>) {
        deleteMonth(monthKey)
        insert(items.map { it.copy(id = 0, monthKey = monthKey) })
    }

    // Backup
    @Query("SELECT * FROM income_sources")
    suspend fun getAll(): List<IncomeSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<IncomeSourceEntity>)
}

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfers WHERE monthKey = :monthKey ORDER BY dateMillis DESC, id DESC")
    fun observeMonth(monthKey: String): Flow<List<TransferEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transfers WHERE monthKey = :monthKey")
    fun observeMonthTotal(monthKey: String): Flow<Double>

    @Query("SELECT * FROM transfers WHERE dateMillis >= :startMillis AND dateMillis < :endMillis")
    suspend fun getBetween(startMillis: Long, endMillis: Long): List<TransferEntity>

    @Insert
    suspend fun insert(transfer: TransferEntity): Long

    @Delete
    suspend fun delete(transfer: TransferEntity)

    @Query(
        """
        DELETE FROM transfers WHERE id = (
            SELECT id FROM transfers
            WHERE ABS(amount - :amount) < 0.005 AND dateMillis BETWEEN :fromMillis AND :toMillis
            LIMIT 1
        )
        """
    )
    suspend fun deleteMatching(amount: Double, fromMillis: Long, toMillis: Long)

    @Query("SELECT * FROM transfers")
    suspend fun getAll(): List<TransferEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TransferEntity>)
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY createdAtMillis")
    fun observeAll(): Flow<List<SavingsGoalEntity>>

    @Insert
    suspend fun insert(goal: SavingsGoalEntity): Long

    @Update
    suspend fun update(goal: SavingsGoalEntity)

    @Delete
    suspend fun delete(goal: SavingsGoalEntity)

    @Query("SELECT * FROM savings_goals")
    suspend fun getAll(): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SavingsGoalEntity>)
}

@Dao
interface ReceiptDao {
    @Insert
    suspend fun insertReceipt(receipt: ReceiptEntity): Long

    @Insert
    suspend fun insertItems(items: List<ReceiptItemEntity>)

    @Transaction
    suspend fun insertReceiptWithItems(
        receipt: ReceiptEntity,
        items: List<ReceiptItemEntity>
    ): Long {
        val id = insertReceipt(receipt)
        insertItems(items.map { it.copy(receiptId = id) })
        return id
    }

    @Update
    suspend fun updateReceipt(receipt: ReceiptEntity)

    @Query("DELETE FROM receipt_items WHERE receiptId = :receiptId")
    suspend fun deleteItemsForReceipt(receiptId: Long)

    /** Atualiza a fatura e substitui integralmente os seus itens. */
    @Transaction
    suspend fun updateReceiptWithItems(
        receipt: ReceiptEntity,
        items: List<ReceiptItemEntity>
    ) {
        updateReceipt(receipt)
        deleteItemsForReceipt(receipt.id)
        insertItems(items.map { it.copy(id = 0, receiptId = receipt.id) })
    }

    @Transaction
    @Query("SELECT * FROM receipts WHERE id = :id")
    suspend fun getReceiptWithItems(id: Long): ReceiptWithItems?

    @Delete
    suspend fun deleteReceipt(receipt: ReceiptEntity)

    @Query(
        """
        SELECT categoryId AS categoryId,
               SUM(total) AS total,
               COUNT(*) AS receiptCount
        FROM receipts
        WHERE monthKey = :monthKey
        GROUP BY categoryId
        ORDER BY total DESC
        """
    )
    fun observeCategoryTotals(monthKey: String): Flow<List<CategoryTotal>>

    @Query("SELECT * FROM receipts WHERE monthKey = :monthKey AND categoryId = :categoryId ORDER BY dateMillis DESC")
    fun observeReceiptsForCategory(monthKey: String, categoryId: String): Flow<List<ReceiptEntity>>

    @Transaction
    @Query("SELECT * FROM receipts WHERE id = :id")
    fun observeReceiptWithItems(id: Long): Flow<ReceiptWithItems?>

    @Query("SELECT COALESCE(SUM(total), 0) FROM receipts WHERE monthKey = :monthKey")
    fun observeMonthTotal(monthKey: String): Flow<Double>

    @Query(
        """
        SELECT monthKey AS monthKey, SUM(total) AS total
        FROM receipts
        GROUP BY monthKey
        ORDER BY monthKey DESC
        LIMIT :limit
        """
    )
    fun observeRecentMonthTotals(limit: Int): Flow<List<MonthTotal>>

    @Query("SELECT * FROM receipts WHERE monthKey = :monthKey ORDER BY dateMillis DESC")
    fun observeAllReceipts(monthKey: String): Flow<List<ReceiptEntity>>

    /** Faturas/gastos com data em [startMillis, endMillis[ (ex.: uma semana). */
    @Query(
        "SELECT * FROM receipts WHERE dateMillis >= :startMillis AND dateMillis < :endMillis " +
            "ORDER BY dateMillis DESC, id DESC"
    )
    fun observeReceiptsBetween(startMillis: Long, endMillis: Long): Flow<List<ReceiptEntity>>

    @Query("SELECT COALESCE(SUM(total), 0) FROM receipts WHERE monthKey = :monthKey AND categoryId = :categoryId")
    suspend fun categoryTotal(monthKey: String, categoryId: String): Double

    @Query("SELECT COALESCE(SUM(total), 0) FROM receipts WHERE monthKey = :monthKey")
    suspend fun monthTotal(monthKey: String): Double

    @Query("SELECT * FROM receipts WHERE dateMillis >= :startMillis AND dateMillis < :endMillis")
    suspend fun getBetween(startMillis: Long, endMillis: Long): List<ReceiptEntity>

    // Backup
    @Query("SELECT * FROM receipts")
    suspend fun getAllReceipts(): List<ReceiptEntity>

    @Query("SELECT * FROM receipt_items")
    suspend fun getAllItems(): List<ReceiptItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceiptsRestore(receipts: List<ReceiptEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItemsRestore(items: List<ReceiptItemEntity>)
}

@Dao
interface FixedExpenseDao {
    @Insert
    suspend fun insert(expense: FixedExpenseEntity): Long

    @Update
    suspend fun update(expense: FixedExpenseEntity)

    @Delete
    suspend fun delete(expense: FixedExpenseEntity)

    @Query("SELECT * FROM fixed_expenses WHERE monthKey = :monthKey ORDER BY dateMillis DESC")
    fun observe(monthKey: String): Flow<List<FixedExpenseEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM fixed_expenses WHERE monthKey = :monthKey")
    fun observeMonthTotal(monthKey: String): Flow<Double>

    @Query(
        """
        SELECT monthKey AS monthKey, SUM(amount) AS total
        FROM fixed_expenses
        GROUP BY monthKey
        ORDER BY monthKey DESC
        LIMIT :limit
        """
    )
    fun observeRecentMonthTotals(limit: Int): Flow<List<MonthTotal>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM fixed_expenses WHERE monthKey = :monthKey")
    suspend fun monthTotal(monthKey: String): Double

    @Query("SELECT * FROM fixed_expenses WHERE dateMillis >= :startMillis AND dateMillis < :endMillis")
    suspend fun getBetween(startMillis: Long, endMillis: Long): List<FixedExpenseEntity>

    @Query("SELECT COUNT(*) FROM fixed_expenses WHERE monthKey = :monthKey")
    suspend fun countForMonth(monthKey: String): Int

    /** Contas recorrentes do mês mais recente anterior a [monthKey]. */
    @Query(
        """
        SELECT * FROM fixed_expenses
        WHERE recurring = 1
          AND monthKey = (
            SELECT MAX(monthKey) FROM fixed_expenses
            WHERE recurring = 1 AND monthKey < :monthKey
          )
        """
    )
    suspend fun getRecurringBefore(monthKey: String): List<FixedExpenseEntity>

    // Backup
    @Query("SELECT * FROM fixed_expenses")
    suspend fun getAll(): List<FixedExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FixedExpenseEntity>)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity)

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId")
    suspend fun get(categoryId: String): BudgetEntity?

    @Query("DELETE FROM budgets WHERE categoryId = :categoryId")
    suspend fun delete(categoryId: String)

    @Query("SELECT * FROM budgets")
    suspend fun getAll(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BudgetEntity>)
}

@Dao
interface ShoppingDao {
    @Insert
    suspend fun insertList(list: ShoppingListEntity): Long

    @Update
    suspend fun updateList(list: ShoppingListEntity)

    @Delete
    suspend fun deleteList(list: ShoppingListEntity)

    @Query("SELECT * FROM shopping_lists ORDER BY createdAtMillis DESC")
    fun observeLists(): Flow<List<ShoppingListEntity>>

    @Query(
        """
        SELECT l.id AS id, l.name AS name, l.createdAtMillis AS createdAtMillis,
               (SELECT COUNT(*) FROM shopping_items i WHERE i.listId = l.id) AS itemCount,
               (SELECT COUNT(*) FROM shopping_items i WHERE i.listId = l.id AND i.checked = 1) AS checkedCount
        FROM shopping_lists l
        ORDER BY l.createdAtMillis DESC
        """
    )
    fun observeListSummaries(): Flow<List<ShoppingListSummary>>

    @Query("SELECT * FROM shopping_lists WHERE id = :id")
    fun observeList(id: Long): Flow<ShoppingListEntity?>

    @Insert
    suspend fun insertItem(item: ShoppingItemEntity): Long

    @Update
    suspend fun updateItem(item: ShoppingItemEntity)

    @Delete
    suspend fun deleteItem(item: ShoppingItemEntity)

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY checked ASC, id ASC")
    fun observeItems(listId: Long): Flow<List<ShoppingItemEntity>>

    @Query("SELECT COUNT(*) FROM shopping_items WHERE listId = :listId")
    fun observeItemCount(listId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM shopping_items WHERE listId = :listId AND checked = 1")
    fun observeCheckedCount(listId: Long): Flow<Int>

    // Backup
    @Query("SELECT * FROM shopping_lists")
    suspend fun getAllLists(): List<ShoppingListEntity>

    @Query("SELECT * FROM shopping_items")
    suspend fun getAllItems(): List<ShoppingItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListsRestore(lists: List<ShoppingListEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItemsRestore(items: List<ShoppingItemEntity>)
}
