package sa.harithi.masrofati.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.data.CategoryRepository
import sa.harithi.masrofati.core.data.ExpenseRepository
import sa.harithi.masrofati.core.data.LoanRepository
import sa.harithi.masrofati.core.data.ObligationRepository
import sa.harithi.masrofati.core.datastore.SettingsRepository
import sa.harithi.masrofati.core.datastore.UserSettings
import sa.harithi.masrofati.core.domain.BudgetStatus
import sa.harithi.masrofati.core.domain.CategoryTotal
import sa.harithi.masrofati.core.domain.Insight
import sa.harithi.masrofati.core.domain.WeekStats
import sa.harithi.masrofati.core.domain.budgetStatus
import sa.harithi.masrofati.core.domain.buildSpending
import sa.harithi.masrofati.core.domain.categoryTotals
import sa.harithi.masrofati.core.domain.computeInsights
import sa.harithi.masrofati.core.domain.inPeriod
import sa.harithi.masrofati.core.domain.weekStart
import sa.harithi.masrofati.core.domain.weekStats
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.core.model.Expense
import sa.harithi.masrofati.core.model.Obligation
import sa.harithi.masrofati.ui.components.TransactionItem
import sa.harithi.masrofati.ui.components.toItem

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Error : HomeUiState
    data class Content(
        val period: FinancialPeriod,
        val today: LocalDate,
        val spent: Long,
        val spentToday: Long,
        val budget: BudgetStatus?,
        val week: WeekStats,
        val weekOffset: Int,
        val insights: List<Insight>,
        val topCategories: List<CategoryTotal>,
        val recent: List<TransactionItem>,
        val outstandingLoans: Long,
        val openLoansCount: Int,
        /** التزامات غير مدفوعة متأخرة أو مستحقة خلال 7 أيام (أقربها أولًا). */
        val dueObligations: List<Obligation>,
        val hasAnyData: Boolean,
    ) : HomeUiState
}

private data class ExpenseStreams(val range: List<Expense>, val recent: List<Expense>, val week: List<Expense>)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val categoryRepository: CategoryRepository,
    private val expenseRepository: ExpenseRepository,
    private val loanRepository: LoanRepository,
    private val obligationRepository: ObligationRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val retry = MutableStateFlow(0)
    private val weekOffset = MutableStateFlow(0)

    // catch داخل flatMapLatest: بعد الخطأ يعيد زر «إعادة المحاولة» تشغيل التدفق من جديد.
    val uiState: StateFlow<HomeUiState> = retry
        .flatMapLatest { contentFlow().catch { emit(HomeUiState.Error) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)

    fun onRetry() = retry.update { it + 1 }

    fun onPreviousWeek() = weekOffset.update { it - 1 }

    fun onNextWeek() = weekOffset.update { if (it < 0) it + 1 else it }

    private fun contentFlow(): Flow<HomeUiState> = combine(settingsRepository.settings, weekOffset) { s, w -> s to w }
        .flatMapLatest<Pair<UserSettings, Int>, HomeUiState> { (settings, offset) ->
            val today = time.today()
            val period = FinancialPeriod.containing(today, settings.monthStartDay)
            val weekStartDate = weekStart(today).plusWeeks(offset.toLong())
            val weekRange = FinancialPeriod(weekStartDate, weekStartDate.plusDays(7))
            val expenses = combine(
                expenseRepository.observeBetween(period.previous(), period),
                expenseRepository.observeRecent(RECENT_COUNT),
                expenseRepository.observeBetween(weekRange, weekRange),
            ) { range, recent, week -> ExpenseStreams(range, recent, week) }

            combine(
                expenses,
                categoryRepository.categories,
                loanRepository.loans,
                obligationRepository.obligations,
            ) { streams, categories, allLoans, obligations ->
                val loans = allLoans.filter { it.sectionId == DEFAULT_LOANS_SECTION_ID }
                val all = buildSpending(streams.range, loans, categories)
                val current = all.inPeriod(period)
                val previous = all.inPeriod(period.previous())
                val spent = current.sumOf { it.amount }
                val byId = categories.associateBy { it.id }
                val loanCategory = categories.firstOrNull { it.kind == CategoryKind.LOAN }
                val recent = (streams.recent.map { it.toItem(byId[it.categoryId]) } +
                    loans.take(RECENT_COUNT).map { it.toItem(loanCategory) })
                    .sortedWith(compareByDescending<TransactionItem> { it.date }.thenByDescending { it.createdAtMillis })
                    .take(RECENT_COUNT)
                val open = loans.filterNot { it.isSettled }
                HomeUiState.Content(
                    period = period,
                    today = today,
                    spent = spent,
                    spentToday = current.filter { it.date == today }.sumOf { it.amount },
                    budget = budgetStatus(settings.monthlyBudget, spent, period, today),
                    week = weekStats(buildSpending(streams.week, loans, categories), weekStartDate, today),
                    weekOffset = offset,
                    insights = computeInsights(current, previous, categories, settings.monthlyBudget, period, today),
                    topCategories = categoryTotals(current, categories).take(TOP_COUNT),
                    recent = recent,
                    outstandingLoans = open.sumOf { it.remaining },
                    openLoansCount = open.size,
                    dueObligations = obligations
                        .filter { !it.isPaid && it.daysUntilDue(today) <= DUE_SOON_DAYS }
                        .sortedBy { it.dueDate }
                        .take(3),
                    hasAnyData = streams.recent.isNotEmpty() || loans.isNotEmpty() || obligations.isNotEmpty(),
                )
            }
        }

    private companion object {
        const val RECENT_COUNT = 6
        const val TOP_COUNT = 4
        const val DUE_SOON_DAYS = 7
    }
}
