package sa.harithi.masrofati.feature

import app.cash.turbine.test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import sa.harithi.masrofati.core.datastore.UserSettings
import sa.harithi.masrofati.core.model.Expense
import sa.harithi.masrofati.feature.add.AddEffect
import sa.harithi.masrofati.feature.add.AddExpenseViewModel
import sa.harithi.masrofati.feature.add.AddUiState
import sa.harithi.masrofati.feature.history.HistoryEffect
import sa.harithi.masrofati.feature.history.HistoryUiState
import sa.harithi.masrofati.feature.history.HistoryViewModel
import sa.harithi.masrofati.feature.home.HomeUiState
import sa.harithi.masrofati.feature.home.HomeViewModel
import sa.harithi.masrofati.feature.loans.LoanFilter
import sa.harithi.masrofati.feature.loans.LoansUiState
import sa.harithi.masrofati.feature.loans.LoansViewModel
import sa.harithi.masrofati.testing.FakeCategoryRepository
import sa.harithi.masrofati.testing.FakeExpenseRepository
import sa.harithi.masrofati.testing.FakeLoanRepository
import sa.harithi.masrofati.testing.FakeObligationRepository
import sa.harithi.masrofati.testing.FakeSettingsRepository
import sa.harithi.masrofati.testing.FakeTime
import sa.harithi.masrofati.testing.TEST_TODAY

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    private val categories = FakeCategoryRepository()
    private val expenses = FakeExpenseRepository()
    private val loans = FakeLoanRepository()
    private val obligations = FakeObligationRepository()
    private val settings = FakeSettingsRepository(UserSettings(lastCategoryId = 3))
    private val time = FakeTime()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun addVm() = AddExpenseViewModel(categories, expenses, loans, settings, time)

    // ───── الإضافة السريعة ─────

    @Test
    fun addPreselectsLastCategoryAndSavesExpense() = runTest(dispatcher) {
        val vm = addVm()
        vm.start(expenseId = 0, startAsLoan = false)
        advanceUntilIdle()
        val form = vm.uiState.value as AddUiState.Form
        assertEquals(3L, form.categoryId)
        assertEquals(TEST_TODAY, form.date)

        vm.effects.test {
            vm.onAmountChange("٤٥٫٥")
            vm.onHintClick("غداء")
            vm.onSave()
            advanceUntilIdle()
            assertEquals(AddEffect.Done, awaitItem())
        }
        val saved = expenses.state.value.single()
        assertEquals(4550L, saved.amount)
        assertEquals("غداء", saved.note)
        assertEquals(3L, settings.state.value.lastCategoryId)
    }

    @Test
    fun addRejectsEmptyAmountAndShowsErrors() = runTest(dispatcher) {
        val vm = addVm()
        vm.start(0, false)
        advanceUntilIdle()
        vm.onSave()
        advanceUntilIdle()
        val form = vm.uiState.value as AddUiState.Form
        assertTrue(form.showErrors)
        assertTrue(expenses.state.value.isEmpty())
    }

    @Test
    fun addReportsFailureAndKeepsForm() = runTest(dispatcher) {
        expenses.failWrites = true
        val vm = addVm()
        vm.start(0, false)
        advanceUntilIdle()
        vm.effects.test {
            vm.onAmountChange("10")
            vm.onSave()
            advanceUntilIdle()
            assertTrue(awaitItem() is AddEffect.ShowMessage)
        }
        assertFalse((vm.uiState.value as AddUiState.Form).isSaving)
    }

    @Test
    fun loanRequiresPersonNameThenCreatesLoan() = runTest(dispatcher) {
        val vm = addVm()
        vm.start(0, startAsLoan = true)
        advanceUntilIdle()
        assertTrue((vm.uiState.value as AddUiState.Form).isLoan)
        vm.onAmountChange("500")
        vm.onSave()
        advanceUntilIdle()
        assertTrue(loans.state.value.isEmpty())
        vm.onPersonChange("سالم")
        vm.onSave()
        advanceUntilIdle()
        assertEquals("سالم", loans.state.value.single().personName)
        assertTrue(expenses.state.value.isEmpty())
    }

    @Test
    fun editingUnknownExpenseShowsNotFound() = runTest(dispatcher) {
        val vm = addVm()
        vm.start(expenseId = 999, startAsLoan = false)
        advanceUntilIdle()
        assertEquals(AddUiState.NotFound, vm.uiState.value)
    }

    // ───── السجل ─────

    @Test
    fun historyEmptyThenDeleteWithUndo() = runTest(dispatcher) {
        val vm = HistoryViewModel(settings, categories, expenses, loans, time)
        vm.uiState.test {
            assertEquals(HistoryUiState.Loading, awaitItem())
            val empty = awaitItem() as HistoryUiState.Content
            assertTrue(empty.groups.isEmpty())

            expenses.state.value = listOf(Expense(1, 1000, 1, "خضار", TEST_TODAY, 1))
            advanceUntilIdle()
            val withOne = expectMostRecentItem() as HistoryUiState.Content
            assertEquals(1000L, withOne.total)
            cancelAndIgnoreRemainingEvents()
        }
        vm.effects.test {
            vm.onDeleteExpense(1)
            advanceUntilIdle()
            val effect = awaitItem() as HistoryEffect.Deleted
            assertTrue(expenses.state.value.isEmpty())
            vm.onUndoDelete(effect.expense)
            advanceUntilIdle()
            assertEquals(1, expenses.state.value.size)
        }
    }

    // ───── السلف ─────

    @Test
    fun loansFilterSeparatesOpenAndSettled() = runTest(dispatcher) {
        loans.addLoan("أحمد", 1000, "", TEST_TODAY)
        val settledId = loans.addLoan("سالم", 300, "", TEST_TODAY).getOrThrow()
        loans.addRepayment(settledId, 300, TEST_TODAY)
        val vm = LoansViewModel(loans, time)
        vm.uiState.test {
            skipItems(1)
            val open = awaitItem() as LoansUiState.Content
            assertEquals(listOf("أحمد"), open.loans.map { it.personName })
            assertEquals(1000L, open.totalRemaining)
            vm.onFilterChange(LoanFilter.SETTLED)
            val settled = awaitItem() as LoansUiState.Content
            assertEquals(listOf("سالم"), settled.loans.map { it.personName })
        }
    }

    @Test
    fun repaymentCannotExceedRemaining() = runTest(dispatcher) {
        val id = loans.addLoan("أحمد", 1000, "", TEST_TODAY).getOrThrow()
        assertTrue(loans.addRepayment(id, 1500, TEST_TODAY).isFailure)
        assertTrue(loans.addRepayment(id, 400, TEST_TODAY).isSuccess)
        assertEquals(600L, loans.state.value.single().remaining)
    }

    // ───── الرئيسية ─────

    @Test
    fun homeShowsEmptyStateThenSummary() = runTest(dispatcher) {
        settings.state.value = settings.state.value.copy(monthlyBudget = 100_000)
        val vm = HomeViewModel(settings, categories, expenses, loans, obligations, time)
        vm.uiState.test {
            assertEquals(HomeUiState.Loading, awaitItem())
            assertFalse((awaitItem() as HomeUiState.Content).hasAnyData)
            expenses.state.value = listOf(Expense(1, 25_000, 1, "", TEST_TODAY, 1))
            advanceUntilIdle()
            val content = expectMostRecentItem() as HomeUiState.Content
            assertEquals(25_000L, content.spent)
            assertEquals(25_000L, content.spentToday)
            assertEquals(75_000L, content.budget?.remaining)
            assertTrue(content.hasAnyData)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ───── الأسبوع في الرئيسية ─────

    @Test
    fun homeWeekStartsOnSaturdayAndFindsHighestDay() = runTest(dispatcher) {
        // TEST_TODAY = الأحد 15 نوفمبر 2026 ← بداية الأسبوع السبت 14 نوفمبر.
        expenses.state.value = listOf(
            Expense(1, 3_000, 1, "", TEST_TODAY.minusDays(1), 1),
            Expense(2, 9_000, 1, "", TEST_TODAY, 2),
        )
        val vm = HomeViewModel(settings, categories, expenses, loans, obligations, time)
        vm.uiState.test {
            skipItems(1)
            advanceUntilIdle()
            val content = expectMostRecentItem() as HomeUiState.Content
            assertEquals(TEST_TODAY.minusDays(1), content.week.start)
            assertEquals(listOf(3_000L, 9_000L, 0L, 0L, 0L, 0L, 0L), content.week.totals)
            assertEquals(1, content.week.maxIndex)
            assertEquals(0, content.week.minIndex)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ───── الالتزامات ─────

    @Test
    fun recurringObligationCreatesNextMonthWhenPaid() = runTest(dispatcher) {
        val id = obligations.add(5, "إيجار", 200_000, TEST_TODAY, recurringMonthly = true, note = "").getOrThrow()
        obligations.markPaid(id, TEST_TODAY, null)
        val list = obligations.state.value
        assertEquals(2, list.size)
        assertTrue(list.first { it.id == id }.isPaid)
        assertEquals(TEST_TODAY.plusMonths(1), list.first { it.id != id }.dueDate)
    }
}
