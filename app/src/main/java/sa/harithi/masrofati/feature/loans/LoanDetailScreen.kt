package sa.harithi.masrofati.feature.loans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.time.LocalDate
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.Money
import sa.harithi.masrofati.core.model.Loan
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.MessageState
import sa.harithi.masrofati.ui.components.SectionHeader
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.components.shortDate
import sa.harithi.masrofati.ui.theme.Spacing

@Composable
fun LoanDetailScreen(
    loanId: Long,
    onBack: () -> Unit,
    viewModel: LoanDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(loanId) { viewModel.start(loanId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var showRepaymentDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    LoanDetailEffect.Closed -> onBack()
                    LoanDetailEffect.RepaymentSaved -> { showRepaymentDialog = false }
                    is LoanDetailEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.message))
                }
            }
        }
    }

    LoanDetailContent(
        state = state,
        snackbarHostState = snackbarHostState,
        showRepaymentDialog = showRepaymentDialog,
        onShowRepaymentDialog = { showRepaymentDialog = it },
        onBack = onBack,
        onAddRepayment = { amount -> viewModel.onAddRepayment(amount, (state as? LoanDetailUiState.Content)?.today ?: LocalDate.now()) },
        onSettleFully = viewModel::onSettleFully,
        onDeleteRepayment = viewModel::onDeleteRepayment,
        onDeleteLoan = viewModel::onDeleteLoan,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailContent(
    state: LoanDetailUiState,
    snackbarHostState: SnackbarHostState,
    showRepaymentDialog: Boolean,
    onShowRepaymentDialog: (Boolean) -> Unit,
    onBack: () -> Unit,
    onAddRepayment: (String) -> Unit,
    onSettleFully: () -> Unit,
    onDeleteRepayment: (Long) -> Unit,
    onDeleteLoan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val loan = (state as? LoanDetailUiState.Content)?.loan

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(loan?.personName ?: stringResource(R.string.loan_details)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    if (loan != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_loan))
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (state) {
            LoanDetailUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            LoanDetailUiState.NotFound -> MessageState(
                icon = R.drawable.ic_warning,
                title = stringResource(R.string.not_found_title),
                message = stringResource(R.string.not_found_message),
                actionLabel = stringResource(R.string.back),
                onAction = onBack,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            )
            is LoanDetailUiState.Content -> LazyColumn(
                modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding() + Spacing.lg,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val itemModifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                item(key = "header") {
                    LoanHeader(state.loan, itemModifier.padding(Spacing.md))
                }
                if (!state.loan.isSettled) {
                    item(key = "actions") {
                        Row(
                            itemModifier.padding(horizontal = Spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            FilledTonalButton(
                                onClick = { onShowRepaymentDialog(true) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text(stringResource(R.string.add_repayment)) }
                            OutlinedButton(
                                onClick = onSettleFully,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) { Text(stringResource(R.string.settle_fully)) }
                        }
                    }
                }
                item(key = "rep_header") { SectionHeader(stringResource(R.string.repayments), itemModifier) }
                if (state.loan.repayments.isEmpty()) {
                    item(key = "rep_empty") {
                        Text(
                            stringResource(R.string.repayments_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = itemModifier.padding(horizontal = Spacing.md),
                        )
                    }
                }
                items(state.loan.repayments.reversed(), key = { it.id }) { repayment ->
                    Row(
                        itemModifier.heightIn(min = 56.dp).padding(start = Spacing.md, end = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            shortDate(repayment.date),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(horizontal = Spacing.md),
                        )
                        Text(money(repayment.amount), style = MaterialTheme.typography.titleSmall)
                        IconButton(onClick = { onDeleteRepayment(repayment.id) }) {
                            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_repayment))
                        }
                    }
                }
            }
        }
    }

    if (showRepaymentDialog && loan != null) {
        RepaymentDialog(
            remaining = loan.remaining,
            onDismiss = { onShowRepaymentDialog(false) },
            onConfirm = onAddRepayment,
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_loan)) },
            text = { Text(stringResource(R.string.delete_loan_message)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDeleteLoan() }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun LoanHeader(loan: Loan, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(stringResource(R.string.loan_amount_on_date, shortDate(loan.date)), style = MaterialTheme.typography.labelLarge)
            Text(money(loan.amount), style = MaterialTheme.typography.headlineMedium)
            if (loan.note.isNotBlank()) {
                Text(loan.note, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(Spacing.md))
            LinearProgressIndicator(
                progress = { loan.progress },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(Spacing.sm))
            Row {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.loans_total_repaid), style = MaterialTheme.typography.labelMedium)
                    Text(money(loan.repaid), style = MaterialTheme.typography.titleSmall)
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.remaining), style = MaterialTheme.typography.labelMedium)
                    Text(
                        if (loan.isSettled) stringResource(R.string.loan_settled) else money(loan.remaining),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun RepaymentDialog(remaining: Long, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(Money.toEditableText(remaining)) }
    val parsed = Money.parseToHalalas(text)
    val valid = parsed != null && parsed <= remaining
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_repayment)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() || it == '.' || it == '٫' || it == ',' }.take(12) },
                    label = { Text(stringResource(R.string.amount)) },
                    suffix = { Text(stringResource(R.string.currency_short)) },
                    singleLine = true,
                    isError = text.isNotBlank() && !valid,
                    supportingText = { Text(stringResource(R.string.loan_remaining_value, money(remaining))) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Text(
                    stringResource(R.string.repayment_today_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = valid) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
