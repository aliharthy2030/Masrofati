package sa.harithi.masrofati.feature.add

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.Money
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.data.CategoryRepository
import sa.harithi.masrofati.core.data.ExpenseRepository
import sa.harithi.masrofati.core.data.LoanRepository
import sa.harithi.masrofati.core.datastore.SettingsRepository
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.core.model.Expense

sealed interface AddUiState {
    data object Loading : AddUiState
    data object NotFound : AddUiState
    data class Form(
        val editing: Expense?,
        val categories: List<Category>,
        val amountText: String,
        val categoryId: Long?,
        val note: String,
        val date: LocalDate,
        val today: LocalDate,
        val personName: String,
        val personSuggestions: List<String>,
        val isSaving: Boolean = false,
        val showErrors: Boolean = false,
    ) : AddUiState {
        val isEdit: Boolean get() = editing != null
        val selectedCategory: Category? get() = categories.firstOrNull { it.id == categoryId }
        val isLoan: Boolean get() = selectedCategory?.kind == CategoryKind.LOAN
        val amount: Long? get() = Money.parseToHalalas(amountText)
        val amountInvalid: Boolean get() = amountText.isNotBlank() && amount == null
        val personMissing: Boolean get() = isLoan && personName.isBlank()
        val canSave: Boolean get() = amount != null && selectedCategory != null && !personMissing && !isSaving
    }
}

sealed interface AddEffect {
    data object Done : AddEffect
    data class ShowMessage(@StringRes val message: Int) : AddEffect
}

const val MAX_NOTE_LENGTH = 200
const val MAX_PERSON_LENGTH = 60
private const val MAX_AMOUNT_CHARS = 12

@HiltViewModel
class AddExpenseViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val expenseRepository: ExpenseRepository,
    private val loanRepository: LoanRepository,
    private val settingsRepository: SettingsRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow<AddUiState>(AddUiState.Loading)
    val uiState: StateFlow<AddUiState> = _uiState.asStateFlow()

    private val _effects = Channel<AddEffect>(Channel.BUFFERED)
    val effects: Flow<AddEffect> = _effects.receiveAsFlow()

    private var started = false

    /** يُستدعى مرة واحدة من الشاشة بوسائط المسار. [expenseId] = 0 لإضافة جديدة. */
    fun start(expenseId: Long, startAsLoan: Boolean) {
        if (started) return
        started = true
        viewModelScope.launch {
            val today = time.today()
            val allCategories = categoryRepository.categories.first()
            val settings = settingsRepository.settings.first()
            val people = loanRepository.loans.first().filter { it.sectionId == DEFAULT_LOANS_SECTION_ID }.map { it.personName }.distinct().take(MAX_SUGGESTIONS)

            if (expenseId != 0L) {
                val expense = expenseRepository.get(expenseId).getOrNull()
                if (expense == null) {
                    _uiState.value = AddUiState.NotFound
                    return@launch
                }
                _uiState.value = AddUiState.Form(
                    editing = expense,
                    // لا يمكن تحويل مصروف قائم إلى سلفة.
                    categories = allCategories.filter { it.kind != CategoryKind.LOAN },
                    amountText = Money.toEditableText(expense.amount),
                    categoryId = expense.categoryId,
                    note = expense.note,
                    date = expense.date,
                    today = today,
                    personName = "",
                    personSuggestions = people,
                )
            } else {
                val initialCategory = when {
                    startAsLoan -> allCategories.firstOrNull { it.kind == CategoryKind.LOAN }
                    else -> allCategories.firstOrNull { it.id == settings.lastCategoryId && it.kind != CategoryKind.LOAN }
                        ?: allCategories.firstOrNull()
                }
                _uiState.value = AddUiState.Form(
                    editing = null,
                    categories = allCategories,
                    amountText = "",
                    categoryId = initialCategory?.id,
                    note = "",
                    date = today,
                    today = today,
                    personName = "",
                    personSuggestions = people,
                )
            }
        }
    }

    private fun updateForm(transform: (AddUiState.Form) -> AddUiState.Form) {
        _uiState.update { current -> if (current is AddUiState.Form) transform(current) else current }
    }

    fun onAmountChange(text: String) = updateForm { form ->
        val allowed = text.filter { it.isDigit() || it == '.' || it == '٫' || it == ',' }.take(MAX_AMOUNT_CHARS)
        form.copy(amountText = allowed)
    }

    fun onCategorySelect(id: Long) = updateForm { it.copy(categoryId = id) }

    fun onNoteChange(text: String) = updateForm { it.copy(note = text.take(MAX_NOTE_LENGTH)) }

    /** رقاقة الاقتراح تملأ الملاحظة، أو تضيفها لما كُتب مسبقًا. */
    fun onHintClick(hint: String) = updateForm { form ->
        val note = if (form.note.isBlank()) hint else "${form.note.trim()}، $hint"
        form.copy(note = note.take(MAX_NOTE_LENGTH))
    }

    fun onPersonChange(text: String) = updateForm { it.copy(personName = text.take(MAX_PERSON_LENGTH)) }

    fun onDateChange(date: LocalDate) = updateForm { it.copy(date = date) }

    fun onSave() {
        val form = _uiState.value as? AddUiState.Form ?: return
        if (!form.canSave) {
            updateForm { it.copy(showErrors = true) }
            return
        }
        val amount = form.amount ?: return
        val category = form.selectedCategory ?: return
        updateForm { it.copy(isSaving = true) }
        viewModelScope.launch {
            val result: Result<*> = when {
                form.editing != null -> expenseRepository.update(
                    form.editing.copy(amount = amount, categoryId = category.id, note = form.note, date = form.date),
                )
                category.kind == CategoryKind.LOAN ->
                    loanRepository.addLoan(form.personName, amount, form.note, form.date)
                else -> expenseRepository.add(amount, category.id, form.note, form.date)
            }
            result
                .onSuccess {
                    if (form.editing == null && category.kind != CategoryKind.LOAN) {
                        settingsRepository.setLastCategory(category.id)
                    }
                    _effects.send(AddEffect.Done)
                }
                .onFailure {
                    updateForm { it.copy(isSaving = false) }
                    _effects.send(AddEffect.ShowMessage(R.string.error_generic))
                }
        }
    }

    fun onDelete() {
        val form = _uiState.value as? AddUiState.Form ?: return
        val expense = form.editing ?: return
        viewModelScope.launch {
            expenseRepository.delete(expense.id)
                .onSuccess { _effects.send(AddEffect.Done) }
                .onFailure { _effects.send(AddEffect.ShowMessage(R.string.error_generic)) }
        }
    }

    private companion object {
        const val MAX_SUGGESTIONS = 8
    }
}
