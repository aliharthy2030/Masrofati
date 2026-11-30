package sa.harithi.masrofati.feature.reports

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs
import kotlin.math.roundToInt
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.domain.CategoryTotal
import sa.harithi.masrofati.ui.components.CategoryBadge
import sa.harithi.masrofati.ui.components.ChartSlice
import sa.harithi.masrofati.ui.components.DailyBarChart
import sa.harithi.masrofati.ui.components.DonutChart
import sa.harithi.masrofati.ui.components.ErrorState
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.MessageState
import sa.harithi.masrofati.ui.components.PeriodSelector
import sa.harithi.masrofati.ui.components.SectionHeader
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.components.percent
import sa.harithi.masrofati.ui.components.shortDate
import sa.harithi.masrofati.ui.theme.Spacing
import sa.harithi.masrofati.ui.theme.categoryColor

@Composable
fun ReportsScreen(viewModel: ReportsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReportsContent(
        state = state,
        onPrevious = viewModel::onPreviousPeriod,
        onNext = viewModel::onNextPeriod,
        onRetry = viewModel::onRetry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsContent(
    state: ReportsUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_reports)) }) },
    ) { innerPadding ->
        when (state) {
            ReportsUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            ReportsUiState.Error -> ErrorState(onRetry, Modifier.fillMaxSize().padding(innerPadding))
            is ReportsUiState.Content -> LazyColumn(
                modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding() + Spacing.lg,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val itemModifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
                item(key = "period") {
                    PeriodSelector(state.period, state.canGoNext, onPrevious, onNext, itemModifier)
                }
                if (state.total == 0L) {
                    item(key = "empty") {
                        MessageState(
                            icon = R.drawable.ic_pie_chart,
                            title = stringResource(R.string.reports_empty_title),
                            message = stringResource(R.string.reports_empty_message),
                            modifier = itemModifier,
                        )
                    }
                } else {
                    item(key = "stats") { StatsRow(state, itemModifier.padding(horizontal = Spacing.md)) }
                    item(key = "donut") { CategoryDonut(state, itemModifier.padding(vertical = Spacing.md)) }
                    item(key = "cat_header") { SectionHeader(stringResource(R.string.reports_by_category), itemModifier) }
                    items(state.categories, key = { it.category.id }) { total ->
                        CategoryShareRow(total, itemModifier.padding(horizontal = Spacing.md, vertical = Spacing.xs))
                    }
                    item(key = "daily_header") { SectionHeader(stringResource(R.string.reports_daily), itemModifier) }
                    item(key = "daily") { DailySection(state, itemModifier.padding(horizontal = Spacing.md)) }
                }
            }
        }
    }
}

@Composable
private fun StatsRow(state: ReportsUiState.Content, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row {
            StatCard(stringResource(R.string.reports_total), money(state.total), Modifier.weight(1f))
            Spacer(Modifier.padding(Spacing.xs))
            StatCard(stringResource(R.string.reports_daily_average), money(state.averagePerDay), Modifier.weight(1f))
        }
        Spacer(Modifier.height(Spacing.sm))
        val change = state.changePercent
        val changeText = when {
            change == null -> stringResource(R.string.reports_no_previous)
            change > 0 -> stringResource(R.string.reports_change_up, percent(change), money(state.previousTotal))
            change < 0 -> stringResource(R.string.reports_change_down, percent(abs(change)), money(state.previousTotal))
            else -> stringResource(R.string.reports_change_same)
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

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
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
private fun DailySection(state: ReportsUiState.Content, modifier: Modifier = Modifier) {
    Column(modifier) {
        DailyBarChart(
            values = state.daily,
            highlightIndex = state.maxDayIndex,
            description = stringResource(R.string.reports_daily),
        )
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
            Text(shortDate(state.period.start), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(shortDate(state.period.lastDay), style = MaterialTheme.typography.labelSmall)
        }
        val maxDate = state.maxDayDate
        if (maxDate != null) {
            Text(
                stringResource(R.string.reports_max_day, shortDate(maxDate), money(state.maxDayAmount)),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = Spacing.sm),
            )
        }
    }
}
