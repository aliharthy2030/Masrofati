package sa.harithi.masrofati.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

data class ChartSlice(val value: Float, val color: Color)

/**
 * مخطط دائري مجوّف للتصنيفات. الوصف النصي يُمرَّر لقارئ الشاشة لأن الرسم وحده لا يُقرأ.
 * المحتوى في المنتصف (الإجمالي) يُمرَّر كـ slot.
 */
@Composable
fun DonutChart(
    slices: List<ChartSlice>,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
    thickness: Dp = 26.dp,
    center: @Composable () -> Unit = {},
) {
    val progress = remember(slices) { Animatable(0f) }
    LaunchedEffect(slices) { progress.animateTo(1f, tween(durationMillis = 600)) }
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Box(
        modifier.size(size).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val strokePx = thickness.toPx()
            val inset = strokePx / 2
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(strokePx))
            val total = slices.sumOf { it.value.toDouble() }.toFloat()
            if (total <= 0f) return@Canvas
            val gap = if (slices.size > 1) 1.5f else 0f
            // الاتجاه: يبدأ من الأعلى ويدور مع عقارب الساعة في LTR وعكسها في RTL.
            val dir = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
            var start = -90f
            slices.forEach { s ->
                val sweep = 360f * (s.value / total) * progress.value
                if (sweep > gap) {
                    drawArc(
                        color = s.color,
                        startAngle = if (dir > 0) start + gap / 2 else start - sweep + gap / 2,
                        sweepAngle = sweep - gap,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(strokePx, cap = StrokeCap.Butt),
                    )
                }
                start += dir * sweep
            }
        }
        center()
    }
}

/** أعمدة الإنفاق اليومي؛ الأيام تبدأ من بداية السطر (اليمين في العربية). */
@Composable
fun DailyBarChart(
    values: List<Long>,
    description: String,
    modifier: Modifier = Modifier,
    highlightIndex: Int = -1,
    height: Dp = 140.dp,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val highlight = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val progress = remember(values) { Animatable(0f) }
    LaunchedEffect(values) { progress.animateTo(1f, tween(durationMillis = 500)) }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description },
    ) {
        if (values.isEmpty()) return@Canvas
        val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L).toFloat()
        val slot = size.width / values.size
        val barWidth = (slot * 0.62f).coerceAtLeast(2f)
        val radius = CornerRadius(barWidth / 2, barWidth / 2)
        val rtl = layoutDirection == LayoutDirection.Rtl
        values.forEachIndexed { i, v ->
            val position = if (rtl) values.size - 1 - i else i
            val x = position * slot + (slot - barWidth) / 2
            drawRoundRect(track, Offset(x, 0f), Size(barWidth, size.height), radius)
            if (v > 0) {
                val h = (v / max) * size.height * progress.value
                drawRoundRect(
                    color = if (i == highlightIndex) highlight else barColor,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barWidth, h),
                    cornerRadius = radius,
                )
            }
        }
    }
}
