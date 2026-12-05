package sa.harithi.masrofati.core.domain

import java.time.LocalDate
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.core.model.DEFAULT_LOANS_SECTION_ID
import sa.harithi.masrofati.core.model.Expense
import sa.harithi.masrofati.core.model.Loan

/**
 * حسابات التحليل «الذكية» دوال نقية بلا Android، فتُختبر بسهولة.
 * السلف تُحتسب ضمن الإنفاق في الفترة التي أُعطيت فيها (مبلغ خرج من الجيب)،
 * ويُتابَع استردادها منفصلًا في شاشة السلف.
 */

/** حركة إنفاق موحّدة: مصروف أو سلفة. */
data class Spending(val amount: Long, val categoryId: Long, val date: LocalDate)

fun buildSpending(expenses: List<Expense>, loans: List<Loan>, categories: List<Category>): List<Spending> {
    val loanCategoryId = categories.firstOrNull { it.kind == CategoryKind.LOAN }?.id
    val fromExpenses = expenses.map { Spending(it.amount, it.categoryId, it.date) }
    val fromLoans = if (loanCategoryId == null) {
        emptyList()
    } else {
        // سلف قسم «السلف» فقط تُعد إنفاقًا؛ الأقسام الأخرى للمتابعة ولا تؤثر في الإحصاءات.
        loans.filter { it.sectionId == DEFAULT_LOANS_SECTION_ID }.map { Spending(it.amount, loanCategoryId, it.date) }
    }
    return fromExpenses + fromLoans
}

fun List<Spending>.inPeriod(period: FinancialPeriod): List<Spending> = filter { it.date in period }

data class CategoryTotal(
    val category: Category,
    val amount: Long,
    /** الحصة من الإجمالي بين 0 و1. */
    val share: Float,
)

/** إجمالي كل تصنيف (الأكبر أولًا)، مع إسقاط التصنيفات الصفرية. */
fun categoryTotals(spending: List<Spending>, categories: List<Category>): List<CategoryTotal> {
    val total = spending.sumOf { it.amount }
    if (total == 0L) return emptyList()
    val byId = categories.associateBy { it.id }
    return spending.groupBy { it.categoryId }
        .mapNotNull { (id, items) ->
            val category = byId[id] ?: return@mapNotNull null
            val sum = items.sumOf { it.amount }
            CategoryTotal(category, sum, sum.toFloat() / total)
        }
        .sortedByDescending { it.amount }
}

/** إجمالي كل يوم في الفترة، بترتيب الأيام. */
fun dailyTotals(spending: List<Spending>, period: FinancialPeriod): List<Long> {
    val sums = LongArray(period.lengthInDays)
    spending.forEach { s ->
        if (s.date in period) {
            val index = (s.date.toEpochDay() - period.start.toEpochDay()).toInt()
            sums[index] += s.amount
        }
    }
    return sums.toList()
}

/** نسبة التغير المئوية؛ null إن لم يكن هناك أساس للمقارنة. */
fun percentChange(current: Long, previous: Long): Int? {
    if (previous <= 0L) return null
    return Math.round((current - previous) * 100.0 / previous).toInt()
}

sealed interface Insight {
    /** تجاوز ميزانية تصنيف. */
    data class CategoryOverBudget(val categoryName: String, val overBy: Long) : Insight

    /** اقتراب تصنيف من ميزانيته (80% فأكثر). */
    data class CategoryNearBudget(val categoryName: String, val percent: Int) : Insight

    /** تجاوز الميزانية العامة. */
    data class OverallOverBudget(val overBy: Long) : Insight

    /** أكثر تصنيف استهلاكًا وحصته. */
    data class TopCategory(val categoryName: String, val percent: Int) : Insight

    /** وتيرة الإنفاق مقارنة بالفترة نفسها من الشهر الماضي. */
    data class PaceVsLastPeriod(val percent: Int) : Insight

    /** لا إنفاق اليوم حتى الآن (تشجيع). */
    data object NoSpendingToday : Insight
}

data class BudgetStatus(
    val budget: Long,
    val spent: Long,
    val remaining: Long,
    /** المبلغ المتاح يوميًا لما تبقى من الفترة (شاملًا اليوم). */
    val dailyAllowance: Long,
    val progress: Float,
)

fun budgetStatus(budget: Long, spent: Long, period: FinancialPeriod, today: LocalDate): BudgetStatus? {
    if (budget <= 0L) return null
    val remaining = budget - spent
    val days = period.remainingDays(today).coerceAtLeast(1)
    return BudgetStatus(
        budget = budget,
        spent = spent,
        remaining = remaining,
        dailyAllowance = if (remaining > 0) remaining / days else 0L,
        progress = (spent.toFloat() / budget).coerceIn(0f, 1f),
    )
}

/**
 * يولّد ملاحظات مختصرة مرتبة حسب الأهمية: التجاوزات أولًا، ثم التحذيرات، ثم المعلومات.
 * @param current إنفاق الفترة الحالية، @param previous إنفاق الفترة السابقة.
 */
