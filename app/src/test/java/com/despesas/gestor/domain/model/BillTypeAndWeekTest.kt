package com.despesas.gestor.domain.model

import com.despesas.gestor.util.Week
import com.despesas.gestor.util.totalsByWeekday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BillTypeAndWeekTest {

    @Test
    fun billType_recognisesLabelsAndAliases() {
        assertEquals(BillType.AGUA, BillType.of("Água"))
        assertEquals(BillType.AGUA, BillType.of("agua"))
        assertEquals(BillType.LUZ, BillType.of("Eletricidade"))
        assertEquals(BillType.LUZ, BillType.of("EDP"))
        assertEquals(BillType.GAS, BillType.of("Gás"))
        assertEquals(BillType.RENDA, BillType.of("Renda"))
        assertEquals(BillType.INTERNET, BillType.of("MEO Fibra"))
        assertEquals(BillType.TELEMOVEL, BillType.of("Telemóvel"))
        assertEquals(BillType.STREAMING, BillType.of("Netflix"))
        assertNull(BillType.of("Seguro do carro"))
    }

    @Test
    fun billType_doesNotMatchInsideOtherWords() {
        // "nos" (operadora) não deve apanhar "Nossa casa"; "gas" não apanha "gasóleo".
        assertFalse(BillType.INTERNET.matches("Nossa senhora"))
        assertFalse(BillType.GAS.matches("Gasóleo"))
    }

    @Test
    fun week_startsOnMondayAndHasSevenDays() {
        val wednesday = LocalDate.of(2026, 12, 23)
        val week = Week.of(wednesday)
        assertEquals(LocalDate.of(2026, 12, 21), week.start)
        assertEquals(LocalDate.of(2026, 12, 27), week.end)
        assertEquals(7, week.days.size)
        assertTrue(wednesday in week)
        assertFalse(LocalDate.of(2026, 12, 28) in week)
        assertEquals(LocalDate.of(2026, 12, 14), week.previous().start)
    }

    @Test
    fun totalsByWeekday_sumsPerDayAndIgnoresOtherWeeks() {
        val week = Week.of(LocalDate.of(2026, 12, 21))
        val totals = totalsByWeekday(
            week,
            listOf(
                LocalDate.of(2026, 12, 21) to 5.0,  // segunda
                LocalDate.of(2026, 12, 21) to 2.5,  // segunda
                LocalDate.of(2026, 12, 27) to 10.0, // domingo
                LocalDate.of(2026, 12, 28) to 99.0  // semana seguinte: ignorado
            )
        )
        assertEquals(7.5, totals[0], 0.001)
        assertEquals(10.0, totals[6], 0.001)
        assertEquals(17.5, totals.sum(), 0.001)
    }
}
