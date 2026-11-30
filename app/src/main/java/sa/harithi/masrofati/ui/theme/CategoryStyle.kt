package sa.harithi.masrofati.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import sa.harithi.masrofati.R

/**
 * ألوان التصنيفات لوحة بيانات (Data palette) مستقلة عن ألوان الواجهة، لأن الرسم البياني
 * يحتاج عشرة ألوان متمايزة. كل لون له درجة للوضع الفاتح وأخرى أفتح للداكن بتباين كافٍ.
 */
private val LightCategoryColors = listOf(
    Color(0xFF2E7D32), // أخضر
    Color(0xFF6A1B9A), // بنفسجي
    Color(0xFFE65100), // برتقالي
    Color(0xFF1565C0), // أزرق
    Color(0xFF00897B), // فيروزي
    Color(0xFF8D6E63), // بني
    Color(0xFF455A64), // رمادي مزرق
    Color(0xFFC62828), // أحمر
    Color(0xFF0277BD), // سماوي
    Color(0xFF757575), // رمادي
    Color(0xFFAD1457), // وردي
    Color(0xFF9E9D24), // زيتي
)

private val DarkCategoryColors = listOf(
    Color(0xFF81C784),
    Color(0xFFCE93D8),
    Color(0xFFFFB74D),
    Color(0xFF90CAF9),
    Color(0xFF80CBC4),
    Color(0xFFBCAAA4),
    Color(0xFFB0BEC5),
    Color(0xFFEF9A9A),
    Color(0xFF81D4FA),
    Color(0xFFE0E0E0),
    Color(0xFFF48FB1),
    Color(0xFFE6EE9C),
)

val CategoryColorCount: Int get() = LightCategoryColors.size

@Composable
@ReadOnlyComposable
fun categoryColor(index: Int): Color {
    val list = if (isSystemInDarkThemeCompat()) DarkCategoryColors else LightCategoryColors
    return list[Math.floorMod(index, list.size)]
}

// يقرأ الوضع الفعلي من الثيم (قد يختلف عن النظام إن اختار المستخدم وضعًا يدويًا).
@Composable
@ReadOnlyComposable
private fun isSystemInDarkThemeCompat(): Boolean = LocalDarkTheme.current

/** أيقونات التصنيفات المتاحة للاختيار؛ المفتاح يُخزَّن في قاعدة البيانات. */
val CategoryIconKeys: List<String> = listOf(
    "cart", "loan", "restaurant", "person", "charity", "home", "car", "health", "travel", "other",
    "cafe", "school", "mobile", "pets", "games", "gift", "clothes", "fuel", "payments", "mosque",
    "bolt", "savings",
)

@DrawableRes
fun categoryIconRes(key: String): Int = when (key) {
    "cart" -> R.drawable.ic_shopping_cart
    "loan" -> R.drawable.ic_handshake
    "restaurant" -> R.drawable.ic_restaurant
    "person" -> R.drawable.ic_person
    "charity" -> R.drawable.ic_volunteer_activism
    "home" -> R.drawable.ic_home
    "car" -> R.drawable.ic_directions_car
    "health" -> R.drawable.ic_medical_services
    "travel" -> R.drawable.ic_flight
    "cafe" -> R.drawable.ic_local_cafe
    "school" -> R.drawable.ic_school
    "mobile" -> R.drawable.ic_mobile
    "pets" -> R.drawable.ic_pets
    "games" -> R.drawable.ic_sports_esports
    "gift" -> R.drawable.ic_redeem
    "clothes" -> R.drawable.ic_checkroom
    "fuel" -> R.drawable.ic_local_gas_station
    "payments" -> R.drawable.ic_payments
    "mosque" -> R.drawable.ic_mosque
    "bolt" -> R.drawable.ic_bolt
    "savings" -> R.drawable.ic_savings
    else -> R.drawable.ic_category
}
