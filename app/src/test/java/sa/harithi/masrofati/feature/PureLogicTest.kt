package sa.harithi.masrofati.feature

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sa.harithi.masrofati.core.data.BackupFile
import sa.harithi.masrofati.core.data.CategoryDto
import sa.harithi.masrofati.core.data.ExpenseDto
import sa.harithi.masrofati.core.data.isValid
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.Loan
import sa.harithi.masrofati.core.model.Repayment
import sa.harithi.masrofati.feature.categories.parseHints
import sa.harithi.masrofati.feature.history.groupByDay
import sa.harithi.masrofati.feature.loans.summarizePeople
import sa.harithi.masrofati.ui.components.TransactionItem

class PureLogicTest {
    private val cat = Category(1, "المطاعم", "restaurant", 2, emptyList(), CategoryKind.NORMAL, 0, 0)

    private fun item(id: Long, amount: Long, title: String, day: Int) = TransactionItem(
        key = "e$id", id = id, amount = amount, title = title, subtitle = "", date = LocalDate.of(2026, 11, day),
        createdAtMillis = id, category = cat, isLoan = false,
    )

    @Test
    fun historyGroupsByDayNewestFirstWithTotals() {
        val groups = groupByDay(listOf(item(1, 100, "قهوة", 3), item(2, 200, "غداء", 5), item(3, 50, "قهوة", 5)), "", null)
        assertEquals(listOf(5, 3), groups.map { it.date.dayOfMonth })
        assertEquals(250L, groups.first().total)
        assertEquals(listOf(3L, 2L), groups.first().items.map { it.id })
    }

    @Test
    fun historySearchMatchesTitleAndCategory() {
        val items = listOf(item(1, 100, "قهوة", 3), item(2, 200, "غداء", 5))
        assertEquals(1, groupByDay(items, "قهوة", null).sumOf { it.items.size })
        assertEquals(2, groupByDay(items, "المطاعم", null).sumOf { it.items.size })
        assertTrue(groupByDay(items, "وقود", null).isEmpty())
        assertTrue(groupByDay(items, "", 99).isEmpty())
    }

    @Test
    fun hintsSplitOnArabicAndLatinCommas() {
        assertEquals(listOf("قهوة", "حلويات", "توصيل"), parseHints("قهوة، حلويات ,توصيل،،"))
    }

    @Test
    fun peopleSummaryIgnoresSettledLoans() {
        val d = LocalDate.of(2026, 11, 1)
        val loans = listOf(
            Loan(1, 1, "أحمد", 1000, "", d, 0, emptyList()),
            Loan(2, 1, "أحمد ", 500, "", d, 0, listOf(Repayment(1, 2, 200, d, 0))),
            Loan(3, 1, "سالم", 300, "", d, 0, listOf(Repayment(2, 3, 300, d, 0))),
        )
        val people = summarizePeople(loans)
        assertEquals(1, people.size)
        assertEquals(1300L, people.first().remaining)
        assertEquals(2, people.first().loansCount)
    }

    @Test
    fun backupValidationRejectsBrokenReferences() {
        val cats = listOf(
            CategoryDto(1, "غذاء", "cart", 0, "", "NORMAL"),
            CategoryDto(2, "سلف", "loan", 1, "", "LOAN"),
            CategoryDto(3, "أخرى", "other", 9, "", "OTHER"),
        )
        val ok = BackupFile(categories = cats, expenses = listOf(ExpenseDto(1, 500, 1, "", 20000, 0)), loans = emptyList(), repayments = emptyList())
        assertTrue(ok.isValid())
        assertFalse(ok.copy(expenses = listOf(ExpenseDto(1, 500, 42, "", 20000, 0))).isValid())
        assertFalse(ok.copy(categories = cats.dropLast(1), expenses = emptyList()).isValid())
        assertFalse(ok.copy(app = "other").isValid())
    }
}
