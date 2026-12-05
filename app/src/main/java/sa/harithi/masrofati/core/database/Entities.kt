package sa.harithi.masrofati.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.time.LocalDate
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.Expense
import sa.harithi.masrofati.core.model.FinanceNote
import sa.harithi.masrofati.core.model.Loan
import sa.harithi.masrofati.core.model.Obligation
import sa.harithi.masrofati.core.model.Repayment
import sa.harithi.masrofati.core.model.Section
import sa.harithi.masrofati.core.model.SectionType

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

@Entity(tableName = "loans", indices = [Index("epochDay"), Index("sectionId")])
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    // القيمة الافتراضية 1 = قسم السلف الأساسي (يطابق ترحيل الإصدار 2).
    @ColumnInfo(defaultValue = "1") val sectionId: Long = 1,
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
    sectionId = sectionId,
    personName = personName,
    amount = amount,
    note = note,
    date = LocalDate.ofEpochDay(epochDay),
    createdAtMillis = createdAtMillis,
    repayments = repayments,
)

// ───────────── الإصدار 2: الأقسام والالتزامات والملاحظات ─────────────

const val SYSTEM_KEY_LOANS = "loans"

@Entity(tableName = "sections")
data class SectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val iconKey: String,
    val colorIndex: Int,
    val sortOrder: Int,
    /** "loans" لقسم السلف الأساسي، وفارغ لغيره. */
    val systemKey: String,
)

@Entity(tableName = "obligations", indices = [Index("sectionId"), Index("dueEpochDay")])
data class ObligationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sectionId: Long,
    val title: String,
    val amount: Long,
    val dueEpochDay: Long,
    val isPaid: Boolean,
    val paidEpochDay: Long?,
    val recurringMonthly: Boolean,
    val note: String,
    val createdAtMillis: Long,
)

@Entity(tableName = "notes", indices = [Index("sectionId")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sectionId: Long,
    val title: String,
    val body: String,
    val amount: Long,
    val updatedAtMillis: Long,
)

fun SectionEntity.asDomain() = Section(
    id = id,
    name = name,
    type = runCatching { SectionType.valueOf(type) }.getOrDefault(SectionType.NOTES),
    iconKey = iconKey,
    colorIndex = colorIndex,
    sortOrder = sortOrder,
    isLoans = systemKey == SYSTEM_KEY_LOANS,
)

fun ObligationEntity.asDomain() = Obligation(
    id = id,
    sectionId = sectionId,
    title = title,
    amount = amount,
    dueDate = LocalDate.ofEpochDay(dueEpochDay),
    isPaid = isPaid,
    paidDate = paidEpochDay?.let(LocalDate::ofEpochDay),
    recurringMonthly = recurringMonthly,
    note = note,
    createdAtMillis = createdAtMillis,
)

fun Obligation.asEntity() = ObligationEntity(
    id = id,
    sectionId = sectionId,
    title = title.trim(),
    amount = amount,
    dueEpochDay = dueDate.toEpochDay(),
    isPaid = isPaid,
    paidEpochDay = paidDate?.toEpochDay(),
    recurringMonthly = recurringMonthly,
    note = note.trim(),
    createdAtMillis = createdAtMillis,
)

fun NoteEntity.asDomain() = FinanceNote(id, sectionId, title, body, amount, updatedAtMillis)