fun computeInsights(
    current: List<Spending>,
    previous: List<Spending>,
    categories: List<Category>,
    overallBudget: Long,
    period: FinancialPeriod,
    today: LocalDate,
    maxItems: Int = 4,
): List<Insight> {
    val result = mutableListOf<Insight>()
    val total = current.sumOf { it.amount }
    val byCategory = current.groupBy { it.categoryId }.mapValues { (_, v) -> v.sumOf { it.amount } }

    if (overallBudget > 0 && total > overallBudget) {
        result += Insight.OverallOverBudget(total - overallBudget)
    }

    val warnings = mutableListOf<Insight>()
    categories.filter { it.monthlyBudget > 0 }.forEach { c ->
        val spent = byCategory[c.id] ?: 0L
        when {
            spent > c.monthlyBudget -> result += Insight.CategoryOverBudget(c.name, spent - c.monthlyBudget)
            spent * 100 >= c.monthlyBudget * 80 ->
                warnings += Insight.CategoryNearBudget(c.name, (spent * 100 / c.monthlyBudget).toInt())
        }
    }
    result += warnings

    // المقارنة بنفس عدد الأيام من الفترة السابقة لتكون عادلة في منتصف الشهر.
    val elapsed = period.elapsedDays(today)
    if (elapsed > 0) {
        val prevPeriod = period.previous()
        val prevCutoff = prevPeriod.start.plusDays(elapsed.toLong())
        val prevSoFar = previous.filter { it.date in prevPeriod && it.date.isBefore(prevCutoff) }
            .sumOf { it.amount }
        val currentSoFar = current.filter { !it.date.isAfter(today) }.sumOf { it.amount }
        percentChange(currentSoFar, prevSoFar)?.let { change ->
            if (change >= 10 || change <= -10) result += Insight.PaceVsLastPeriod(change)
        }
    }

    if (total > 0) {
        val (topId, topAmount) = byCategory.maxBy { it.value }
        val name = categories.firstOrNull { it.id == topId }?.name
        val percent = Math.round(topAmount * 100.0 / total).toInt()
        if (name != null && byCategory.size > 1) result += Insight.TopCategory(name, percent)
    }

    if (today in period && current.none { it.date == today }) {
        result += Insight.NoSpendingToday
    }

    return result.take(maxItems)
}

// ───────────── الأسبوع (من السبت إلى الجمعة) ─────────────

/** بداية الأسبوع (السبت) الذي يقع فيه [date]. */
fun weekStart(date: LocalDate): LocalDate =
    date.minusDays(((date.dayOfWeek.value - java.time.DayOfWeek.SATURDAY.value + 7) % 7).toLong())

data class WeekStats(
    val start: LocalDate,
    /** سبعة مبالغ: السبت أولًا ثم بقية الأيام حتى الجمعة. */
    val totals: List<Long>,
    /** فهرس أعلى يوم صرفًا، أو -1 إن لم يوجد صرف. */
    val maxIndex: Int,
    /** فهرس أقل يوم صرفًا من الأيام المنقضية، أو -1 إن تساوت أو لم يوجد. */
    val minIndex: Int,
    /** عدد الأيام المنقضية من الأسبوع (حتى اليوم شاملًا). */
    val elapsedDays: Int,
) {
    val total: Long get() = totals.sum()
    val end: LocalDate get() = start.plusDays(6)
}

fun weekStats(spending: List<Spending>, start: LocalDate, today: LocalDate): WeekStats {
    val totals = LongArray(7)
    spending.forEach { s ->
        val index = (s.date.toEpochDay() - start.toEpochDay()).toInt()
        if (index in 0..6) totals[index] += s.amount
    }
    val elapsed = when {
        today.isBefore(start) -> 0
        today.isAfter(start.plusDays(6)) -> 7
        else -> (today.toEpochDay() - start.toEpochDay()).toInt() + 1
    }
    val max = totals.maxOrNull() ?: 0L
    val maxIndex = if (max > 0) totals.indexOfFirst { it == max } else -1
    val elapsedTotals = totals.take(elapsed)
    val min = elapsedTotals.minOrNull()
    val minIndex = if (min != null && elapsedTotals.size > 1 && min != max) elapsedTotals.indexOfFirst { it == min } else -1
    return WeekStats(start, totals.toList(), maxIndex, minIndex, elapsed)
}

// ───────────── التقارير بفترات مرنة ─────────────

enum class BucketSize { DAY, MONTH }

/** مجاميع مقسّمة على أيام (للفترات حتى شهرين) أو أشهر (لما هو أطول). */
data class Buckets(val size: BucketSize, val starts: List<LocalDate>, val totals: List<Long>) {
    val maxIndex: Int get() = (totals.maxOrNull() ?: 0L).let { max -> if (max > 0) totals.indexOf(max) else -1 }
}

fun bucketTotals(spending: List<Spending>, start: LocalDate, endExclusive: LocalDate): Buckets {
    val days = (endExclusive.toEpochDay() - start.toEpochDay()).coerceAtLeast(1)
    return if (days <= 62) {
        val starts = (0 until days).map { start.plusDays(it) }
        val totals = LongArray(days.toInt())
        spending.forEach { s ->
            val i = (s.date.toEpochDay() - start.toEpochDay()).toInt()
            if (i in totals.indices) totals[i] += s.amount
        }
        Buckets(BucketSize.DAY, starts, totals.toList())
    } else {
        val first = java.time.YearMonth.from(start)
        val last = java.time.YearMonth.from(endExclusive.minusDays(1))
        val months = generateSequence(first) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }.toList()
        val index = months.withIndex().associate { (i, m) -> m to i }
        val totals = LongArray(months.size)
        spending.forEach { s ->
            if (!s.date.isBefore(start) && s.date.isBefore(endExclusive)) {
                index[java.time.YearMonth.from(s.date)]?.let { totals[it] += s.amount }
            }
        }
        Buckets(BucketSize.MONTH, months.map { it.atDay(1) }, totals.toList())
    }
}
