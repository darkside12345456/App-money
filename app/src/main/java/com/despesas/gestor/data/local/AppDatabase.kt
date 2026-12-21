package com.despesas.gestor.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.despesas.gestor.data.local.dao.BudgetDao
import com.despesas.gestor.data.local.dao.FixedExpenseDao
import com.despesas.gestor.data.local.dao.GoalDao
import com.despesas.gestor.data.local.dao.TransferDao
import com.despesas.gestor.data.local.dao.IncomeDao
import com.despesas.gestor.data.local.dao.ReceiptDao
import com.despesas.gestor.data.local.dao.ShoppingDao
import com.despesas.gestor.data.local.entity.BudgetEntity
import com.despesas.gestor.data.local.entity.FixedExpenseEntity
import com.despesas.gestor.data.local.entity.IncomeSourceEntity
import com.despesas.gestor.data.local.entity.ReceiptEntity
import com.despesas.gestor.data.local.entity.SavingsGoalEntity
import com.despesas.gestor.data.local.entity.TransferEntity
import com.despesas.gestor.data.local.entity.ReceiptItemEntity
import com.despesas.gestor.data.local.entity.ShoppingItemEntity
import com.despesas.gestor.data.local.entity.ShoppingListEntity

@Database(
    entities = [
        IncomeSourceEntity::class,
        ReceiptEntity::class,
        ReceiptItemEntity::class,
        FixedExpenseEntity::class,
        ShoppingListEntity::class,
        ShoppingItemEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        TransferEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun incomeDao(): IncomeDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun fixedExpenseDao(): FixedExpenseDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun budgetDao(): BudgetDao
    abstract fun goalDao(): GoalDao
    abstract fun transferDao(): TransferDao

    companion object {
        /** v4: transferências entre contas (guardadas, mas sem contar como gasto). */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `transfers` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`description` TEXT NOT NULL, `amount` REAL NOT NULL, " +
                        "`dateMillis` INTEGER NOT NULL, `monthKey` TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transfers_monthKey` ON `transfers` (`monthKey`)"
                )
            }
        }

        /**
         * v3: o ordenado passa a "fontes de rendimento" (várias por mês) e
         * surgem os objetivos de poupança. Os dados existentes são mantidos:
         * cada ordenado antigo vira uma fonte chamada "Ordenado".
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `income_sources` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`monthKey` TEXT NOT NULL, `name` TEXT NOT NULL, `amount` REAL NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_income_sources_monthKey` " +
                        "ON `income_sources` (`monthKey`)"
                )
                db.execSQL(
                    "INSERT INTO income_sources (monthKey, name, amount) " +
                        "SELECT monthKey, 'Ordenado', amount FROM income WHERE amount > 0"
                )
                db.execSQL("DROP TABLE IF EXISTS income")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `savings_goals` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `target` REAL NOT NULL, `saved` REAL NOT NULL, " +
                        "`deadlineMillis` INTEGER, `createdAtMillis` INTEGER NOT NULL)"
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gestor.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    // Pré-lançamento: sem dados reais a preservar, evita
                    // escrever migrações manuais enquanto o esquema estabiliza.
                    .fallbackToDestructiveMigration()
                    .build().also { INSTANCE = it }
            }
    }
}
