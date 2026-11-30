package sa.harithi.masrofati.core.data

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.model.CategoryKind

/** التصنيفات العشرة الافتراضية؛ تُنشأ بلغة الجهاز عند أول تشغيل ويمكن تعديلها لاحقًا. */
internal data class DefaultCategory(
    @StringRes val name: Int,
    @ArrayRes val hints: Int,
    val iconKey: String,
    val colorIndex: Int,
    val kind: CategoryKind = CategoryKind.NORMAL,
)

internal val DEFAULT_CATEGORIES = listOf(
    DefaultCategory(R.string.cat_groceries, R.array.hints_groceries, "cart", 0),
    DefaultCategory(R.string.cat_loans, R.array.hints_loans, "loan", 1, CategoryKind.LOAN),
    DefaultCategory(R.string.cat_restaurants, R.array.hints_restaurants, "restaurant", 2),
    DefaultCategory(R.string.cat_personal, R.array.hints_personal, "person", 3),
    DefaultCategory(R.string.cat_charity, R.array.hints_charity, "charity", 4),
    DefaultCategory(R.string.cat_home, R.array.hints_home, "home", 5),
    DefaultCategory(R.string.cat_car, R.array.hints_car, "car", 6),
    DefaultCategory(R.string.cat_health, R.array.hints_health, "health", 7),
    DefaultCategory(R.string.cat_travel, R.array.hints_travel, "travel", 8),
    DefaultCategory(R.string.cat_other, R.array.hints_other, "other", 9, CategoryKind.OTHER),
)
