package sa.harithi.masrofati.feature.reports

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.domain.BucketSize
import sa.harithi.masrofati.core.domain.CategoryTotal
import sa.harithi.masrofati.ui.components.AppDatePickerDialog
import sa.harithi.masrofati.ui.components.CategoryBadge
import sa.harithi.masrofati.ui.components.ChartSlice
import sa.harithi.masrofati.ui.components.DailyBarChart
import sa.harithi.masrofati.ui.components.DonutChart
import sa.harithi.masrofati.ui.components.ErrorState
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.MessageState
import sa.harithi.masrofati.ui.components.SectionHeader
import sa.harithi.masrofati.ui.components.TransactionItem
import sa.harithi.masrofati.ui.components.TransactionRow
import sa.harithi.masrofati.ui.components.currentLocale
import sa.harithi.masrofati.ui.components.localized
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.components.percent
import sa.harithi.masrofati.ui.components.periodLabel
import sa.harithi.masrofati.ui.components.shortDate
import sa.harithi.masrofati.ui.theme.Spacing
import sa.harithi.masrofati.ui.theme.categoryColor

@Composable
fun ReportsScreen(onOpenItem: (TransactionItem) -> Unit, viewModel: ReportsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReportsContent(
        state = state,
        actions = ReportsActions(
            onModeChange = viewModel::onModeChange,
            onPrevious = viewModel::onPrevious,
            onNext = viewModel::onNext,
            onCustomStart = viewModel::onCustomStart,
            onCustomEnd = viewModel::onCustomEnd,
            onToggleCategory = viewModel::onToggleCategory,
            onClearCategories = viewModel::onClearCategories,
            onOpenItem = onOpenItem,
            onRetry = viewModel::onRetry,
        ),
    )
}

/** تجميع الأحداث في كائن واحد يُبقي توقيعات الدوال قصيرة. */
class ReportsActions(
    val onModeChange: (ReportMode) -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onCustomStart: (LocalDate) -> Unit,
    val onCustomEnd: (LocalDate) -> Unit,
    val onToggleCategory: (Long) -> Unit,
    val onClearCategories: () -> Unit,
    val onOpenItem: (TransactionItem) -> Unit,
    val onRetry: () -> Unit,
)

private const val PICK_NONE = 0
private const val PICK_START = 1
private const val PICK_END = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsContent(state: ReportsUiState, actions: ReportsActions, modifier: Modifier = Modifier) {
    var picking by rememberSaveable { mutableIntStateOf(PICK_NONE) }
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_reports)) }) },
    ) { innerPadding ->
        when (state) {
            ReportsUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            ReportsUiState.Error -> ErrorState(actions.onRetry, Modifier.fillMaxSize().padding(innerPadding))
            is ReportsUiState.Content -> LazyColumn(
                modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding() + Spacing.lg,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val w = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                item(key = "modes") { ModeChips(state.filters.mode, actions.onModeChange, w) }
                item(key = "range") {
                    RangeRow(state, actions, onPickStart = { picking = PICK_START }, onPickEnd = { picking = PICK_END }, modifier = w)
                }
                item(key = "cat_filter") { CategoryFilterRow(state, actions, w) }

                if (state.total == 0L) {
                    item(key = "empty") {
                        MessageState(
                            icon = R.drawable.ic_pie_chart,
                            title = stringResource(R.string.reports_empty_title),
                            message = stringResource(R.string.reports_empty_message),
                            modifier = w,
                        )
                    }
                } else {
                    item(key = "stats") { StatsRow(state, w.padding(horizontal = Spacing.md)) }
                    if (state.categories.size > 1) {
                        item(key = "donut") { CategoryDonut(state, w.padding(vertical = Spacing.md)) }
                    }
                    item(key = "cat_header") { SectionHeader(stringResource(R.string.reports_by_category), w) }
                    items(state.categories, key = { "c${it.category.id}" }) { total ->
                        CategoryShareRow(total, w.padding(horizontal = Spacing.md, vertical = Spacing.xs))
                    }
                    item(key = "chart_header") {
                        SectionHeader(
                            stringResource(if (state.buckets.size == BucketSize.DAY) R.string.reports_daily else R.string.reports_monthly),
                            w,
                        )
                    }
                    item(key = "chart") { BucketsSection(state, w.padding(horizontal = Spacing.md)) }
                    item(key = "tx_header") {
                        SectionHeader(
                            pluralStringResource(R.plurals.transactions_count, state.transactionsCount, state.transactionsCount),
                            w,
                        )
                    }
                    items(state.transactions, key = { "t${it.key}" }) { item ->
                        TransactionRow(item = item, onClick = { actions.onOpenItem(item) }, showDate = true, modifier = w)
                    }
                    if (state.transactionsCount > state.transactions.size) {
                        item(key = "tx_more") {
                            Text(
                                stringResource(R.string.reports_more_transactions, state.transactionsCount - state.transactions.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = w.padding(Spacing.md),
                            )
                        }
                    }
                }
            }
        }
    }

    val content = state as? ReportsUiState.Content
    if (picking != PICK_NONE && content != null) {
        AppDatePickerDialog(
            initial = if (picking == PICK_START) content.start else content.end,
            title = stringResource(if (picking == PICK_START) R.string.reports_from else R.string.reports_to),
            onDismiss = { picking = PICK_NONE },
            onPick = { if (picking == PICK_START) actions.onCustomStart(it) else actions.onCustomEnd(it) },
        )
    }
}

