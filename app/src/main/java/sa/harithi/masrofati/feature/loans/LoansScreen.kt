package sa.harithi.masrofati.feature.loans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import sa.harithi.masrofati.core.common.Money
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.model.Loan
import sa.harithi.masrofati.ui.components.ErrorState
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.MessageState
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.components.shortDate
import sa.harithi.masrofati.ui.theme.Spacing

/** شاشة قسم من نوع «متابعة مبالغ». قسم السلف يستخدم عبارات السلف، والأقسام الأخرى عبارات عامة. */
@Composable
fun LoansScreen(
    sectionId: Long,
    title: String,
    isLoans: Boolean,
    onBack: () -> Unit,
    onOpenLoan: (Long) -> Unit,
    viewModel: LoansViewModel = hiltViewModel(),
) {
    LaunchedEffect(sectionId) { viewModel.start(sectionId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var showAdd by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    LoansEffect.EntryAdded -> { showAdd = false }
                    is LoansEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.message))
                }
            }
        }
    }

    LoansContent(
        state = state,
        title = title,
        isLoans = isLoans,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onAddLoan = { showAdd = true },
        onOpenLoan = onOpenLoan,
        onFilterChange = viewModel::onFilterChange,
        onRetry = viewModel::onRetry,
    )

    if (showAdd) {
        AddEntryDialog(
            isLoans = isLoans,
            suggestions = (state as? LoansUiState.Content)?.personSuggestions.orEmpty(),
            onDismiss = { showAdd = false },
            onConfirm = viewModel::onAddEntry,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoansContent(
    state: LoansUiState,
    title: String,
    isLoans: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onAddLoan: () -> Unit,
    onOpenLoan: (Long) -> Unit,
    onFilterChange: (LoanFilter) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val addLabel = stringResource(if (isLoans) R.string.add_loan else R.string.tracking_add)
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddLoan,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(addLabel) },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (state) {
            LoansUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            LoansUiState.Error -> ErrorState(onRetry, Modifier.fillMaxSize().padding(innerPadding))
            is LoansUiState.Content -> if (!state.hasAnyLoans) {
                MessageState(
                    icon = if (isLoans) R.drawable.ic_handshake else R.drawable.ic_account_balance,
                    title = stringResource(if (isLoans) R.string.loans_empty_title else R.string.tracking_empty_title),
                    message = stringResource(if (isLoans) R.string.loans_empty_message else R.string.tracking_empty_message),
                    actionLabel = addLabel,
                    onAction = onAddLoan,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            } else {
                LoansList(state, innerPadding, onOpenLoan, onFilterChange, Modifier.fillMaxSize().consumeWindowInsets(innerPadding))
            }
        }
    }
}

/** نافذة إضافة سريعة: الشخص أو الجهة، والمبلغ، وملاحظة (بتاريخ اليوم). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEntryDialog(
    isLoans: Boolean,
    suggestions: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (person: String, amount: String, note: String) -> Unit,
) {
    var person by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val valid = person.isNotBlank() && Money.parseToHalalas(amount) != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isLoans) R.string.add_loan else R.string.tracking_add)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it.take(60) },
                    label = { Text(stringResource(if (isLoans) R.string.loan_person else R.string.tracking_person)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (suggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        suggestions.forEach { name ->
                            SuggestionChip(onClick = { person = name }, label = { Text(name) })
                        }
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' || it == '٫' || it == ',' }.take(12) },
                    label = { Text(stringResource(R.string.amount)) },
                    suffix = { Text(stringResource(R.string.currency_short)) },
                    singleLine = true,
                    isError = amount.isNotBlank() && Money.parseToHalalas(amount) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(stringResource(R.string.note_optional)) },
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                Text(
                    stringResource(R.string.repayment_today_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(person, amount, note) }, enabled = valid) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun LoansList(
    state: LoansUiState.Content,
    contentPadding: PaddingValues,
    onOpenLoan: (Long) -> Unit,
    onFilterChange: (LoanFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        val itemModifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = Spacing.md)
        item(key = "summary") { LoansSummary(state, itemModifier) }

        if (state.people.size > 1) {
            item(key = "people") {
                Column(itemModifier) {
                    Text(stringResource(R.string.loans_by_person), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(Spacing.xs))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        items(state.people, key = { it.name }) { person ->
                            OutlinedCard {
                                Column(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
                                    Text(person.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    Text(money(person.remaining), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "filters") {
            Row(itemModifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                LoanFilter.entries.forEach { f ->
                    FilterChip(
                        selected = state.filter == f,
                        onClick = { onFilterChange(f) },
                        label = {
                            Text(
                                stringResource(
                                    when (f) {
                                        LoanFilter.OPEN -> R.string.loans_filter_open
                                        LoanFilter.SETTLED -> R.string.loans_filter_settled
                                        LoanFilter.ALL -> R.string.loans_filter_all
                                    },
                                ),
                            )
                        },
                    )
                }
            }
        }

        if (state.loans.isEmpty()) {
            item(key = "empty_filter") {
                MessageState(
                    icon = R.drawable.ic_done_all,
                    title = stringResource(R.string.loans_none_in_filter),
                    message = "",
                    modifier = itemModifier,
                )
            }
        }
        items(state.loans, key = { it.id }) { loan ->
            LoanCard(loan, onClick = { onOpenLoan(loan.id) }, modifier = itemModifier.animateItem())
        }
    }
}

@Composable
private fun LoansSummary(state: LoansUiState.Content, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(stringResource(R.string.loans_remaining_total), style = MaterialTheme.typography.labelLarge)
            Text(money(state.totalRemaining), style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(Spacing.sm))
            Row {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.loans_total_lent), style = MaterialTheme.typography.labelMedium)
                    Text(money(state.totalLent), style = MaterialTheme.typography.titleSmall)
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.loans_total_repaid), style = MaterialTheme.typography.labelMedium)
                    Text(money(state.totalRepaid), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
fun LoanCard(loan: Loan, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_person), contentDescription = null)
                Column(Modifier.weight(1f).padding(horizontal = Spacing.sm)) {
                    Text(
                        loan.personName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        shortDate(loan.date),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(money(loan.amount), style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(Spacing.sm))
            LinearProgressIndicator(
                progress = { loan.progress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                text = if (loan.isSettled) {
                    stringResource(R.string.loan_settled)
                } else {
                    stringResource(R.string.loan_remaining_value, money(loan.remaining)) +
                        if (loan.repayments.isNotEmpty()) {
                            " · " + pluralStringResource(R.plurals.repayments_count, loan.repayments.size, loan.repayments.size)
                        } else {
                            ""
                        }
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (loan.isSettled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
