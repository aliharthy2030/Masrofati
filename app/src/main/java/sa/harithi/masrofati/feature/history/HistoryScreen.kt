package sa.harithi.masrofati.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import sa.harithi.masrofati.R
import sa.harithi.masrofati.ui.components.CategoryBadge
import sa.harithi.masrofati.ui.components.ErrorState
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.MessageState
import sa.harithi.masrofati.ui.components.PeriodSelector
import sa.harithi.masrofati.ui.components.TransactionItem
import sa.harithi.masrofati.ui.components.TransactionRow
import sa.harithi.masrofati.ui.components.dayHeader
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.theme.Spacing

@Composable
fun HistoryScreen(
    onAddExpense: () -> Unit,
    onOpenItem: (TransactionItem) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is HistoryEffect.Deleted -> {
                        val result = snackbarHostState.showSnackbar(
                            message = resources.getString(R.string.expense_deleted),
                            actionLabel = resources.getString(R.string.undo),
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.onUndoDelete(effect.expense)
                    }
                    HistoryEffect.Failed -> snackbarHostState.showSnackbar(resources.getString(R.string.error_generic))
                }
            }
        }
    }

    HistoryContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onAddExpense = onAddExpense,
        onOpenItem = onOpenItem,
        onDeleteExpense = viewModel::onDeleteExpense,
        onPrevious = viewModel::onPreviousPeriod,
        onNext = viewModel::onNextPeriod,
        onQueryChange = viewModel::onQueryChange,
        onCategoryFilter = viewModel::onCategoryFilter,
        onClearFilters = viewModel::onClearFilters,
        onRetry = viewModel::onRetry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryContent(
    state: HistoryUiState,
    snackbarHostState: SnackbarHostState,
    onAddExpense: () -> Unit,
    onOpenItem: (TransactionItem) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryFilter: (Long?) -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_history)) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddExpense) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_expense))
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (state) {
            HistoryUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            HistoryUiState.Error -> ErrorState(onRetry, Modifier.fillMaxSize().padding(innerPadding))
            is HistoryUiState.Content -> HistoryList(
                state = state,
                contentPadding = innerPadding,
                onOpenItem = onOpenItem,
                onDeleteExpense = onDeleteExpense,
                onPrevious = onPrevious,
                onNext = onNext,
                onQueryChange = onQueryChange,
                onCategoryFilter = onCategoryFilter,
                onClearFilters = onClearFilters,
                modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
            )
        }
    }
}

@Composable
private fun HistoryList(
    state: HistoryUiState.Content,
    contentPadding: PaddingValues,
    onOpenItem: (TransactionItem) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryFilter: (Long?) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val itemModifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
        item(key = "period", contentType = "period") {
            PeriodSelector(state.period, state.canGoNext, onPrevious, onNext, itemModifier)
        }
        item(key = "search", contentType = "search") {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                trailingIcon = if (state.query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_search))
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = itemModifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
            )
        }
        item(key = "filters", contentType = "filters") {
            LazyRow(
                modifier = itemModifier,
                contentPadding = PaddingValues(horizontal = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(state.categories, key = { it.id }) { category ->
                    FilterChip(
                        selected = state.selectedCategoryId == category.id,
                        onClick = { onCategoryFilter(category.id) },
                        label = { Text(category.name) },
                        leadingIcon = { CategoryBadge(category, size = 24.dp) },
                    )
                }
            }
        }
        item(key = "summary", contentType = "summary") {
            Row(
                itemModifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    pluralStringResource(R.plurals.transactions_count, state.count, state.count),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(R.string.total_value, money(state.total)),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }

        if (state.groups.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                if (state.isFiltered) {
                    MessageState(
                        icon = R.drawable.ic_search,
                        title = stringResource(R.string.no_results_title),
                        message = stringResource(R.string.no_results_message),
                        actionLabel = stringResource(R.string.clear_filters),
                        onAction = onClearFilters,
                        modifier = itemModifier,
                    )
                } else {
                    MessageState(
                        icon = R.drawable.ic_receipt_long,
                        title = stringResource(R.string.history_empty_title),
                        message = stringResource(R.string.history_empty_message),
                        modifier = itemModifier,
                    )
                }
            }
        }

        state.groups.forEach { group ->
            item(key = "day_${group.date}", contentType = "day") {
                Row(
                    itemModifier.padding(start = Spacing.md, end = Spacing.md, top = Spacing.md, bottom = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        dayHeader(group.date, state.today),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        money(group.total),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(itemModifier.padding(horizontal = Spacing.md))
            }
            items(group.items, key = { it.key }, contentType = { "row" }) { item ->
                TransactionRow(
                    item = item,
                    onClick = { onOpenItem(item) },
                    onDelete = if (item.isLoan) null else ({ onDeleteExpense(item.id) }),
                    modifier = itemModifier.animateItem(),
                )
            }
        }
    }
}
