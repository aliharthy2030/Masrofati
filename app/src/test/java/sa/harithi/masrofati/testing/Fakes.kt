package sa.harithi.masrofati.testing

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.data.CategoryRepository
import sa.harithi.masrofati.core.data.ExpenseRepository
import sa.harithi.masrofati.core.data.LoanRepository
import sa.harithi.masrofati.core.data.ObligationRepository
import sa.harithi.masrofati.core.data.RepaymentExceedsRemainingException
import sa.harithi.masrofati.core.datastore.SettingsRepository
import sa.harithi.masrofati.core.datastore.ThemeMode
import sa.harithi.masrofati.core.datastore.UserSettings
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.Expense
import sa.harithi.masrofati.core.model.Loan
import sa.harithi.masrofati.core.model.Obligation
import sa.harithi.masrofati.core.model.Repayment

val TEST_TODAY: LocalDate = LocalDate.of(2026, 11, 15)

class FakeTime(private val today: LocalDate = TEST_TODAY) : TimeProvider {
    override fun today(): LocalDate = today
    override fun nowMillis(): Long = 1_000L
}

fun testCategories() = listOf(
    Category(1, "المواد الغذائية", "cart", 0, listOf("خضروات"), CategoryKind.NORMAL, 0, 0),
    Category(2, "السلف", "loan", 1, emptyList(), CategoryKind.LOAN, 0, 1),
    Category(3, "المطاعم", "restaurant", 2, emptyList(), CategoryKind.NORMAL, 0, 2),
    Category(10, "أخرى", "other", 9, emptyList(), CategoryKind.OTHER, 0, 9),
)

class FakeCategoryRepository(initial: List<Category> = testCategories()) : CategoryRepository {
    val state = MutableStateFlow(initial)
    override val categories: Flow<List<Category>> = state
    override suspend fun ensureSeeded(): Result<Unit> = Result.success(Unit)
    override suspend fun add(name: String, iconKey: String, colorIndex: Int, hints: List<String>, monthlyBudget: Long): Result<Long> {
        val id = (state.value.maxOfOrNull { it.id } ?: 0) + 1
        state.update { it + Category(id, name, iconKey, colorIndex, hints, CategoryKind.NORMAL, monthlyBudget, it.size) }
        return Result.success(id)
    }
    override suspend fun update(category: Category): Result<Unit> {
        state.update { list -> list.map { if (it.id == category.id) category else it } }
        return Result.success(Unit)
    }
    override suspend fun delete(categoryId: Long): Result<Unit> {
        state.update { list -> list.filterNot { it.id == categoryId } }
        return Result.success(Unit)
    }
}

class FakeExpenseRepository : ExpenseRepository {
    val state = MutableStateFlow<List<Expense>>(emptyList())
    var failWrites = false
    private var nextId = 100L

    override fun observeBetween(from: FinancialPeriod, to: FinancialPeriod): Flow<List<Expense>> =
        state.map { list -> list.filter { !it.date.isBefore(from.start) && it.date.isBefore(to.endExclusive) } }

    override fun observeAll(): Flow<List<Expense>> = state

    override fun observeRecent(limit: Int): Flow<List<Expense>> =
        state.map { list -> list.sortedByDescending { it.date }.take(limit) }

    override suspend fun get(id: Long): Result<Expense?> = Result.success(state.value.firstOrNull { it.id == id })

    override suspend fun add(amount: Long, categoryId: Long, note: String, date: LocalDate): Result<Long> {
        if (failWrites) return Result.failure(IllegalStateException("disk full"))
        val id = nextId++
        state.update { it + Expense(id, amount, categoryId, note.trim(), date, id) }
        return Result.success(id)
    }

    override suspend fun update(expense: Expense): Result<Unit> {
        if (failWrites) return Result.failure(IllegalStateException("disk full"))
        state.update { list -> list.map { if (it.id == expense.id) expense else it } }
        return Result.success(Unit)
    }

