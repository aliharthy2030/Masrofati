package sa.harithi.masrofati.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.TextStyle
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.domain.WeekStats
import sa.harithi.masrofati.core.model.Obligation
import sa.harithi.masrofati.ui.components.currentLocale
import sa.harithi.masrofati.ui.components.localNumber
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.components.shortDate
import sa.harithi.masrofati.ui.theme.Spacing

/**
 * إنفاق أيام الأسبوع من السبت إلى الجمعة: عمود لكل يوم فوقه مبلغه،
 * وأعلى يوم صرفًا بلون الخطأ، وأقل يوم بلون مميز، والأيام القادمة باهتة.
 */
@Composable
fun WeekCard(
    week: WeekStats,
    offset: Int,
    today: LocalDate,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    val high = MaterialTheme.colorScheme.error
    val low = MaterialTheme.colorScheme.tertiary
    val normal = MaterialTheme.colorScheme.primary
    val max = (week.totals.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val compact = NumberFormat.getIntegerInstance(locale)

    ElevatedCard(modifier) {
        Column(Modifier.padding(vertical = Spacing.sm)) {
            Row(Modifier.padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) {
                    Icon(painterResource(R.drawable.ic_arrow_back_ios), stringResource(R.string.week_previous))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (offset) {
                            0 -> stringResource(R.string.week_this)
                            -1 -> stringResource(R.string.week_last)
                            else -> stringResource(R.string.period_range, shortDate(week.start), shortDate(week.end))
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        stringResource(R.string.total_value, money(week.total)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onNext, enabled = offset < 0) {
                    Icon(painterResource(R.drawable.ic_arrow_forward_ios), stringResource(R.string.week_next))
                }
            }

            // الصف يتبع اتجاه اللغة: السبت في البداية (اليمين في العربية).
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.sm),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom,
            ) {
                week.totals.forEachIndexed { index, amount ->
                    val date = week.start.plusDays(index.toLong())
                    val future = date.isAfter(today)
                    val color = when (index) {
                        week.maxIndex -> high
                        week.minIndex -> low
                        else -> normal
                    }
                    val fraction by animateFloatAsState(
                        targetValue = amount.toFloat() / max,
                        animationSpec = tween(500),
                        label = "bar$index",
                    )
                    val dayName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                    val a11y = "$dayName ${money(amount)}"
                    Column(
                        Modifier
                            .weight(1f)
                            .clearAndSetSemantics { contentDescription = a11y },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (amount > 0) compact.format(amount / 100) else "–",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (index == week.maxIndex || index == week.minIndex) color else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                        Spacer(Modifier.height(Spacing.xs))
                        Box(
                            Modifier
                                .width(18.dp)
                                .height(BAR_HEIGHT)
                                .clip(RoundedCornerShape(9.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(fraction.coerceIn(0f, 1f))
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (future) color.copy(alpha = 0.3f) else color),
                            )
                        }
                        Spacer(Modifier.height(Spacing.xs))
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            if (week.maxIndex >= 0) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    LegendItem(
                        color = high,
                        text = stringResource(
                            R.string.week_highest,
                            week.start.plusDays(week.maxIndex.toLong()).dayOfWeek.getDisplayName(TextStyle.FULL, locale),
                            money(week.totals[week.maxIndex]),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (week.minIndex >= 0) {
                        LegendItem(
                            color = low,
                            text = stringResource(
                                R.string.week_lowest,
                                week.start.plusDays(week.minIndex.toLong()).dayOfWeek.getDisplayName(TextStyle.FULL, locale),
                                money(week.totals[week.minIndex]),
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private val BAR_HEIGHT = 72.dp

@Composable
private fun LegendItem(color: androidx.compose.ui.graphics.Color, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = Spacing.xs))
    }
}

/** الالتزامات المتأخرة أو المستحقة خلال أسبوع. */
@Composable
fun DueObligationsCard(
    items: List<Obligation>,
    today: LocalDate,
    onClick: (Obligation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val anyOverdue = items.any { it.isOverdue(today) }
    Card(
        onClick = { onClick(items.first()) },
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (anyOverdue) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = if (anyOverdue) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Column(Modifier.padding(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_event_upcoming), contentDescription = null)
                Text(
                    stringResource(R.string.home_due_obligations),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = Spacing.sm),
                )
            }
            items.forEach { item ->
                val days = item.daysUntilDue(today)
                Row(Modifier.padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        when {
                            days < 0 -> stringResource(R.string.obligation_overdue_short, localNumber(-days))
                            days == 0L -> stringResource(R.string.obligation_due_today)
                            days == 1L -> stringResource(R.string.obligation_due_tomorrow)
                            else -> stringResource(R.string.obligation_due_in_short, localNumber(days))
                        },
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = Spacing.sm),
                    )
                    Text(money(item.amount), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
