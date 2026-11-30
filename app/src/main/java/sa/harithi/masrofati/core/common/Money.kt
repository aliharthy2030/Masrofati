package sa.harithi.masrofati.core.common

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * المبالغ تُخزَّن دائمًا بالهللة (Long) لتجنّب أخطاء الكسور العشرية في Double.
 * 1 ريال = 100 هللة.
 */
object Money {
    /** أقصى مبلغ لعملية واحدة: عشرة ملايين ريال. */
    const val MAX_HALALAS: Long = 10_000_000_00L

    /**
     * يحوّل نص المستخدم إلى هللات. يقبل الأرقام العربية الهندية (٠-٩) والفارسية (۰-۹)
     * والفاصلة العشرية العربية «٫» أو النقطة أو الفاصلة. يعيد null إن كان النص غير صالح.
     */
    fun parseToHalalas(input: String): Long? {
        var normalized = normalizeDigits(input)
            .replace("٬", "")
            .replace(" ", "")
            .replace(" ", "")
            .replace('٫', '.')
        // الفاصلة «,» فاصلة آلاف (1,000) إلا إذا جاءت وحدها وبعدها رقم أو رقمان (12,5 = 12.5).
        normalized = if ('.' !in normalized && Regex("^\\d+,\\d{1,2}$").matches(normalized)) {
            normalized.replace(',', '.')
        } else {
            normalized.replace(",", "")
        }
        if (normalized.isEmpty() || normalized == ".") return null
        if (normalized.count { it == '.' } > 1) return null
        if (!normalized.all { it.isDigit() || it == '.' }) return null
        return try {
            val value = BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP).movePointRight(2)
            val halalas = value.longValueExact()
            if (halalas <= 0L || halalas > MAX_HALALAS) null else halalas
        } catch (e: ArithmeticException) {
            null
        } catch (e: NumberFormatException) {
            null
        }
    }

    /** يحوّل الأرقام العربية الهندية والفارسية إلى أرقام لاتينية. */
    fun normalizeDigits(input: String): String = buildString(input.length) {
        input.forEach { c ->
            append(
                when (c) {
                    in '٠'..'٩' -> '0' + (c - '٠')
                    in '۰'..'۹' -> '0' + (c - '۰')
                    else -> c
                },
            )
        }
    }

    /** نص قابل للتحرير في حقل الإدخال (بأرقام لاتينية) من قيمة مخزّنة. */
    fun toEditableText(halalas: Long): String {
        val value = BigDecimal.valueOf(halalas).movePointLeft(2).stripTrailingZeros()
        return value.toPlainString()
    }

    /** تنسيق للعرض حسب لغة الواجهة؛ يُظهر الهللات فقط إن وُجدت. */
    fun format(halalas: Long, locale: Locale): String {
        val format = NumberFormat.getNumberInstance(locale).apply {
            val hasFraction = halalas % 100L != 0L
            minimumFractionDigits = if (hasFraction) 2 else 0
            maximumFractionDigits = 2
            isGroupingUsed = true
        }
        return format.format(BigDecimal.valueOf(halalas).movePointLeft(2))
    }

    /** نسبة مئوية صحيحة للعرض (مثل 35). */
    fun formatPercent(percent: Int, locale: Locale): String =
        NumberFormat.getIntegerInstance(locale).format(percent.toLong())
}
