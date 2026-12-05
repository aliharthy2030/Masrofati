package sa.harithi.masrofati.feature.home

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlin.math.abs
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.domain.BudgetStatus
import sa.harithi.masrofati.core.domain.CategoryTotal
import sa.harithi.masrofati.core.domain.Insight
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.domain.WeekStats
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.core.model.Obligation
import sa.harithi.masrofati.ui.components.CategoryBadge
import sa.harithi.masrofati.ui.components.ErrorState
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.MessageState
import sa.harithi.masrofati.ui.components.SectionHeader
import sa.harithi.masrofati.ui.components.TransactionItem
import sa.harithi.masrofati.ui.components.TransactionRow
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.components.percent
import sa.harithi.masrofati.ui.components.periodLabel
import sa.harithi.masrofati.ui.theme.AppTheme
import sa.harithi.masrofati.ui.theme.Spacing
import sa.harithi.masrofati.ui.theme.categoryColor

@Composable
fun HomeScreen(
    onAddExpense: () -> Unit,
    onOpenItem: (TransactionItem) -> Unit,
    onOpenSettings: () -> Unit,
    onShowHistory: () -> Unit,
    onShowReports: () -> Unit,
    onOpenSection: (Long) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(
        state = state,
        onAddExpense = onAddExpense,
        onOpenItem = onOpenItem,
        onOpenSettings = onOpenSettings,
        onShowHistory = onShowHistory,
        onShowReports = onShowReports,
        onOpenSection = onOpenSection,
        onPreviousWeek = viewModel::onPreviousWeek,
        onNextWeek = viewModel::onNextWeek,
        onRetry = viewModel::onRetry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeUiState,
    onAddExpense: () -> Unit,
    onOpenItem: (TransactionItem) -> Unit,
    onOpenSettings: () -> Unit,
    onShowHistory: () -> Unit,
    onShowReports: () -> Unit,
    onOpenSection: (Long) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings_open))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddExpense,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.add_expense)) },
            )
        },
    ) { innerPadding ->
        when (state) {
            HomeUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            HomeUiState.Error -> ErrorState(onRetry, Modifier.fillMaxSize().padding(innerPadding))
            is HomeUiState.Content -> if (!state.hasAnyData) {
                MessageState(
                    icon = R.drawable.ic_account_balance_wallet,
                    title = stringResource(R.string.home_empty_title),
                    message = stringResource(R.string.home_empty_message),
                    actionLabel = stringResource(R.string.add_expense),
                    onAction = onAddExpense,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            } else {
                HomeList(
                    state = state,
                    contentPadding = innerPadding,
                    onOpenItem = onOpenItem,
                    onShowHistory = onShowHistory,
                    onShowReports = onShowReports,
                    onOpenSection = onOpenSection,
                    onPreviousWeek = onPreviousWeek,
                    onNextWeek = onNextWeek,
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                )
            }
        }
    }
}

@Composable
private fun HomeList(
    state: HomeUiState.Content,
    contentPadding: PaddingValues,
    onOpenItem: (TransactionItem) -> Unit,
    onShowHistory: () -> Unit,
    onShowReports: () -> Unit,
    onOpenSection: (Long) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            // مسافة إضافية أسفل القائمة حتى لا يغطي زر الإضافة آخر عنصر.
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val itemModifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
        item(key = "summary", contentType = "summary") {
            SummaryCard(state, onOpenSettings, itemModifier.padding(horizontal = Spacing.md, vertical = Spacing.sm))
        }
        item(key = "week", contentType = "week") {
            WeekCard(
                week = state.week,
                offset = state.weekOffset,
                today = state.today,
                onPrevious = onPreviousWeek,
                onNext = onNextWeek,
                modifier = itemModifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
            )
        }
        if (state.dueObligations.isNotEmpty()) {
            item(key = "obligations", contentType = "obligations") {
                DueObligationsCard(
                    items = state.dueObligations,
                    today = state.today,
                    onClick = { onOpenSection(it.sectionId) },
                    modifier = itemModifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                )
            }
        }
        if (state.insights.isNotEmpty()) {
            item(key = "insights", contentType = "insights") {
                InsightsCard(state.insights, itemModifier.padding(horizontal = Spacing.md, vertical = Spacing.sm))
            }
        }
        if (state.outstandingLoans > 0) {
            item(key = "loans", contentType = "loans") {
                LoansCard(
                    amount = state.outstandingLoans,
                    count = state.openLoansCount,
                    onClick = { onOpenSection(DEFAULT_LOANS_SECTION_ID) },
                    modifier = itemModifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                )
            }
        }
        if (state.topCategories.isNotEmpty()) {
            item(key = "top_header", contentType = "header") {
                SectionHeader(stringResource(R.string.home_top_categories), itemModifier) {
                    TextButton(onClick = onShowReports) { Text(stringResource(R.string.show_reports)) }
                }
            }
            items(state.topCategories, key = { "top_${it.category.id}" }, contentType = { "top" }) { total ->
                TopCategoryRow(total, itemModifier.padding(horizontal = Spacing.md, vertical = Spacing.xs))
            }
        }
        item(key = "recent_header", contentType = "header") {
            SectionHeader(stringResource(R.string.home_recent), itemModifier) {
                TextButton(onClick = onShowHistory) { Text(stringResource(R.string.show_all)) }
            }
        }
        items(state.recent, key = { it.key }, contentType = { "row" }) { item ->
            TransactionRow(item = item, onClick = { onOpenItem(item) }, showDate = true, modifier = itemModifier)
        }
    }
}

