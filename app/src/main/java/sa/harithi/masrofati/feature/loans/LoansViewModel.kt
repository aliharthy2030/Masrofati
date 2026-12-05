package sa.harithi.masrofati.feature.loans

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
import sa.harithi.masrofati.core.common.Money
import sa.harithi.masrofati.core.common.TimeProvider
import sa.harithi.masrofati.core.data.LoanRepository
import sa.harithi.masrofati.core.data.RepaymentExceedsRemainingException
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.core.model.Loan

enum class LoanFilter { OPEN, SETTLED, ALL }

/** ملخص السلف حسب الشخص: مجموع ما أُعطي له وما تبقى عليه. */
data class PersonSummary(val name: String, val remaining: Long, val loansCount: Int)

sealed interface LoansUiState {
    data object Loading : LoansUiState
    data object Error : LoansUiState
    data class Content(
        val filter: LoanFilter,
        val loans: List<Loan>,
        val totalLent: Long,
        val totalRepaid: Long,
        val totalRemaining: Long,
        val people: List<PersonSummary>,
        val hasAnyLoans: Boolean,
        val personSuggestions: List<String> = emptyList(),
    ) : LoansUiState
}

internal fun summarizePeople(loans: List<Loan>): List<PersonSummary> =
    loans.filterNot { it.isSettled }
        .groupBy { it.personName.trim() }
        .map { (name, list) -> PersonSummary(name, list.sumOf { it.remaining }, list.size) }
        .sortedByDescending { it.remaining }

sealed interface LoansEffect {
    data object EntryAdded : LoansEffect
    data class ShowMessage(@StringRes val message: Int) : LoansEffect
}

/** قائمة أي قسم من نوع «متابعة مبالغ» (السلف أو غيره)؛ يُحدَّد القسم بـ start(sectionId). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LoansViewModel @Inject constructor(
    private val repository: LoanRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val sectionId = MutableStateFlow(DEFAULT_LOANS_SECTION_ID)
    private val filter = MutableStateFlow(LoanFilter.OPEN)
    private val retry = MutableStateFlow(0)

    private val _effects = Channel<LoansEffect>(Channel.BUFFERED)
    val effects: Flow<LoansEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<LoansUiState> = retry
        .flatMapLatest {
            combine(repository.loans, filter, sectionId) { all, f, section ->
                val loans = all.filter { it.sectionId == section }
                LoansUiState.Content(
                    filter = f,
                    loans = when (f) {
                        LoanFilter.OPEN -> loans.filterNot { it.isSettled }
                        LoanFilter.SETTLED -> loans.filter { it.isSettled }
                        LoanFilter.ALL -> loans
                    },
                    totalLent = loans.sumOf { it.amount },
                    totalRepaid = loans.sumOf { it.repaid },
                    totalRemaining = loans.sumOf { it.remaining },
                    people = summarizePeople(loans),
                    hasAnyLoans = loans.isNotEmpty(),
                    personSuggestions = all.map { it.personName }.distinct().take(8),
                ) as LoansUiState
            }.catch { emit(LoansUiState.Error) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoansUiState.Loading)

    fun start(id: Long) {
        sectionId.value = id
    }

    fun onFilterChange(value: LoanFilter) = filter.update { value }

    fun onRetry() = retry.update { it + 1 }

    /** إضافة مبلغ جديد في القسم الحالي. */
    fun onAddEntry(person: String, amountText: String, note: String) {
        val amount = Money.parseToHalalas(amountText)
        if (amount == null || person.isBlank()) {
            viewModelScope.launch { _effects.send(LoansEffect.ShowMessage(R.string.amount_error)) }
            return
        }
        viewModelScope.launch {
            repository.addLoan(person, amount, note, time.today(), sectionId.value)
                .onSuccess { _effects.send(LoansEffect.EntryAdded) }
                .onFailure { _effects.send(LoansEffect.ShowMessage(R.string.error_generic)) }
        }
    }
}

// ───────────── تفاصيل السلفة ─────────────

sealed interface LoanDetailUiState {
    data object Loading : LoanDetailUiState
    data object NotFound : LoanDetailUiState
    data class Content(val loan: Loan, val today: LocalDate) : LoanDetailUiState
}

sealed interface LoanDetailEffect {
    data class ShowMessage(@StringRes val message: Int) : LoanDetailEffect
    data object Closed : LoanDetailEffect
    data object RepaymentSaved : LoanDetailEffect
}

@HiltViewModel
class LoanDetailViewModel @Inject constructor(
    private val repository: LoanRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val loanId = MutableStateFlow<Long?>(null)

    private val _effects = Channel<LoanDetailEffect>(Channel.BUFFERED)
    val effects: Flow<LoanDetailEffect> = _effects.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<LoanDetailUiState> = loanId
        .filterNotNull()
        .flatMapLatest { id ->
            repository.loans.map { loans ->
                val loan = loans.firstOrNull { it.id == id }
                if (loan == null) LoanDetailUiState.NotFound else LoanDetailUiState.Content(loan, time.today())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoanDetailUiState.Loading)

    fun start(id: Long) {
        loanId.value = id
    }

    /** عند النجاح يُرسل RepaymentSaved فتُغلق الشاشة نافذة الإدخال. */
    fun onAddRepayment(amountText: String, date: LocalDate) {
        val id = loanId.value ?: return
        val amount = Money.parseToHalalas(amountText)
        if (amount == null) {
            viewModelScope.launch { _effects.send(LoanDetailEffect.ShowMessage(R.string.amount_error)) }
            return
        }
        viewModelScope.launch {
            repository.addRepayment(id, amount, date)
                .onSuccess {
                    _effects.send(LoanDetailEffect.RepaymentSaved)
                    _effects.send(LoanDetailEffect.ShowMessage(R.string.repayment_added))
                }
                .onFailure { e ->
                    val msg = if (e is RepaymentExceedsRemainingException) R.string.repayment_exceeds else R.string.error_generic
                    _effects.send(LoanDetailEffect.ShowMessage(msg))
                }
        }
    }

    fun onSettleFully() {
        val state = uiState.value as? LoanDetailUiState.Content ?: return
        if (state.loan.remaining <= 0) return
        viewModelScope.launch {
            repository.addRepayment(state.loan.id, state.loan.remaining, time.today())
                .onSuccess { _effects.send(LoanDetailEffect.ShowMessage(R.string.loan_settled_message)) }
                .onFailure { _effects.send(LoanDetailEffect.ShowMessage(R.string.error_generic)) }
        }
    }

    fun onDeleteRepayment(id: Long) {
        viewModelScope.launch {
            repository.deleteRepayment(id).onFailure { _effects.send(LoanDetailEffect.ShowMessage(R.string.error_generic)) }
        }
    }

    fun onDeleteLoan() {
        val id = loanId.value ?: return
        viewModelScope.launch {
            repository.deleteLoan(id)
                .onSuccess { _effects.send(LoanDetailEffect.Closed) }
                .onFailure { _effects.send(LoanDetailEffect.ShowMessage(R.string.error_generic)) }
        }
    }
}
