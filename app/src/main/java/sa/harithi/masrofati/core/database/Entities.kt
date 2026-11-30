package sa.harithi.masrofati.core.database

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.time.LocalDate
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.Expense
import sa.harithi.masrofati.core.model.Loan
import sa.harithi.masrofati.core.model.Repayment

// التواريخ تُخزَّن كرقم يوم (epochDay) لتسهيل استعلامات الفترات؛ المبالغ بالهللة.

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val colorIndex: Int,
    /** أمثلة سريعة مفصولة بـ «|» تظهر رقائق اقتراح عند الإضافة. */
    val hints: String,
    val kind: String,
    val monthlyBudget: Long,
    val sortOrder: Int,
)

@Entity(
    tableName = "expenses",
    indices = [Index("categoryId"), Index("epochDay")],
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val categoryId: Long,
    val note: String,
    val epochDay: Long,
    val createdAtMillis: Long,
)

@Entity(tableName = "loans", indices = [Index("epochDay")])
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val amount: Long,
    val note: String,
    val epochDay: Long,
    val createdAtMillis: Long,
)

@Entity(tableName = "repayments", indices = [Index("loanId")])
data class RepaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loanId: Long,
    val amount: Long,
    val epochDay: Long,
    val createdAtMillis: Long,
)

private const val HINT_SEPARATOR = "|"

fun CategoryEntity.asDomain() = Category(
    id = id,
    name = name,
    iconKey = iconKey,
    colorIndex = colorIndex,
    hints = hints.split(HINT_SEPARATOR).map(String::trim).filter(String::isNotEmpty),
    kind = runCatching { CategoryKind.valueOf(kind) }.getOrDefault(CategoryKind.NORMAL),
    monthlyBudget = monthlyBudget,
    sortOrder = sortOrder,
)

fun Category.asEntity() = CategoryEntity(
    id = id,
    name = name,
    iconKey = iconKey,
    colorIndex = colorIndex,
    hints = hints.joinToString(HINT_SEPARATOR),
    kind = kind.name,
    monthlyBudget = monthlyBudget,
    sortOrder = sortOrder,
)

fun ExpenseEntity.asDomain() = Expense(
    id = id,
    amount = amount,
    categoryId = categoryId,
    note = note,
    date = LocalDate.ofEpochDay(epochDay),
    createdAtMillis = createdAtMillis,
)

fun Expense.asEntity() = ExpenseEntity(
    id = id,
    amount = amount,
    categoryId = categoryId,
    note = note,
    epochDay = date.toEpochDay(),
    createdAtMillis = createdAtMillis,
)

fun RepaymentEntity.asDomain() = Repayment(
    id = id,
    loanId = loanId,
    amount = amount,
    date = LocalDate.ofEpochDay(epochDay),
    createdAtMillis = createdAtMillis,
)

fun LoanEntity.asDomain(repayments: List<Repayment>) = Loan(
    id = id,
    personName = personName,
    amount = amount,
    note = note,
    date = LocalDate.ofEpochDay(epochDay),
    createdAtMillis = createdAtMillis,
    repayments = repayments,
)
