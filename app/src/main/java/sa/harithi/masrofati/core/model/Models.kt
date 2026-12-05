package sa.harithi.masrofati.core.model

import java.time.LocalDate

// نماذج المجال: لا تعرف Room ولا Compose.

enum class CategoryKind {
    /** تصنيف عادي يمكن تعديله وحذفه. */
    NORMAL,

    /** تصنيف السلف: يسجّل سلفة لشخص مع متابعة الاسترداد. لا يُحذف. */
    LOAN,

    /** «أخرى»: تنتقل إليه مصروفات أي تصنيف محذوف. لا يُحذف. */
    OTHER,
}

data class Category(
    val id: Long,
    val name: String,
    val iconKey: String,
    val colorIndex: Int,
    val hints: List<String>,
    val kind: CategoryKind,
    /** ميزانية شهرية بالهللة؛ 0 تعني بلا ميزانية. */
    val monthlyBudget: Long,
    val sortOrder: Int,
) {
    val isDeletable: Boolean get() = kind == CategoryKind.NORMAL
}

data class Expense(
    val id: Long,
    /** بالهللة. */
    val amount: Long,
    val categoryId: Long,
    val note: String,
    val date: LocalDate,
    val createdAtMillis: Long,
)

data class Repayment(
    val id: Long,
    val loanId: Long,
    val amount: Long,
    val date: LocalDate,
    val createdAtMillis: Long,
)

data class Loan(
    val id: Long,
    /** القسم الذي تنتمي إليه (السلف أو أي قسم «متابعة مبالغ» آخر). */
    val sectionId: Long,
    val personName: String,
    val amount: Long,
    val note: String,
    val date: LocalDate,
    val createdAtMillis: Long,
    val repayments: List<Repayment>,
) {
    val repaid: Long get() = repayments.sumOf { it.amount }
    val remaining: Long get() = (amount - repaid).coerceAtLeast(0L)
    val isSettled: Boolean get() = remaining == 0L

    /** نسبة السداد بين 0 و1. */
    val progress: Float get() = if (amount <= 0L) 1f else (repaid.toFloat() / amount).coerceIn(0f, 1f)
}

// ───────────── الأقسام المرنة ─────────────

/** رقم قسم السلف الأساسي؛ سلفه وحدها تُحتسب ضمن الإنفاق. */
const val DEFAULT_LOANS_SECTION_ID = 1L

enum class SectionType {
    /** متابعة مبالغ: شخص أو جهة ومبلغ ودفعات والمتبقي (مثل السلف). */
    TRACKING,

    /** التزامات: مبلغ وتاريخ استحقاق وعلامة «تم الدفع». */
    OBLIGATIONS,

    /** ملاحظات مالية: عنوان ونص ومبلغ اختياري. */
    NOTES,
}

data class Section(
    val id: Long,
    val name: String,
    val type: SectionType,
    val iconKey: String,
    val colorIndex: Int,
    val sortOrder: Int,
    /** قسم السلف الأساسي: مبالغه تُحتسب ضمن الإنفاق ولا يُحذف. */
    val isLoans: Boolean,
) {
    val isDeletable: Boolean get() = !isLoans
}

data class Obligation(
    val id: Long,
    val sectionId: Long,
    val title: String,
    val amount: Long,
    val dueDate: LocalDate,
    val isPaid: Boolean,
    val paidDate: LocalDate?,
    /** يتكرر شهريًا: عند دفعه يُنشأ استحقاق الشهر التالي تلقائيًا. */
    val recurringMonthly: Boolean,
    val note: String,
    val createdAtMillis: Long,
) {
    fun isOverdue(today: LocalDate): Boolean = !isPaid && dueDate.isBefore(today)

    fun daysUntilDue(today: LocalDate): Long = dueDate.toEpochDay() - today.toEpochDay()
}

data class FinanceNote(
    val id: Long,
    val sectionId: Long,
    val title: String,
    val body: String,
    /** مبلغ اختياري بالهللة؛ 0 = بلا مبلغ. */
    val amount: Long,
    val updatedAtMillis: Long,
)
