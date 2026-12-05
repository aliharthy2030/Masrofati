package sa.harithi.masrofati.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.ExperimentalCoroutinesApi
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.data.CategoryRepository
import sa.harithi.masrofati.core.data.ExpenseRepository
import sa.harithi.masrofati.core.data.LoanRepository
import sa.harithi.masrofati.core.datastore.SettingsRepository
import sa.harithi.masrofati.core.domain.Buckets
import sa.harithi.masrofati.core.domain.CategoryTotal
import sa.harithi.masrofati.core.domain.bucketTotals
import sa.harithi.masrofati.core.domain.buildSpending
import sa.harithi.masrofati.core.domain.categoryTotals
import sa.harithi.masrofati.core.domain.percentChange
import sa.harithi.masrofati.core.domain.weekStart
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.ui.components.TransactionItem
import sa.harithi.masrofati.ui.components.toItem

/** نطاق التقرير: كامل (من أول عملية)، أو شهر، أو أسبوع، أو فترة يختارها المستخدم. */
enum class ReportMode { ALL, MONTH, WEEK, CUSTOM }

data class ReportFilters(
    val mode: ReportMode = ReportMode.MONTH,
    val offset: Long = 0,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
    /** فارغة = كل التصنيفات. */
    val categoryIds: Set<Long> = emptySet(),
)

sealed interface ReportsUiState {
    data object Loading : ReportsUiState
    data object Error : ReportsUiState
    data class Content(
        val filters: ReportFilters,
        /** بداية النطاق ونهايته (شاملة). */
        val start: LocalDate,
        val end: LocalDate,
        /** الشهر المالي عند اختيار «شهر» لعرض اسمه. */
        val period: FinancialPeriod?,
        val canGoNext: Boolean,
        val total: Long,
        val previousTotal: Long?,
        val changePercent: Int?,
        val averagePerDay: Long,
        val categories: List<CategoryTotal>,
        val allCategories: List<Category>,
        val buckets: Buckets,
        val transactions: List<TransactionItem>,
        val transactionsCount: Int,
    ) : ReportsUiState
}

/** يحسب النطاق [start, endExclusive) والنطاق السابق المماثل له في الطول للمقارنة. */
internal data class ReportRange(val start: LocalDate, val endExclusive: LocalDate, val previous: ReportRange?, val period: FinancialPeriod?)

internal fun resolveRange(f: ReportFilters, today: LocalDate, monthStartDay: Int, firstDate: LocalDate?): ReportRange = when (f.mode) {
    ReportMode.MONTH -> {
        val p = FinancialPeriod.containing(today, monthStartDay).shift(f.offset)
        val prev = p.previous()
        ReportRange(p.start, p.endExclusive, ReportRange(prev.start, prev.endExclusive, null, prev), p)
    }
    ReportMode.WEEK -> {
        val start = weekStart(today).plusWeeks(f.offset)
        ReportRange(start, start.plusDays(7), ReportRange(start.minusDays(7), start, null, null), null)
    }
    ReportMode.ALL -> ReportRange(firstDate ?: today, today.plusDays(1), null, null)
    ReportMode.CUSTOM -> {
        val start = f.customStart ?: today.withDayOfMonth(1)
        val end = (f.customEnd ?: today).let { if (it.isBefore(start)) start else it }
        val length = end.toEpochDay() - start.toEpochDay() + 1
        ReportRange(start, end.plusDays(1), ReportRange(start.minusDays(length), start, null, null), null)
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

    private val filters = MutableStateFlow(ReportFilters())
    private val retry = MutableStateFlow(0)

    val uiState: StateFlow<ReportsUiState> = retry
        .flatMapLatest { contentFlow().catch { emit(ReportsUiState.Error) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState.Loading)

    // البيانات الشخصية صغيرة الحجم، فتُحمَّل كلها ويُصفّى في الذاكرة لتتجاوب المرشحات فورًا.
    private fun contentFlow(): Flow<ReportsUiState> = combine(
        settingsRepository.settings,
        filters,
        expenseRepository.observeAll(),
        categoryRepository.categories,
        loanRepository.loans,
    ) { settings, f, expenses, categories, allLoans ->
        val today = time.today()
        val loans = allLoans.filter { it.sectionId == DEFAULT_LOANS_SECTION_ID }
        val spendingAll = buildSpending(expenses, loans, categories)
            .filter { f.categoryIds.isEmpty() || it.categoryId in f.categoryIds }
        val firstDate = spendingAll.minOfOrNull { it.date }
        val range = resolveRange(f, today, settings.monthStartDay, firstDate)
        fun inRange(d: LocalDate, r: ReportRange) = !d.isBefore(r.start) && d.isBefore(r.endExclusive)

        val current = spendingAll.filter { inRange(it.date, range) }
        val total = current.sumOf { it.amount }
        val previousTotal = range.previous?.let { prev -> spendingAll.filter { inRange(it.date, prev) }.sumOf { it.amount } }
        val lastCounted = minOf(range.endExclusive.minusDays(1), today)
        val days = (lastCounted.toEpochDay() - range.start.toEpochDay() + 1).coerceAtLeast(1)

        val byId = categories.associateBy { it.id }
        val loanCategory = categories.firstOrNull { it.kind == CategoryKind.LOAN }
        val showLoans = f.categoryIds.isEmpty() || (loanCategory != null && loanCategory.id in f.categoryIds)
        val items = (
            expenses.filter { inRange(it.date, range) && (f.categoryIds.isEmpty() || it.categoryId in f.categoryIds) }
                .map { it.toItem(byId[it.categoryId]) } +
                if (showLoans) loans.filter { inRange(it.date, range) }.map { it.toItem(loanCategory) } else emptyList()
            )
            .sortedWith(compareByDescending<TransactionItem> { it.date }.thenByDescending { it.createdAtMillis })

        ReportsUiState.Content(
            filters = f,
            start = range.start,
            end = range.endExclusive.minusDays(1),
            period = range.period,
            canGoNext = (f.mode == ReportMode.MONTH || f.mode == ReportMode.WEEK) && f.offset < 0,
            total = total,
            previousTotal = previousTotal,
            changePercent = previousTotal?.let { percentChange(total, it) },
            averagePerDay = total / days,
            categories = categoryTotals(current, categories),
            allCategories = categories,
            buckets = bucketTotals(current, range.start, range.endExclusive),
            transactions = items.take(MAX_TRANSACTIONS),
            transactionsCount = items.size,
        ) as ReportsUiState
    }

    fun onModeChange(mode: ReportMode) = filters.update { it.copy(mode = mode, offset = 0) }

    fun onPrevious() = filters.update { it.copy(offset = it.offset - 1) }

    fun onNext() = filters.update { if (it.offset < 0) it.copy(offset = it.offset + 1) else it }

    fun onCustomStart(date: LocalDate) = filters.update { it.copy(mode = ReportMode.CUSTOM, customStart = date) }

    fun onCustomEnd(date: LocalDate) = filters.update { it.copy(mode = ReportMode.CUSTOM, customEnd = date) }

    /** يضيف التصنيف إلى التصفية أو يزيله (يمكن اختيار أكثر من تصنيف). */
    fun onToggleCategory(id: Long) = filters.update {
        it.copy(categoryIds = if (id in it.categoryIds) it.categoryIds - id else it.categoryIds + id)
    }

    fun onClearCategories() = filters.update { it.copy(categoryIds = emptySet()) }

    fun onRetry() = retry.update { it + 1 }

    private companion object {
        const val MAX_TRANSACTIONS = 100
    }
}