@Composable
private fun ModeChips(mode: ReportMode, onModeChange: (ReportMode) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        items(ReportMode.entries.toList(), key = { it.name }) { m ->
            FilterChip(
                selected = m == mode,
                onClick = { onModeChange(m) },
                label = {
                    Text(
                        stringResource(
                            when (m) {
                                ReportMode.ALL -> R.string.reports_mode_all
                                ReportMode.MONTH -> R.string.reports_mode_month
                                ReportMode.WEEK -> R.string.reports_mode_week
                                ReportMode.CUSTOM -> R.string.reports_mode_custom
                            },
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun RangeRow(
    state: ReportsUiState.Content,
    actions: ReportsActions,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mode = state.filters.mode
    Row(modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        when (mode) {
            ReportMode.MONTH, ReportMode.WEEK -> {
                IconButton(onClick = actions.onPrevious) {
                    Icon(painterResource(R.drawable.ic_arrow_back_ios), stringResource(R.string.period_previous))
                }
                Text(
                    text = if (mode == ReportMode.MONTH && state.period != null) {
                        periodLabel(state.period)
                    } else {
                        stringResource(R.string.period_range, shortDate(state.start), shortDate(state.end))
                    },
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = actions.onNext, enabled = state.canGoNext) {
                    Icon(painterResource(R.drawable.ic_arrow_forward_ios), stringResource(R.string.period_next))
                }
            }
            ReportMode.ALL -> Text(
                stringResource(R.string.reports_all_range, shortDate(state.start), shortDate(state.end)),
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(vertical = Spacing.sm),
            )
            ReportMode.CUSTOM -> {
                AssistChip(
                    onClick = onPickStart,
                    label = { Text(stringResource(R.string.reports_from_value, shortDate(state.start))) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_calendar_month), null, Modifier.size(18.dp)) },
                    modifier = Modifier.padding(horizontal = Spacing.xs),
                )
                AssistChip(
                    onClick = onPickEnd,
                    label = { Text(stringResource(R.string.reports_to_value, shortDate(state.end))) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_date_range), null, Modifier.size(18.dp)) },
                    modifier = Modifier.padding(horizontal = Spacing.xs),
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(state: ReportsUiState.Content, actions: ReportsActions, modifier: Modifier = Modifier) {
    val selected = state.filters.categoryIds
    LazyRow(
        modifier = modifier.padding(vertical = Spacing.xs),
        contentPadding = PaddingValues(horizontal = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = "all") {
            FilterChip(
                selected = selected.isEmpty(),
                onClick = actions.onClearCategories,
                label = { Text(stringResource(R.string.reports_all_categories)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_all_inclusive), null, Modifier.size(18.dp)) },
            )
        }
        items(state.allCategories, key = { it.id }) { category ->
            FilterChip(
                selected = category.id in selected,
                onClick = { actions.onToggleCategory(category.id) },
                label = { Text(category.name) },
                leadingIcon = { CategoryBadge(category, size = 24.dp) },
            )
        }
    }
}

@Composable
private fun StatsRow(state: ReportsUiState.Content, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row {
            StatCard(stringResource(R.string.reports_total), money(state.total), Modifier.weight(1f))
            Spacer(Modifier.width(Spacing.sm))
            StatCard(stringResource(R.string.reports_daily_average), money(state.averagePerDay), Modifier.weight(1f))
        }
        val change = state.changePercent
        val previous = state.previousTotal
        if (previous != null) {
            Spacer(Modifier.height(Spacing.sm))
            val changeText = when {
                change == null -> stringResource(R.string.reports_no_previous)
                change > 0 -> stringResource(R.string.reports_change_up_generic, percent(change), money(previous))
                change < 0 -> stringResource(R.string.reports_change_down_generic, percent(abs(change)), money(previous))
                else -> stringResource(R.string.reports_change_same_generic)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    val up = (change ?: 0) > 0
                    Icon(
                        painterResource(if (up) R.drawable.ic_trending_up else R.drawable.ic_trending_down),
                        contentDescription = null,
                        tint = if (up) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                    Text(changeText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = Spacing.sm))
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(Modifier.padding(Spacing.md)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun CategoryDonut(state: ReportsUiState.Content, modifier: Modifier = Modifier) {
    val slices = state.categories.map { ChartSlice(it.amount.toFloat(), categoryColor(it.category.colorIndex)) }
    val description = state.categories.joinToString("، ") { "${it.category.name} ${(it.share * 100).roundToInt()}%" }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        DonutChart(slices = slices, description = description) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.reports_total), style = MaterialTheme.typography.labelMedium)
                Text(money(state.total), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun CategoryShareRow(total: CategoryTotal, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CategoryBadge(total.category, size = 36.dp)
        Text(
            total.category.name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(horizontal = Spacing.md),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(money(total.amount), style = MaterialTheme.typography.labelLarge)
            Text(
                percent((total.share * 100).roundToInt()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BucketsSection(state: ReportsUiState.Content, modifier: Modifier = Modifier) {
    val buckets = state.buckets
    val monthFormat = DateTimeFormatter.ofPattern("MMM yyyy").localized(currentLocale())
    fun label(d: LocalDate): String = if (buckets.size == BucketSize.DAY) "" else monthFormat.format(d)
    Column(modifier) {
        DailyBarChart(
            values = buckets.totals,
            highlightIndex = buckets.maxIndex,
            description = stringResource(if (buckets.size == BucketSize.DAY) R.string.reports_daily else R.string.reports_monthly),
        )
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
            val first = buckets.starts.firstOrNull()
            val last = buckets.starts.lastOrNull()
            if (first != null && last != null) {
                Text(
                    if (buckets.size == BucketSize.DAY) shortDate(first) else label(first),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(if (buckets.size == BucketSize.DAY) shortDate(last) else label(last), style = MaterialTheme.typography.labelSmall)
            }
        }
        val maxIndex = buckets.maxIndex
        if (maxIndex >= 0) {
            val d = buckets.starts[maxIndex]
            Text(
                stringResource(
                    if (buckets.size == BucketSize.DAY) R.string.reports_max_day else R.string.reports_max_month,
                    if (buckets.size == BucketSize.DAY) shortDate(d) else label(d),
                    money(buckets.totals[maxIndex]),
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }
    }
}
