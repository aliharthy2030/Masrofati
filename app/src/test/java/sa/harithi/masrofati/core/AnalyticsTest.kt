package sa.harithi.masrofati.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.domain.Insight
import sa.harithi.masrofati.core.domain.budgetStatus
import sa.harithi.masrofati.core.domain.buildSpending
import sa.harithi.masrofati.core.domain.categoryTotals
import sa.harithi.masrofati.core.domain.computeInsights
import sa.harithi.masrofati.core.domain.dailyTotals
import sa.harithi.masrofati.core.domain.inPeriod
import sa.harithi.masrofati.core.domain.percentChange
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.Expense
import sa.harithi.masrofati.core.model.Loan
import sa.harithi.masrofati.core.model.Repayment

class AnalyticsTest {
    private val food = Category(1, "غذاء", "cart", 0, emptyList(), CategoryKind.NORMAL, 50_000, 0)
    private val loansCat = Category(2, "سلف", "loan", 1, emptyList(), CategoryKind.LOAN, 0, 1)
    private val restaurants = Category(3, "مطاعم", "restaurant", 2, emptyList(), CategoryKind.NORMAL, 10_000, 2)
    private val other = Category(10, "أخرى", "other", 9, emptyList(), CategoryKind.OTHER, 0, 9)
    private val categories = listOf(food, loansCat, restaurants, other)
    private val today = LocalDate.of(2026, 11, 15)
    private val period = FinancialPeriod.containing(today, 1)

    private fun expense(id: Long, amount: Long, cat: Long, day: LocalDate) = Expense(id, amount, cat, "", day, id)

    private val expenses = listOf(
        expense(1, 30_000, 1, LocalDate.of(2026, 11, 2)),
        expense(2, 12_000, 3, LocalDate.of(2026, 11, 10)),
        expense(3, 5_000, 1, LocalDate.of(2026, 10, 3)),
    )
    private val loans = listOf(
        Loan(1, 1, "أحمد", 20_000, "", LocalDate.of(2026, 11, 4), 0, listOf(Repayment(1, 1, 5_000, LocalDate.of(2026, 11, 6), 0))),
    )

    @Test
    fun loanTracksRemainingAndProgress() {
        val loan = loans.first()
        assertEquals(15_000L, loan.remaining)
        assertFalse(loan.isSettled)
        assertEquals(0.25f, loan.progress, 0.001f)
    }

    @Test
    fun loansCountAsSpendingInTheirPeriod() {
        val current = buildSpending(expenses, loans, categories).inPeriod(period)
        assertEquals(62_000L, current.sumOf { it.amount })
        val totals = categoryTotals(current, categories)
        assertEquals(listOf(1L, 2L, 3L), totals.map { it.category.id })
        assertEquals(1f, totals.sumOf { it.share.toDouble() }.toFloat(), 0.001f)
    }

    @Test
    fun dailyTotalsPlaceAmountsOnTheRightDay() {
        val current = buildSpending(expenses, loans, categories).inPeriod(period)
        val daily = dailyTotals(current, period)
        assertEquals(30, daily.size)
        assertEquals(30_000L, daily[1])
        assertEquals(20_000L, daily[3])
        assertEquals(12_000L, daily[9])
    }

    @Test
    fun emptySpendingHasNoTotals() {
        assertTrue(categoryTotals(emptyList(), categories).isEmpty())
        assertNull(budgetStatus(0, 100, period, today))
    }

    @Test
    fun insightsPutBudgetOverrunsFirst() {
        val all = buildSpending(expenses, loans, categories)
        val insights = computeInsights(all.inPeriod(period), all.inPeriod(period.previous()), categories, 60_000, period, today)
        assertTrue(insights.first() is Insight.OverallOverBudget)
        assertTrue(insights.any { it is Insight.CategoryOverBudget && it.categoryName == "مطاعم" })
        assertTrue(insights.size <= 4)
    }

    @Test
    fun nearBudgetWarningAtEightyPercent() {
        val spending = buildSpending(listOf(expense(1, 41_000, 1, today)), emptyList(), categories).inPeriod(period)
        val insights = computeInsights(spending, emptyList(), categories, 0, period, today)
        assertTrue(insights.any { it is Insight.CategoryNearBudget && it.percent == 82 })
    }

    @Test
    fun dailyAllowanceSplitsRemainingOverDaysLeft() {
        val status = budgetStatus(100_000, 62_000, period, today)!!
        assertEquals(38_000L, status.remaining)
        assertEquals(38_000L / 16, status.dailyAllowance)
    }

    @Test
    fun percentChangeNeedsABaseline() {
        assertEquals(10, percentChange(110, 100))
        assertEquals(-50, percentChange(50, 100))
        assertNull(percentChange(5, 0))
    }
}

class WeekAndBucketsTest {
    @Test
    fun weekStartIsSaturday() {
        assertEquals(LocalDate.of(2026, 12, 5), sa.harithi.masrofati.core.domain.weekStart(LocalDate.of(2026, 12, 5)))
        assertEquals(LocalDate.of(2026, 11, 28), sa.harithi.masrofati.core.domain.weekStart(LocalDate.of(2026, 12, 4)))
        assertEquals(LocalDate.of(2026, 12, 5), sa.harithi.masrofati.core.domain.weekStart(LocalDate.of(2026, 12, 8)))
    }

    @Test
    fun longRangesGroupByMonth() {
        val s = listOf(
            sa.harithi.masrofati.core.domain.Spending(100, 1, LocalDate.of(2026, 1, 5)),
            sa.harithi.masrofati.core.domain.Spending(250, 1, LocalDate.of(2026, 3, 9)),
        )
        val b = sa.harithi.masrofati.core.domain.bucketTotals(s, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 1))
        assertEquals(sa.harithi.masrofati.core.domain.BucketSize.MONTH, b.size)
        assertEquals(listOf(100L, 0L, 250L), b.totals)
        assertEquals(2, b.maxIndex)
    }

    @Test
    fun otherSectionsDoNotCountAsSpending() {
        val cats = listOf(sa.harithi.masrofati.core.model.Category(2, "سلف", "loan", 1, emptyList(), CategoryKind.LOAN, 0, 1))
        val d = LocalDate.of(2026, 11, 1)
        val loans = listOf(Loan(1, 1, "أ", 100, "", d, 0, emptyList()), Loan(2, 7, "ب", 900, "", d, 0, emptyList()))
        assertEquals(100L, buildSpending(emptyList(), loans, cats).sumOf { it.amount })
    }
}
