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
import sa.harithi.masrofati.core.datastore.SettingsRepository
import sa.harithi.masrofati.core.datastore.UserSettings
import sa.harithi.masrofati.core.domain.BudgetStatus
import sa.harithi.masrofati.core.domain.CategoryTotal
import sa.harithi.masrofati.core.domain.Insight
import sa.harithi.masrofati.core.domain.budgetStatus
import sa.harithi.masrofati.core.domain.buildSpending
import sa.harithi.masrofati.core.domain.categoryTotals
import sa.harithi.masrofati.core.domain.computeInsights
import sa.harithi.masrofati.core.domain.inPeriod
import sa.harithi.masrofati.core.model.CategoryKind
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
        val insights: List<Insight>,
        val topCategories: List<CategoryTotal>,
        val recent: List<TransactionItem>,
        val outstandingLoans: Long,
        val openLoansCount: Int,
        val hasAnyData: Boolean,
    ) : HomeUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val categoryRepository: CategoryRepository,
    private val expenseRepository: ExpenseRepository,
    private val loanRepository: LoanRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val retry = MutableStateFlow(0)

    // catch داخل flatMapLatest: بعد الخطأ يعيد زر «إعادة المحاولة» تشغيل التدفق من جديد.
    val uiState: StateFlow<HomeUiState> = retry
        .flatMapLatest { contentFlow().catch { emit(HomeUiState.Error) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState.Loading)

    fun onRetry() = retry.update { it + 1 }

    private fun contentFlow(): Flow<HomeUiState> = settingsRepository.settings
        .flatMapLatest<UserSettings, HomeUiState> { settings ->
            val today = time.today()
            val period = FinancialPeriod.containing(today, settings.monthStartDay)
            combine(
                expenseRepository.observeBetween(period.previous(), period),
                expenseRepository.observeRecent(RECENT_COUNT),
                categoryRepository.categories,
                loanRepository.loans,
            ) { rangeExpenses, recentExpenses, categories, loans ->
                val all = buildSpending(rangeExpenses, loans, categories)
                val current = all.inPeriod(period)
                val previous = all.inPeriod(period.previous())
                val spent = current.sumOf { it.amount }
                val byId = categories.associateBy { it.id }
                val loanCategory = categories.firstOrNull { it.kind == CategoryKind.LOAN }
                val recent = (recentExpenses.map { it.toItem(byId[it.categoryId]) } +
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
                    insights = computeInsights(current, previous, categories, settings.monthlyBudget, period, today),
                    topCategories = categoryTotals(current, categories).take(TOP_COUNT),
                    recent = recent,
                    outstandingLoans = open.sumOf { it.remaining },
                    openLoansCount = open.size,
                    hasAnyData = recentExpenses.isNotEmpty() || loans.isNotEmpty(),
                )
            }
        }

    private companion object {
        const val RECENT_COUNT = 6
        const val TOP_COUNT = 4
    }
}