@Composable
private fun SummaryCard(state: HomeUiState.Content, onSetBudget: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(Spacing.lg)) {
            Text(
                stringResource(R.string.home_spent_in, periodLabel(state.period)),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(money(state.spent), style = MaterialTheme.typography.displaySmall)
            Text(
                stringResource(R.string.home_today_spent, money(state.spentToday)),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Spacing.md))
            val budget = state.budget
            if (budget != null) {
                BudgetSection(budget)
            } else {
                TextButton(onClick = onSetBudget, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.home_set_budget))
                }
            }
        }
    }
}

@Composable
private fun BudgetSection(budget: BudgetStatus) {
    val over = budget.remaining < 0
    LinearProgressIndicator(
        progress = { budget.progress },
        modifier = Modifier.fillMaxWidth().height(10.dp),
        // الشريط فوق primaryContainer، فيأخذ لون النص عليه ليبقى واضحًا في كل الأنماط.
        color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f),
        drawStopIndicator = {},
    )
    Spacer(Modifier.height(Spacing.sm))
    Text(
        text = if (over) {
            stringResource(R.string.budget_over_by, money(-budget.remaining), money(budget.budget))
        } else {
            stringResource(R.string.budget_remaining_of, money(budget.remaining), money(budget.budget))
        },
        style = MaterialTheme.typography.bodyMedium,
    )
    if (!over) {
        Text(
            stringResource(R.string.budget_daily_allowance, money(budget.dailyAllowance)),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
private fun InsightsCard(insights: List<Insight>, modifier: Modifier = Modifier) {
    ElevatedCard(modifier) {
        Column(Modifier.padding(vertical = Spacing.sm)) {
            Row(
                Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(R.drawable.ic_lightbulb),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                )
                Text(
                    stringResource(R.string.insights_title),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = Spacing.sm),
                )
            }
            insights.forEach { InsightRow(it) }
        }
    }
}

@Composable
private fun InsightRow(insight: Insight) {
    val warning = MaterialTheme.colorScheme.error
    val good = MaterialTheme.colorScheme.primary
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val (icon, tint, text) = when (insight) {
        is Insight.OverallOverBudget -> Triple(
            R.drawable.ic_warning, warning, stringResource(R.string.insight_overall_over, money(insight.overBy)),
        )
        is Insight.CategoryOverBudget -> Triple(
            R.drawable.ic_warning, warning,
            stringResource(R.string.insight_category_over, insight.categoryName, money(insight.overBy)),
        )
        is Insight.CategoryNearBudget -> Triple(
            R.drawable.ic_warning, MaterialTheme.colorScheme.tertiary,
            stringResource(R.string.insight_category_near, insight.categoryName, percent(insight.percent)),
        )
        is Insight.PaceVsLastPeriod -> if (insight.percent > 0) {
            Triple(R.drawable.ic_trending_up, warning, stringResource(R.string.insight_pace_up, percent(insight.percent)))
        } else {
            Triple(R.drawable.ic_trending_down, good, stringResource(R.string.insight_pace_down, percent(abs(insight.percent))))
        }
        is Insight.TopCategory -> Triple(
            R.drawable.ic_pie_chart, neutral,
            stringResource(R.string.insight_top_category, insight.categoryName, percent(insight.percent)),
        )
        Insight.NoSpendingToday -> Triple(R.drawable.ic_savings, good, stringResource(R.string.insight_no_spending_today))
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = Spacing.sm))
    }
}

@Composable
private fun LoansCard(amount: Long, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_handshake), contentDescription = null)
            Column(Modifier.weight(1f).padding(start = Spacing.md)) {
                Text(stringResource(R.string.home_loans_outstanding), style = MaterialTheme.typography.labelLarge)
                Text(
                    pluralStringResource(R.plurals.people_count, count, count),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(money(amount), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun TopCategoryRow(total: CategoryTotal, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CategoryBadge(total.category, size = 36.dp)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(total.category.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(money(total.amount), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(Spacing.xs))
            LinearProgressIndicator(
                progress = { total.share },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = categoryColor(total.category.colorIndex),
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                drawStopIndicator = {},
            )
        }
    }
}

@Preview(name = "عربي", locale = "ar", showBackground = true)
@Preview(name = "English", locale = "en", showBackground = true)
@Composable
private fun HomePreview() {
    val today = LocalDate.of(2026, 11, 15)
    val food = Category(1, "المواد الغذائية", "cart", 0, emptyList(), CategoryKind.NORMAL, 0, 0)
    AppTheme {
        HomeContent(
            state = HomeUiState.Content(
                period = FinancialPeriod.containing(today, 1),
                today = today,
                spent = 245_000,
                spentToday = 8_500,
                budget = BudgetStatus(400_000, 245_000, 155_000, 9_687, 0.61f),
                week = WeekStats(today.minusDays(1), listOf(4_500, 12_000, 0, 30_000, 8_000, 0, 0), 3, 2, 5),
                weekOffset = 0,
                insights = listOf(Insight.TopCategory("المواد الغذائية", 42), Insight.PaceVsLastPeriod(-12)),
                topCategories = listOf(CategoryTotal(food, 103_000, 0.42f)),
                recent = emptyList(),
                outstandingLoans = 50_000,
                openLoansCount = 2,
                dueObligations = emptyList(),
                hasAnyData = true,
            ),
            onAddExpense = {}, onOpenItem = {}, onOpenSettings = {}, onShowHistory = {},
            onShowReports = {}, onOpenSection = {}, onPreviousWeek = {}, onNextWeek = {}, onRetry = {},
        )
    }
}
