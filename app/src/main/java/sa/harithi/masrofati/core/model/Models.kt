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
