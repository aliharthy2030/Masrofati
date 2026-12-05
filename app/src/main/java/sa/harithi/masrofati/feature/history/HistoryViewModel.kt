package sa.harithi.masrofati.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.data.CategoryRepository
import sa.harithi.masrofati.core.data.ExpenseRepository
import sa.harithi.masrofati.core.data.LoanRepository
import sa.harithi.masrofati.core.datastore.SettingsRepository
import sa.harithi.masrofati.core.datastore.UserSettings
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.core.model.Expense
import sa.harithi.masrofati.ui.components.TransactionItem
import sa.harithi.masrofati.ui.components.toItem

data class DayGroup(val date: LocalDate, val total: Long, val items: List<TransactionItem>)

sealed interface HistoryUiState {
    data object Loading : HistoryUiState
    data object Error : HistoryUiState
    data class Content(
        val period: FinancialPeriod,
        val canGoNext: Boolean,
        val today: LocalDate,
        val query: String,
        val categories: List<Category>,
        val selectedCategoryId: Long?,
        val groups: List<DayGroup>,
        val total: Long,
        val count: Int,
    ) : HistoryUiState {
        val isFiltered: Boolean get() = query.isNotBlank() || selectedCategoryId != null
    }
}

sealed interface HistoryEffect {
    data class Deleted(val expense: Expense) : HistoryEffect
    data object Failed : HistoryEffect
}

private data class Filters(val offset: Long = 0, val query: String = "", val categoryId: Long? = null)

/** تصفية وتجميع نقيّان (قابلان للاختبار): بحث في الملاحظة والتصنيف واسم الشخص، ثم تجميع حسب اليوم. */
internal fun groupByDay(items: List<TransactionItem>, query: String, categoryId: Long?): List<DayGroup> {
    val q = query.trim()
    return items
        .filter { categoryId == null || it.category?.id == categoryId }
        .filter {
            q.isEmpty() || it.title.contains(q, ignoreCase = true) ||
                it.subtitle.contains(q, ignoreCase = true) ||
                (it.category?.name?.contains(q, ignoreCase = true) == true)
        }
        .sortedWith(compareByDescending<TransactionItem> { it.date }.thenByDescending { it.createdAtMillis })
        .groupBy { it.date }
        .map { (date, list) -> DayGroup(date, list.sumOf { it.amount }, list) }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val categoryRepository: CategoryRepository,
    private val expenseRepository: ExpenseRepository,
    private val loanRepository: LoanRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val filters = MutableStateFlow(Filters())
    private val retry = MutableStateFlow(0)

    private val _effects = Channel<HistoryEffect>(Channel.BUFFERED)
    val effects: Flow<HistoryEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<HistoryUiState> = retry
        .flatMapLatest { contentFlow().catch { emit(HistoryUiState.Error) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState.Loading)

    private fun contentFlow(): Flow<HistoryUiState> = combine(settingsRepository.settings, filters) { s, f -> s to f }
        .flatMapLatest<Pair<UserSettings, Filters>, HistoryUiState> { (settings, f) ->
            val today = time.today()
            val period = FinancialPeriod.containing(today, settings.monthStartDay).shift(f.offset)
            combine(
                expenseRepository.observeBetween(period, period),
                categoryRepository.categories,
                loanRepository.loans,
            ) { expenses, categories, loans ->
                val byId = categories.associateBy { it.id }
                val loanCategory = categories.firstOrNull { it.kind == CategoryKind.LOAN }
                val items = expenses.map { it.toItem(byId[it.categoryId]) } +
                    loans.filter { it.sectionId == DEFAULT_LOANS_SECTION_ID && it.date in period }.map { it.toItem(loanCategory) }
                val groups = groupByDay(items, f.query, f.categoryId)
                HistoryUiState.Content(
                    period = period,
                    canGoNext = f.offset < 0,
                    today = today,
                    query = f.query,
                    categories = categories,
                    selectedCategoryId = f.categoryId,
                    groups = groups,
                    total = groups.sumOf { it.total },
                    count = groups.sumOf { it.items.size },
                )
            }
        }

    fun onPreviousPeriod() = filters.update { it.copy(offset = it.offset - 1) }

    fun onNextPeriod() = filters.update { if (it.offset < 0) it.copy(offset = it.offset + 1) else it }

    fun onQueryChange(query: String) = filters.update { it.copy(query = query.take(50)) }

    fun onCategoryFilter(id: Long?) = filters.update { it.copy(categoryId = if (it.categoryId == id) null else id) }

    fun onClearFilters() = filters.update { it.copy(query = "", categoryId = null) }

    fun onRetry() = retry.update { it + 1 }

    fun onDeleteExpense(id: Long) {
        viewModelScope.launch {
            expenseRepository.delete(id)
                .onSuccess { deleted -> if (deleted != null) _effects.send(HistoryEffect.Deleted(deleted)) }
                .onFailure { _effects.send(HistoryEffect.Failed) }
        }
    }

    fun onUndoDelete(expense: Expense) {
        viewModelScope.launch {
            expenseRepository.restore(expense).onFailure { _effects.send(HistoryEffect.Failed) }
        }
    }
}
