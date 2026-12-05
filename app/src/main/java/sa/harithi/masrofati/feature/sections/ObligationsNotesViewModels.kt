package sa.harithi.masrofati.feature.sections

import androidx.annotation.StringRes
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.Money
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.data.CategoryRepository
import sa.harithi.masrofati.core.data.NoteRepository
import sa.harithi.masrofati.core.data.ObligationRepository
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.FinanceNote
import sa.harithi.masrofati.core.model.Obligation

sealed interface SectionItemsEffect {
    data object Saved : SectionItemsEffect
    data class ShowMessage(@StringRes val message: Int) : SectionItemsEffect
}

// ───────────── الالتزامات ─────────────

sealed interface ObligationsUiState {
    data object Loading : ObligationsUiState
    data object Error : ObligationsUiState
    data class Content(
        val today: LocalDate,
        val overdue: List<Obligation>,
        val upcoming: List<Obligation>,
        val paid: List<Obligation>,
        val unpaidTotal: Long,
        val dueIn30Days: Long,
        /** تصنيفات المصروفات المتاحة لتسجيل الدفعة مصروفًا (بلا تصنيف السلف). */
        val categories: List<Category>,
    ) : ObligationsUiState {
        val isEmpty: Boolean get() = overdue.isEmpty() && upcoming.isEmpty() && paid.isEmpty()
    }
}

internal fun splitObligations(items: List<Obligation>, today: LocalDate): Triple<List<Obligation>, List<Obligation>, List<Obligation>> {
    val unpaid = items.filterNot { it.isPaid }.sortedBy { it.dueDate }
    return Triple(
        unpaid.filter { it.isOverdue(today) },
        unpaid.filterNot { it.isOverdue(today) },
        items.filter { it.isPaid }.sortedByDescending { it.paidDate ?: it.dueDate }.take(30),
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ObligationsViewModel @Inject constructor(
    private val repository: ObligationRepository,
    categoryRepository: CategoryRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val sectionId = MutableStateFlow<Long?>(null)

    private val _effects = Channel<SectionItemsEffect>(Channel.BUFFERED)
    val effects: Flow<SectionItemsEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<ObligationsUiState> = sectionId
        .filterNotNull()
        .flatMapLatest { id ->
            combine(repository.obligations, categoryRepository.categories) { all, categories ->
                val today = time.today()
                val items = all.filter { it.sectionId == id }
                val (overdue, upcoming, paid) = splitObligations(items, today)
                ObligationsUiState.Content(
                    today = today,
                    overdue = overdue,
                    upcoming = upcoming,
                    paid = paid,
                    unpaidTotal = (overdue + upcoming).sumOf { it.amount },
                    dueIn30Days = (overdue + upcoming).filter { it.daysUntilDue(today) <= 30 }.sumOf { it.amount },
                    categories = categories.filter { it.kind != CategoryKind.LOAN },
                ) as ObligationsUiState
            }.catch { emit(ObligationsUiState.Error) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ObligationsUiState.Loading)

    fun start(id: Long) {
        sectionId.value = id
    }

    /** إضافة (id = 0) أو تعديل التزام. */
    fun onSave(id: Long, title: String, amountText: String, dueDate: LocalDate, recurring: Boolean, note: String) {
        val section = sectionId.value ?: return
        val amount = Money.parseToHalalas(amountText)
        if (amount == null || title.isBlank()) {
            viewModelScope.launch { _effects.send(SectionItemsEffect.ShowMessage(R.string.amount_error)) }
            return
        }
        viewModelScope.launch {
            val existing = (uiState.value as? ObligationsUiState.Content)
                ?.let { it.overdue + it.upcoming + it.paid }
                ?.firstOrNull { it.id == id }
            val result = if (existing == null) {
                repository.add(section, title, amount, dueDate, recurring, note).map { }
            } else {
                repository.update(
                    existing.copy(title = title, amount = amount, dueDate = dueDate, recurringMonthly = recurring, note = note),
                )
            }
            result
                .onSuccess { _effects.send(SectionItemsEffect.Saved) }
                .onFailure { _effects.send(SectionItemsEffect.ShowMessage(R.string.error_generic)) }
        }
    }

    fun onMarkPaid(id: Long, expenseCategoryId: Long?) {
        viewModelScope.launch {
            repository.markPaid(id, time.today(), expenseCategoryId)
                .onSuccess {
                    _effects.send(SectionItemsEffect.Saved)
                    _effects.send(SectionItemsEffect.ShowMessage(R.string.obligation_paid_message))
                }
                .onFailure { _effects.send(SectionItemsEffect.ShowMessage(R.string.error_generic)) }
        }
    }

    fun onMarkUnpaid(id: Long) {
        viewModelScope.launch {
            repository.markUnpaid(id).onFailure { _effects.send(SectionItemsEffect.ShowMessage(R.string.error_generic)) }
        }
    }

    fun onDelete(id: Long) {
        viewModelScope.launch {
            repository.delete(id)
                .onSuccess { _effects.send(SectionItemsEffect.Saved) }
                .onFailure { _effects.send(SectionItemsEffect.ShowMessage(R.string.error_generic)) }
        }
    }
}

// ───────────── الملاحظات المالية ─────────────

sealed interface NotesUiState {
    data object Loading : NotesUiState
    data object Error : NotesUiState
    data class Content(val notes: List<FinanceNote>, val total: Long) : NotesUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repository: NoteRepository,
) : ViewModel() {

    private val sectionId = MutableStateFlow<Long?>(null)

    private val _effects = Channel<SectionItemsEffect>(Channel.BUFFERED)
    val effects: Flow<SectionItemsEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<NotesUiState> = sectionId
        .filterNotNull()
        .flatMapLatest { id ->
            combine(repository.notes, sectionId) { all, _ ->
                val notes = all.filter { it.sectionId == id }
                NotesUiState.Content(notes, notes.sumOf { it.amount }) as NotesUiState
            }.catch { emit(NotesUiState.Error) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState.Loading)

    fun start(id: Long) {
        sectionId.value = id
    }

    /** المبلغ اختياري: نص فارغ = بلا مبلغ. */
    fun onSave(id: Long, title: String, body: String, amountText: String) {
        val section = sectionId.value ?: return
        val amount = if (amountText.isBlank()) 0L else Money.parseToHalalas(amountText)
        if (amount == null || (title.isBlank() && body.isBlank())) {
            viewModelScope.launch { _effects.send(SectionItemsEffect.ShowMessage(R.string.note_error)) }
            return
        }
        viewModelScope.launch {
            repository.save(FinanceNote(id, section, title, body, amount, 0))
                .onSuccess { _effects.send(SectionItemsEffect.Saved) }
                .onFailure { _effects.send(SectionItemsEffect.ShowMessage(R.string.error_generic)) }
        }
    }

    fun onDelete(id: Long) {
        viewModelScope.launch {
            repository.delete(id)
                .onSuccess { _effects.send(SectionItemsEffect.Saved) }
                .onFailure { _effects.send(SectionItemsEffect.ShowMessage(R.string.error_generic)) }
        }
    }
}
