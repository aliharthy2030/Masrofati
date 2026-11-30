package sa.harithi.masrofati.feature.categories

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.Money
import sa.harithi.masrofati.core.data.CategoryRepository
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.ui.theme.CategoryIconKeys

/** حالة نافذة إضافة/تعديل التصنيف. */
data class CategoryEditor(
    val original: Category?,
    val name: String = original?.name.orEmpty(),
    val hints: String = original?.hints?.joinToString("، ").orEmpty(),
    val iconKey: String = original?.iconKey ?: CategoryIconKeys.first(),
    val colorIndex: Int = original?.colorIndex ?: 0,
    val budgetText: String = original?.monthlyBudget?.takeIf { it > 0 }?.let(Money::toEditableText).orEmpty(),
    val confirmDelete: Boolean = false,
) {
    val budget: Long? get() = if (budgetText.isBlank()) 0L else Money.parseToHalalas(budgetText)
    val canSave: Boolean get() = name.isNotBlank() && budget != null
}

sealed interface CategoriesUiState {
    data object Loading : CategoriesUiState
    data object Error : CategoriesUiState
    data class Content(val categories: List<Category>, val editor: CategoryEditor?) : CategoriesUiState
}

sealed interface CategoriesEffect {
    data class ShowMessage(@StringRes val message: Int) : CategoriesEffect
}

/** يفصل الأمثلة بالفاصلة العربية أو اللاتينية أو السطر الجديد. */
internal fun parseHints(text: String): List<String> =
    text.split('،', ',', '\n', '|').map(String::trim).filter(String::isNotEmpty).distinct().take(12)

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val repository: CategoryRepository,
) : ViewModel() {

    private val editor = MutableStateFlow<CategoryEditor?>(null)

    private val _effects = Channel<CategoriesEffect>(Channel.BUFFERED)
    val effects: Flow<CategoriesEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<CategoriesUiState> = combine(repository.categories, editor) { list, ed ->
        CategoriesUiState.Content(list, ed) as CategoriesUiState
    }
        .catch { emit(CategoriesUiState.Error) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState.Loading)

    fun onAdd() = editor.update { CategoryEditor(original = null) }

    fun onEdit(category: Category) = editor.update { CategoryEditor(original = category) }

    fun onDismissEditor() = editor.update { null }

    fun onEditorChange(transform: (CategoryEditor) -> CategoryEditor) = editor.update { it?.let(transform) }

    fun onSave() {
        val ed = editor.value ?: return
        val budget = ed.budget ?: return
        if (!ed.canSave) return
        viewModelScope.launch {
            val result = if (ed.original == null) {
                repository.add(ed.name, ed.iconKey, ed.colorIndex, parseHints(ed.hints), budget)
            } else {
                repository.update(
                    ed.original.copy(
                        name = ed.name,
                        iconKey = ed.iconKey,
                        colorIndex = ed.colorIndex,
                        hints = parseHints(ed.hints),
                        monthlyBudget = budget,
                    ),
                )
            }
            result
                .onSuccess { editor.update { null } }
                .onFailure { _effects.send(CategoriesEffect.ShowMessage(R.string.error_generic)) }
        }
    }

    fun onDelete() {
        val category = editor.value?.original ?: return
        viewModelScope.launch {
            repository.delete(category.id)
                .onSuccess {
                    editor.update { null }
                    _effects.send(CategoriesEffect.ShowMessage(R.string.category_deleted))
                }
                .onFailure { _effects.send(CategoriesEffect.ShowMessage(R.string.error_generic)) }
        }
    }
}
