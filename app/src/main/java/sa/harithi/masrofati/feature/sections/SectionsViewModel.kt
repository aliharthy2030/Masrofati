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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.data.LoanRepository
import sa.harithi.masrofati.core.data.NoteRepository
import sa.harithi.masrofati.core.data.ObligationRepository
import sa.harithi.masrofati.core.data.SectionRepository
import sa.harithi.masrofati.core.model.FinanceNote
import sa.harithi.masrofati.core.model.Loan
import sa.harithi.masrofati.core.model.Obligation
import sa.harithi.masrofati.core.model.Section
import sa.harithi.masrofati.core.model.SectionType

/** ملخص قسم في القائمة الرئيسية للأقسام. */
data class SectionSummary(
    val section: Section,
    /** المتبقي (متابعة المبالغ) أو غير المدفوع (الالتزامات) أو مجموع المبالغ (الملاحظات). */
    val amount: Long,
    /** عدد العناصر المفتوحة (أو عدد الملاحظات). */
    val count: Int,
    /** عدد الالتزامات المتأخرة. */
    val overdue: Int,
    /** أقرب استحقاق غير مدفوع. */
    val nextDue: LocalDate?,
)

internal fun summarize(
    sections: List<Section>,
    loans: List<Loan>,
    obligations: List<Obligation>,
    notes: List<FinanceNote>,
    today: LocalDate,
): List<SectionSummary> = sections.map { section ->
    when (section.type) {
        SectionType.TRACKING -> {
            val open = loans.filter { it.sectionId == section.id && !it.isSettled }
            SectionSummary(section, open.sumOf { it.remaining }, open.size, 0, null)
        }
        SectionType.OBLIGATIONS -> {
            val unpaid = obligations.filter { it.sectionId == section.id && !it.isPaid }
            SectionSummary(
                section = section,
                amount = unpaid.sumOf { it.amount },
                count = unpaid.size,
                overdue = unpaid.count { it.isOverdue(today) },
                nextDue = unpaid.minOfOrNull { it.dueDate },
            )
        }
        SectionType.NOTES -> {
            val list = notes.filter { it.sectionId == section.id }
            SectionSummary(section, list.sumOf { it.amount }, list.size, 0, null)
        }
    }
}

/** حالة نافذة إنشاء قسم أو تعديله. */
data class SectionEditor(
    val original: Section?,
    val name: String = original?.name.orEmpty(),
    val type: SectionType = original?.type ?: SectionType.TRACKING,
    val iconKey: String = original?.iconKey ?: "payments",
    val colorIndex: Int = original?.colorIndex ?: 3,
    val confirmDelete: Boolean = false,
) {
    val canSave: Boolean get() = name.isNotBlank()
}

sealed interface SectionsUiState {
    data object Loading : SectionsUiState
    data object Error : SectionsUiState
    data class Content(val today: LocalDate, val items: List<SectionSummary>, val editor: SectionEditor?) : SectionsUiState
}

sealed interface SectionsEffect {
    data class ShowMessage(@StringRes val message: Int) : SectionsEffect
}

@HiltViewModel
class SectionsViewModel @Inject constructor(
    private val sectionRepository: SectionRepository,
    loanRepository: LoanRepository,
    obligationRepository: ObligationRepository,
    noteRepository: NoteRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val editor = MutableStateFlow<SectionEditor?>(null)

    private val _effects = Channel<SectionsEffect>(Channel.BUFFERED)
    val effects: Flow<SectionsEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<SectionsUiState> = combine(
        sectionRepository.sections,
        loanRepository.loans,
        obligationRepository.obligations,
        noteRepository.notes,
        editor,
    ) { sections, loans, obligations, notes, ed ->
        val today = time.today()
        SectionsUiState.Content(today, summarize(sections, loans, obligations, notes, today), ed) as SectionsUiState
    }
        .catch { emit(SectionsUiState.Error) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SectionsUiState.Loading)

    fun onAdd() = editor.update { SectionEditor(original = null) }

    fun onEdit(section: Section) = editor.update { SectionEditor(original = section) }

    fun onDismissEditor() = editor.update { null }

    fun onEditorChange(transform: (SectionEditor) -> SectionEditor) = editor.update { it?.let(transform) }

    fun onSave() {
        val ed = editor.value ?: return
        if (!ed.canSave) return
        viewModelScope.launch {
            val result = if (ed.original == null) {
                sectionRepository.add(ed.name, ed.type, ed.iconKey, ed.colorIndex)
            } else {
                sectionRepository.update(ed.original.copy(name = ed.name, iconKey = ed.iconKey, colorIndex = ed.colorIndex))
            }
            result
                .onSuccess { editor.update { null } }
                .onFailure { _effects.send(SectionsEffect.ShowMessage(R.string.error_generic)) }
        }
    }

    fun onDelete() {
        val section = editor.value?.original ?: return
        viewModelScope.launch {
            sectionRepository.delete(section.id)
                .onSuccess {
                    editor.update { null }
                    _effects.send(SectionsEffect.ShowMessage(R.string.section_deleted))
                }
                .onFailure { _effects.send(SectionsEffect.ShowMessage(R.string.error_generic)) }
        }
    }
}

// ───────────── شاشة القسم: تحدد نوعه ثم تعرض المحتوى المناسب ─────────────

sealed interface SectionDetailUiState {
    data object Loading : SectionDetailUiState
    data object NotFound : SectionDetailUiState
    data class Content(val section: Section) : SectionDetailUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SectionDetailViewModel @Inject constructor(
    sectionRepository: SectionRepository,
) : ViewModel() {
    private val sectionId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<SectionDetailUiState> = sectionId
        .filterNotNull()
        .flatMapLatest { id ->
            sectionRepository.sections.map { list ->
                list.firstOrNull { it.id == id }?.let { SectionDetailUiState.Content(it) } ?: SectionDetailUiState.NotFound
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SectionDetailUiState.Loading)

    fun start(id: Long) {
        sectionId.value = id
    }
}
