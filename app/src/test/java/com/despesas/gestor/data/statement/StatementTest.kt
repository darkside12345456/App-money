package com.despesas.gestor.data.statement

import com.despesas.gestor.data.backup.BackupCodec
import com.despesas.gestor.data.backup.BackupData
import com.despesas.gestor.data.backup.GoalDto
import com.despesas.gestor.data.local.entity.FixedExpenseEntity
import com.despesas.gestor.data.local.entity.ReceiptEntity
import com.despesas.gestor.domain.model.BillType
import com.despesas.gestor.domain.model.ExpenseCategory
import com.despesas.gestor.util.EffortLevel
import com.despesas.gestor.util.Finance
import com.despesas.gestor.util.notifications.AlertLevel
import com.despesas.gestor.util.notifications.alertLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatementTest {

    private val zone = ZoneOffset.UTC
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun parsesMoneyInManyFormats() {
        assertEquals(1234.56, StatementParser.parseMoney("1.234,56")!!, 1e-9)
        assertEquals(-12.5, StatementParser.parseMoney("-12,50")!!, 1e-9)
        assertEquals(12.5, StatementParser.parseMoney("12.50")!!, 1e-9)
        assertEquals(1234.56, StatementParser.parseMoney("1,234.56")!!, 1e-9)
        assertEquals(-12.5, StatementParser.parseMoney("(12,50)")!!, 1e-9)
        assertEquals(-1234.56, StatementParser.parseMoney("-1 234,56 EUR")!!, 1e-9)
        assertEquals(1234.0, StatementParser.parseMoney("1.234")!!, 1e-9)
        assertNull(StatementParser.parseMoney("Continente"))
        assertNull(StatementParser.parseMoney(""))
    }

    @Test
    fun parsesDates() {
        assertEquals(LocalDate.of(2026, 12, 5), StatementParser.parseDate("05-12-2026"))
        assertEquals(LocalDate.of(2026, 12, 5), StatementParser.parseDate("05/12/2026"))
        assertEquals(LocalDate.of(2026, 12, 5), StatementParser.parseDate("2026-12-05 14:31:02"))
        assertEquals(LocalDate.of(2023, 12, 31), StatementParser.parseDate("45291.00"))
        assertNull(StatementParser.parseDate("Compra"))
    }

    @Test
    fun readsDebitCreditColumnsWithPreamble() {
        // Estilo CGD: linhas de cabeçalho antes da tabela, ; como separador.
        val csv = """
            Consultar saldos e movimentos;;
            Conta;0123456789;

            Data mov. ;Data valor ;Descrição ;Débito ;Crédito ;Saldo contabilístico ;
            03-12-2026;03-12-2026;COMPRA 4521 CONTINENTE LISBOA;45,20;;1.200,00;
            04-12-2026;04-12-2026;TRF ORDENADO;;1.500,00;2.700,00;
            05-12-2026;06-12-2026;DD EDP COMERCIAL;62,10;;2.637,90;
        """.trimIndent()
        val list = StatementParser.parseCsv(csv, zone)
        assertEquals(3, list.size)
        assertEquals(-45.20, list[0].amount, 1e-9)
        assertEquals(1500.0, list[1].amount, 1e-9)
        assertEquals("DD EDP COMERCIAL", list[2].description)
        assertEquals(day(2026, 12, 5), list[2].dateMillis)
    }

    @Test
    fun readsRevolutCsv() {
        val csv = """
            Type,Product,Started Date,Completed Date,Description,Amount,Fee,Currency,State,Balance
            CARD_PAYMENT,Current,2026-12-01 10:00:00,2026-12-02 09:00:00,Pingo Doce,-23.45,0.00,EUR,COMPLETED,100.00
            TOPUP,Current,2026-12-03 10:00:00,2026-12-03 10:00:00,Top-up,200.00,0.00,EUR,COMPLETED,300.00
        """.trimIndent()
        val list = StatementParser.parseCsv(csv, zone)
        assertEquals(2, list.size)
        assertEquals(-23.45, list[0].amount, 1e-9)
        assertEquals("Pingo Doce", list[0].description)
        assertEquals(200.0, list[1].amount, 1e-9)
    }

    @Test
    fun amountWithTypeColumnAndCardStatementWithoutSign() {
        val withType = "Data;Descrição;Montante;Tipo\n01/12/2026;LIDL;10,00;D\n02/12/2026;REEMBOLSO;5,00;C"
        val a = StatementParser.parseCsv(withType, zone)
        assertEquals(-10.0, a[0].amount, 1e-9)
        assertEquals(5.0, a[1].amount, 1e-9)

        // Extrato de cartão de crédito: só valores positivos = gastos.
        val card = "Data;Descrição;Valor\n01/12/2026;GALP;40,00\n02/12/2026;ZARA;29,99"
        assertTrue(StatementParser.parseCsv(card, zone).all { it.isExpense })
    }

    @Test
    fun reconcilesWhatIsAndIsNotRegistered() {
        val movements = listOf(
            BankMovement(day(2026, 12, 3), "COMPRA 4521 CONTINENTE LISBOA", -45.20),
            BankMovement(day(2026, 12, 5), "DD EDP COMERCIAL", -62.10),
            BankMovement(day(2026, 12, 6), "COMPRA 4521 MCDONALDS", -8.90),
            BankMovement(day(2026, 12, 7), "LEVANTAMENTO ATM", -40.0),
            BankMovement(day(2026, 12, 4), "TRF ORDENADO", 1500.0)
        )
        val receipts = listOf(
            // Registado 2 dias antes do movimento do banco: conta como o mesmo.
            ReceiptEntity(1, "Continente", "supermercado", 45.20, day(2026, 12, 1), "2026-12"),
            // Pago em dinheiro: não aparece no extrato.
            ReceiptEntity(2, "Café", "restauracao", 1.20, day(2026, 12, 4), "2026-12"),
            // Mesmo valor mas longe demais no tempo: não corresponde.
            ReceiptEntity(3, "McDonald's", "restauracao", 8.90, day(2026, 11, 20), "2026-11")
        )
        val bills = listOf(
            FixedExpenseEntity(10, "Luz", "EDP", 62.10, day(2026, 12, 1), "2026-12", paid = true)
        )

        val r = StatementReconciler.reconcile(movements, receipts, bills)

        assertEquals(2, r.matched.size)
        assertEquals(setOf("r:1", "f:10"), r.matched.map { it.entry.key }.toSet())
        assertEquals(2, r.missing.size)
        val mc = r.missing.first { it.movement.amount == -8.90 }
        assertEquals(ExpenseCategory.RESTAURACAO, mc.category)
        assertTrue(mc.selectedByDefault)
        assertFalse(r.missing.first { it.movement.amount == -40.0 }.selectedByDefault)
        assertEquals(listOf("r:2"), r.onlyInApp.map { it.key })
        assertEquals(1, r.incomes.size)
        assertEquals(48.90, r.missingTotal, 1e-9)
    }

    @Test
    fun eachEntryMatchesOnlyOneMovement() {
        val movements = listOf(
            BankMovement(day(2026, 12, 3), "CAFE", -1.20),
            BankMovement(day(2026, 12, 4), "CAFE", -1.20)
        )
        val receipts = listOf(ReceiptEntity(1, "Café", "restauracao", 1.20, day(2026, 12, 4), "2026-12"))
        val r = StatementReconciler.reconcile(movements, receipts, emptyList())
        assertEquals(1, r.matched.size)
        assertEquals(day(2026, 12, 4), r.matched[0].movement.dateMillis)
        assertEquals(1, r.missing.size)
    }

    @Test
    fun suggestsBillsAndCleansDescriptions() {
        assertEquals("Continente Lisboa", StatementReconciler.cleanDescription("COMPRA 4521 CONTINENTE LISBOA 03/12"))
        val s = StatementReconciler.suggest(BankMovement(0, "DD NETFLIX.COM", -13.99))
        assertEquals(BillType.STREAMING, s.bill ?: BillType.of("netflix"))
    }

    @Test
    fun financeHelpers() {
        assertEquals(EffortLevel.HEALTHY, Finance.effortLevel(0.30))
        assertEquals(EffortLevel.ATTENTION, Finance.effortLevel(0.45))
        assertEquals(EffortLevel.HIGH, Finance.effortLevel(0.60))
        assertNull(Finance.effortRate(500.0, 0.0))
        // 300 € em 10 dias de um mês de 30 -> 900 € + 500 € de contas fixas.
        assertEquals(1400.0, Finance.projectedMonthSpend(300.0, 500.0, 10, 30), 1e-9)
        assertEquals(250.0, Finance.averageMonthlySavings(listOf(2000.0 to 1800.0, 2000.0 to 1700.0, 2000.0 to 0.0))!!, 1e-9)
        assertEquals(AlertLevel.WARNING, alertLevel(85.0, 100.0))
        assertEquals(AlertLevel.EXCEEDED, alertLevel(100.0, 100.0))
        assertNull(alertLevel(50.0, 100.0))
        assertNull(alertLevel(50.0, 0.0))
    }

    @Test
    fun backupKeepsIncomeSourcesAndGoals_andReadsOldBackups() {
        val data = BackupData(
            version = BackupCodec.CURRENT_VERSION,
            income = listOf(
                com.despesas.gestor.data.backup.IncomeDto("2026-12", 1500.0, "Ordenado", 1),
                com.despesas.gestor.data.backup.IncomeDto("2026-12", 1300.0, "Ordenado da mulher", 2)
            ),
            goals = listOf(GoalDto(1, "Férias", 1500.0, 300.0, day(2027, 8, 31), 5L))
        )
        val back = BackupCodec.decode(BackupCodec.encode(data))
        assertEquals(data.income, back.income)
        assertEquals(data.goals, back.goals)

        val old = """{"version":1,"income":[{"monthKey":"2026-08","amount":1200.0}]}"""
        val legacy = BackupCodec.decode(old)
        assertEquals("Ordenado", legacy.income.single().name)
        assertTrue(legacy.goals.isEmpty())
    }

    @Test
    fun transfersAreListedButNotCountedAsExpenses() {
        val movements = listOf(
            BankMovement(day(2026, 12, 2), "TRF P/ CONTA CONJUNTA", -300.0),
            BankMovement(day(2026, 12, 3), "REVOLUT**1234", -50.0),
            BankMovement(day(2026, 12, 4), "COMPRA 1234 LIDL", -20.0)
        )
        val r = StatementReconciler.reconcile(movements, emptyList(), emptyList())
        assertEquals(2, r.transfers.size)
        assertEquals(350.0, r.transfersTotal, 1e-9)
        assertEquals(1, r.missing.size)
        assertEquals(1, r.expenseCount)
        assertEquals(20.0, r.missingTotal, 1e-9)

        val payment = StatementReconciler.asPayment(r.transfers.first())
        assertEquals(ExpenseCategory.PAGAMENTOS, payment.category)
        assertTrue(payment.selectedByDefault)
        assertFalse(StatementReconciler.isTransfer("COMPRA CONTINENTE"))
    }

    @Test
    fun recognisesAlreadySavedTransfersAndOnlineShopping() {
        val movements = listOf(
            BankMovement(day(2026, 12, 2), "TRF P/ CONTA CONJUNTA", -300.0),
            BankMovement(day(2026, 12, 9), "TRF P/ POUPANCA", -100.0)
        )
        val stored = listOf(
            com.despesas.gestor.data.local.entity.TransferEntity(1, "Conta Conjunta", 300.0, day(2026, 12, 3), "2026-12")
        )
        val r = StatementReconciler.reconcile(movements, emptyList(), emptyList(), stored)
        assertEquals(setOf(movements[0]), r.savedTransfers)
        assertEquals(listOf(movements[1]), r.unsavedTransfers)

        assertEquals(ExpenseCategory.COMPRAS_ONLINE, com.despesas.gestor.data.ocr.ReceiptParser.categorize("COMPRA AMAZON.ES MKTP"))
        assertEquals(ExpenseCategory.COMPRAS_ONLINE, com.despesas.gestor.data.ocr.ReceiptParser.categorize("SHEIN.COM"))

        val data = BackupData(
            transfers = listOf(com.despesas.gestor.data.backup.TransferDto(1, "Conta Conjunta", 300.0, day(2026, 12, 3), "2026-12"))
        )
        assertEquals(data.transfers, BackupCodec.decode(BackupCodec.encode(data)).transfers)
    }
}
