package sa.harithi.masrofati.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import sa.harithi.masrofati.R

// خط Readex Pro (رخصة SIL OFL) بأوزانه الثلاثة؛ ملفاته مدمجة (عربي + لاتيني) في res/font.
val ReadexPro = FontFamily(
    Font(R.font.readex_pro_regular, FontWeight.Normal),
    Font(R.font.readex_pro_medium, FontWeight.Medium),
    Font(R.font.readex_pro_bold, FontWeight.Bold),
)

private val base = Typography()

private fun TextStyle.readex(weight: FontWeight? = null, arabicLineHeight: Boolean = false): TextStyle {
    val withFont = copy(fontFamily = ReadexPro, fontWeight = weight ?: fontWeight)
    // الحروف العربية أطول عموديًا، فارتفاع السطر للنصوص الطويلة أكبر قليلًا.
    return if (arabicLineHeight) withFont.copy(lineHeight = (fontSize.value * 1.6f).sp) else withFont
}

val AppTypography = Typography(
    displayLarge = base.displayLarge.readex(FontWeight.Bold),
    displayMedium = base.displayMedium.readex(FontWeight.Bold),
    displaySmall = base.displaySmall.readex(FontWeight.Bold),
    headlineLarge = base.headlineLarge.readex(FontWeight.Bold),
    headlineMedium = base.headlineMedium.readex(FontWeight.Bold),
    headlineSmall = base.headlineSmall.readex(FontWeight.Medium),
    titleLarge = base.titleLarge.readex(FontWeight.Medium),
    titleMedium = base.titleMedium.readex(FontWeight.Medium),
    titleSmall = base.titleSmall.readex(FontWeight.Medium),
    bodyLarge = base.bodyLarge.readex(arabicLineHeight = true),
    bodyMedium = base.bodyMedium.readex(arabicLineHeight = true),
    bodySmall = base.bodySmall.readex(arabicLineHeight = true),
    labelLarge = base.labelLarge.readex(FontWeight.Medium),
    labelMedium = base.labelMedium.readex(FontWeight.Medium),
    labelSmall = base.labelSmall.readex(FontWeight.Medium),
)
