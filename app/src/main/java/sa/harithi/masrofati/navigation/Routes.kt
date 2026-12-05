package sa.harithi.masrofati.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// مسارات آمنة الأنواع (Type-safe)، تُحفظ عبر تدوير الشاشة وموت العملية.

/** الشاشة الرئيسية بتبويباتها الأربعة. */
@Serializable
data object MainRoute : NavKey

/** إضافة مصروف (expenseId = 0) أو تعديله؛ startAsLoan يفتح النموذج على تصنيف السلف. */
@Serializable
data class AddExpenseRoute(val expenseId: Long = 0L, val startAsLoan: Boolean = false) : NavKey

@Serializable
data class LoanDetailRoute(val loanId: Long) : NavKey

@Serializable
data object CategoriesRoute : NavKey

@Serializable
data object SettingsRoute : NavKey

/** قسم من الأقسام المرنة (سلف، التزامات، ملاحظات…). */
@Serializable
data class SectionDetailRoute(val sectionId: Long) : NavKey
