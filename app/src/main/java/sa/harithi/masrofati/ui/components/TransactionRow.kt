package sa.harithi.masrofati.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.Expense
import sa.harithi.masrofati.core.model.Loan
import sa.harithi.masrofati.ui.theme.Spacing

/** عنصر موحّد للعرض في القوائم: مصروف أو سلفة. */
data class TransactionItem(
    val key: String,
    val id: Long,
    val amount: Long,
    val title: String,
    val subtitle: String,
    val date: LocalDate,
    val createdAtMillis: Long,
    val category: Category?,
    val isLoan: Boolean,
)

fun Expense.toItem(category: Category?) = TransactionItem(
    key = "e$id",
    id = id,
    amount = amount,
    title = note.ifBlank { category?.name.orEmpty() },
    subtitle = if (note.isBlank()) "" else category?.name.orEmpty(),
    date = date,
    createdAtMillis = createdAtMillis,
    category = category,
    isLoan = false,
)

fun Loan.toItem(category: Category?) = TransactionItem(
    key = "l$id",
    id = id,
    amount = amount,
    title = personName,
    subtitle = category?.name.orEmpty(),
    date = date,
    createdAtMillis = createdAtMillis,
    category = category,
    isLoan = true,
)

@Composable
fun TransactionRow(
    item: TransactionItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDate: Boolean = false,
    onDelete: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = Spacing.md, end = if (onDelete != null) Spacing.xs else Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(item.category)
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        ) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = buildList {
                if (item.subtitle.isNotBlank()) add(item.subtitle)
                if (showDate) add(shortDate(item.date))
            }.joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            money(item.amount),
            style = MaterialTheme.typography.titleSmall,
        )
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
            }
        }
    }
}
