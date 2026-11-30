package sa.harithi.masrofati.core.common

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * الشهر المالي: من يوم البداية (1 إلى 28) حتى اليوم السابق له في الشهر التالي.
 * مثال: بداية 27 ← الفترة من 27 أكتوبر حتى 26 نوفمبر (مناسب لموعد الراتب).
 * النهاية حصرية (endExclusive) لتسهيل الاستعلام: epochDay >= start AND epochDay < end.
 */
data class FinancialPeriod(
    val start: LocalDate,
    val endExclusive: LocalDate,
) {
    val lengthInDays: Int get() = ChronoUnit.DAYS.between(start, endExclusive).toInt()

    val lastDay: LocalDate get() = endExclusive.minusDays(1)

    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && date.isBefore(endExclusive)

    /** عدد الأيام المنقضية من الفترة حتى [today] شاملًا اليوم (بين 0 وطول الفترة). */
    fun elapsedDays(today: LocalDate): Int = when {
        today.isBefore(start) -> 0
        !today.isBefore(endExclusive) -> lengthInDays
        else -> ChronoUnit.DAYS.between(start, today).toInt() + 1
    }

    /** الأيام المتبقية شاملًا اليوم. */
    fun remainingDays(today: LocalDate): Int = lengthInDays - elapsedDays(today) + if (today in this) 1 else 0

    fun shift(months: Long): FinancialPeriod {
        val newStart = start.plusMonths(months)
        return FinancialPeriod(newStart, newStart.plusMonths(1))
    }

    fun previous(): FinancialPeriod = shift(-1)

    companion object {
        const val MIN_START_DAY = 1
        const val MAX_START_DAY = 28

        fun containing(date: LocalDate, startDay: Int): FinancialPeriod {
            val day = startDay.coerceIn(MIN_START_DAY, MAX_START_DAY)
            val start = if (date.dayOfMonth >= day) {
                date.withDayOfMonth(day)
            } else {
                date.minusMonths(1).withDayOfMonth(day)
            }
            return FinancialPeriod(start, start.plusMonths(1))
        }
    }
}
