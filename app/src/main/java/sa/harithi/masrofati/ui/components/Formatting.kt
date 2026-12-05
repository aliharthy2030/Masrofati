package sa.harithi.masrofati.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.util.Locale
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.common.Money

/** لغة الواجهة الحالية (تتبع «لغة التطبيق» في إعدادات أندرويد 13+). */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** «١٢٥ ر.س» أو «SAR 125». */
@Composable
@ReadOnlyComposable
fun money(halalas: Long): String = stringResource(R.string.amount_sar, Money.format(halalas, currentLocale()))

@Composable
@ReadOnlyComposable
fun percent(value: Int): String = stringResource(R.string.percent_value, Money.formatPercent(value, currentLocale()))

@Composable
@ReadOnlyComposable
fun shortDate(date: LocalDate): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).localized(currentLocale()).format(date)

/** عنوان يوم في السجل: «اليوم» أو «أمس» أو «الاثنين ٢٤ نوفمبر». */
@Composable
@ReadOnlyComposable
fun dayHeader(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.today)
    today.minusDays(1) -> stringResource(R.string.yesterday)
    else -> DateTimeFormatter.ofPattern("EEEE d MMMM").localized(currentLocale()).format(date)
}

/** اسم الفترة: «نوفمبر ٢٠٢٦» إن بدأت بأول الشهر، وإلا «٢٧ أكتوبر – ٢٦ نوفمبر». */
@Composable
@ReadOnlyComposable
fun periodLabel(period: FinancialPeriod): String {
    val locale = currentLocale()
    return if (period.start.dayOfMonth == 1) {
        DateTimeFormatter.ofPattern("LLLL yyyy").localized(locale).format(period.start)
    } else {
        val f = DateTimeFormatter.ofPattern("d MMM").localized(locale)
        stringResource(R.string.period_range, f.format(period.start), f.format(period.lastDay))
    }
}

/**
 * يطبّق لغة الواجهة على المنسّق مع أرقامها أيضًا (DecimalStyle)، فتظهر التواريخ
 * بالأرقام نفسها التي تظهر بها المبالغ بدل خلط «٢٠٢٦» و«2026».
 */
fun DateTimeFormatter.localized(locale: Locale): DateTimeFormatter =
    withLocale(locale).withDecimalStyle(DecimalStyle.of(locale))

/** رقم صحيح بأرقام لغة الواجهة. */
@Composable
@ReadOnlyComposable
fun localNumber(value: Long): String = java.text.NumberFormat.getIntegerInstance(currentLocale()).format(value)
