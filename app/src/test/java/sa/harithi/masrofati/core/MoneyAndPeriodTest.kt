package sa.harithi.masrofati.core

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.common.Money

class MoneyAndPeriodTest {

    @Test
    fun parsesLatinAndArabicDigits() {
        assertEquals(1250L, Money.parseToHalalas("12.5"))
        assertEquals(1250L, Money.parseToHalalas("١٢٫٥"))
        assertEquals(1250L, Money.parseToHalalas("12,5"))
        assertEquals(100_000L, Money.parseToHalalas("1,000"))
        assertEquals(4599L, Money.parseToHalalas(" 45.99 "))
    }

    @Test
    fun rejectsInvalidAmounts() {
        assertNull(Money.parseToHalalas(""))
        assertNull(Money.parseToHalalas("0"))
        assertNull(Money.parseToHalalas("."))
        assertNull(Money.parseToHalalas("1.2.3"))
        assertNull(Money.parseToHalalas("abc"))
        assertNull(Money.parseToHalalas("-5"))
        assertNull(Money.parseToHalalas("99999999999"))
    }

    @Test
    fun editableTextDropsTrailingZeros() {
        assertEquals("12.5", Money.toEditableText(1250))
        assertEquals("12", Money.toEditableText(1200))
        assertEquals("0.05", Money.toEditableText(5))
    }

    @Test
    fun formatsWithFractionOnlyWhenNeeded() {
        assertEquals("1,200", Money.format(120_000, Locale.ENGLISH))
        assertEquals("12.50", Money.format(1250, Locale.ENGLISH))
    }

    @Test
    fun periodStartingOnPayday() {
        val p = FinancialPeriod.containing(LocalDate.of(2026, 11, 30), 27)
        assertEquals(LocalDate.of(2026, 11, 27), p.start)
        assertEquals(LocalDate.of(2026, 12, 27), p.endExclusive)
        val before = FinancialPeriod.containing(LocalDate.of(2026, 11, 5), 27)
        assertEquals(LocalDate.of(2026, 10, 27), before.start)
        assertEquals(LocalDate.of(2026, 11, 26), before.lastDay)
    }

    @Test
    fun calendarMonthDaysElapsedAndRemaining() {
        val today = LocalDate.of(2026, 11, 10)
        val p = FinancialPeriod.containing(today, 1)
        assertEquals(30, p.lengthInDays)
        assertEquals(10, p.elapsedDays(today))
        assertEquals(21, p.remainingDays(today))
        assertEquals(LocalDate.of(2026, 10, 1), p.previous().start)
        assertTrue(today in p)
    }

    @Test
    fun startDayIsClampedTo28() {
        val p = FinancialPeriod.containing(LocalDate.of(2026, 2, 28), 31)
        assertEquals(LocalDate.of(2026, 2, 28), p.start)
    }
}