    override suspend fun delete(id: Long): Result<Expense?> {
        val e = state.value.firstOrNull { it.id == id }
        state.update { list -> list.filterNot { it.id == id } }
        return Result.success(e)
    }

    override suspend fun restore(expense: Expense): Result<Unit> {
        state.update { it + expense }
        return Result.success(Unit)
    }
}

class FakeLoanRepository : LoanRepository {
    val state = MutableStateFlow<List<Loan>>(emptyList())
    private var nextId = 1L
    override val loans: Flow<List<Loan>> = state

    override suspend fun addLoan(personName: String, amount: Long, note: String, date: LocalDate, sectionId: Long): Result<Long> {
        val id = nextId++
        state.update { listOf(Loan(id, sectionId, personName.trim(), amount, note, date, id, emptyList())) + it }
        return Result.success(id)
    }

    override suspend fun addRepayment(loanId: Long, amount: Long, date: LocalDate): Result<Long> {
        val loan = state.value.first { it.id == loanId }
        if (amount > loan.remaining) return Result.failure(RepaymentExceedsRemainingException())
        val id = nextId++
        state.update { list ->
            list.map { if (it.id == loanId) it.copy(repayments = it.repayments + Repayment(id, loanId, amount, date, id)) else it }
        }
        return Result.success(id)
    }

    override suspend fun deleteRepayment(repaymentId: Long): Result<Unit> {
        state.update { list -> list.map { l -> l.copy(repayments = l.repayments.filterNot { it.id == repaymentId }) } }
        return Result.success(Unit)
    }

    override suspend fun deleteLoan(loanId: Long): Result<Unit> {
        state.update { list -> list.filterNot { it.id == loanId } }
        return Result.success(Unit)
    }
}

class FakeSettingsRepository(initial: UserSettings = UserSettings()) : SettingsRepository {
    val state = MutableStateFlow(initial)
    override val settings: Flow<UserSettings> = state
    override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
    override suspend fun setDynamicColor(enabled: Boolean) = state.update { it.copy(dynamicColor = enabled) }
    override suspend fun setMonthStartDay(day: Int) = state.update { it.copy(monthStartDay = day) }
    override suspend fun setMonthlyBudget(halalas: Long) = state.update { it.copy(monthlyBudget = halalas) }
    override suspend fun setLastCategory(id: Long) = state.update { it.copy(lastCategoryId = id) }
    override suspend fun setPalette(name: String) = state.update { it.copy(palette = name) }
}

class FakeObligationRepository : ObligationRepository {
    val state = MutableStateFlow<List<Obligation>>(emptyList())
    private var nextId = 1L
    override val obligations: Flow<List<Obligation>> = state

    override suspend fun add(
        sectionId: Long,
        title: String,
        amount: Long,
        dueDate: LocalDate,
        recurringMonthly: Boolean,
        note: String,
    ): Result<Long> {
        val id = nextId++
        state.update { it + Obligation(id, sectionId, title, amount, dueDate, false, null, recurringMonthly, note, id) }
        return Result.success(id)
    }

    override suspend fun update(obligation: Obligation): Result<Unit> {
        state.update { list -> list.map { if (it.id == obligation.id) obligation else it } }
        return Result.success(Unit)
    }

    override suspend fun delete(id: Long): Result<Unit> {
        state.update { list -> list.filterNot { it.id == id } }
        return Result.success(Unit)
    }

    override suspend fun markPaid(id: Long, paidDate: LocalDate, expenseCategoryId: Long?): Result<Unit> {
        val item = state.value.first { it.id == id }
        state.update { list -> list.map { if (it.id == id) it.copy(isPaid = true, paidDate = paidDate) else it } }
        if (item.recurringMonthly) add(item.sectionId, item.title, item.amount, item.dueDate.plusMonths(1), true, item.note)
        return Result.success(Unit)
    }

    override suspend fun markUnpaid(id: Long): Result<Unit> {
        state.update { list -> list.map { if (it.id == id) it.copy(isPaid = false, paidDate = null) else it } }
        return Result.success(Unit)
    }
}
