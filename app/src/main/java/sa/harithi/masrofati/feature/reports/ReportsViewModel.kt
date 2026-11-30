package sa.harithi.masrofati.feature.reports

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
import sa.harithi.masrofati.core.domain.CategoryTotal
import sa.harithi.masrofati.core.domain.buildSpending
import sa.harithi.masrofati.core.domain.categoryTotals
import sa.harithi.masrofati.core.domain.dailyTotals
import sa.harithi.masrofati.core.domain.inPeriod
import sa.harithi.masrofati.core.domain.percentChange

sealed interface ReportsUiState {
    data object Loading : ReportsUiState
    data object Error : ReportsUiState
    data class Content(
        val period: FinancialPeriod,
        val canGoNext: Boolean,
        val today: LocalDate,
        val total: Long,
        val previousTotal: Long,
        /** التغير عن الشهر السابق بالنسبة المئوية؛ null إن لم يوجد إنفاق سابق. */
        val changePercent: Int?,
        val averagePerDay: Long,
        val categories: List<CategoryTotal>,
        val daily: List<Long>,
        val maxDayIndex: Int,
        val transactionsCount: Int,
    ) : ReportsUiState {
        val maxDayDate: LocalDate? get() = if (maxDayIndex >= 0) period.start.plusDays(maxDayIndex.toLong()) else null
        val maxDayAmount: Long get() = daily.getOrElse(maxDayIndex) { 0L }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val categoryRepository: CategoryRepository,
    private val expenseRepository: ExpenseRepository,
    private val loanRepository: LoanRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val offset = MutableStateFlow(0L)
    private val retry = MutableStateFlow(0)

    val uiState: StateFlow<ReportsUiState> = retry
        .flatMapLatest { contentFlow().catch { emit(ReportsUiState.Error) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState.Loading)

    private fun contentFlow(): Flow<ReportsUiState> = combine(settingsRepository.settings, offset) { s, o -> s to o }
        .flatMapLatest<Pair<UserSettings, Long>, ReportsUiState> { (settings, off) ->
            val today = time.today()
            val period = FinancialPeriod.containing(today, settings.monthStartDay).shift(off)
            val previous = period.previous()
            combine(
                expenseRepository.observeBetween(previous, period),
                categoryRepository.categories,
                loanRepository.loans,
            ) { expenses, categories, loans ->
                val all = buildSpending(expenses, loans, categories)
                val current = all.inPeriod(period)
                val total = current.sumOf { it.amount }
                val previousTotal = all.inPeriod(previous).sumOf { it.amount }
                val daily = dailyTotals(current, period)
                // المتوسط على الأيام المنقضية في الشهر الحالي، وعلى كامل الشهر في الأشهر السابقة.
                val days = period.elapsedDays(today).coerceAtLeast(1)
                val max = daily.maxOrNull() ?: 0L
                ReportsUiState.Content(
                    period = period,
                    canGoNext = off < 0,
                    today = today,
                    total = total,
                    previousTotal = previousTotal,
                    changePercent = percentChange(total, previousTotal),
                    averagePerDay = total / days,
                    categories = categoryTotals(current, categories),
                    daily = daily,
                    maxDayIndex = if (max > 0) daily.indexOf(max) else -1,
                    transactionsCount = current.size,
                )
            }
        }

    fun onPreviousPeriod() = offset.update { it - 1 }

    fun onNextPeriod() = offset.update { if (it < 0) it + 1 else it }

    fun onRetry() = retry.update { it + 1 }
}
