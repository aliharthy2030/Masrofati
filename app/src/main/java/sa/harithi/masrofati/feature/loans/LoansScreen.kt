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

@Composable
fun LoansScreen(
    onAddLoan: () -> Unit,
    onOpenLoan: (Long) -> Unit,
    viewModel: LoansViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LoansContent(
        state = state,
        onAddLoan = onAddLoan,
        onOpenLoan = onOpenLoan,
        onFilterChange = viewModel::onFilterChange,
        onRetry = viewModel::onRetry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoansContent(
    state: LoansUiState,
    onAddLoan: () -> Unit,
    onOpenLoan: (Long) -> Unit,
    onFilterChange: (LoanFilter) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_loans)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddLoan,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.add_loan)) },
            )
        },
    ) { innerPadding ->
        when (state) {
            LoansUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            LoansUiState.Error -> ErrorState(onRetry, Modifier.fillMaxSize().padding(innerPadding))
            is LoansUiState.Content -> if (!state.hasAnyLoans) {
                MessageState(
                    icon = R.drawable.ic_handshake,
                    title = stringResource(R.string.loans_empty_title),
                    message = stringResource(R.string.loans_empty_message),
                    actionLabel = stringResource(R.string.add_loan),
                    onAction = onAddLoan,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            } else {
                LoansList(state, innerPadding, onOpenLoan, onFilterChange, Modifier.fillMaxSize().consumeWindowInsets(innerPadding))
            }
        }
    }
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
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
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
