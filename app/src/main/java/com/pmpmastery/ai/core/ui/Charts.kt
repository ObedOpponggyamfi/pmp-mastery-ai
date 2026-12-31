package com.pmpmastery.ai.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

/** Half-circle gauge. */
@Composable fun Gauge(value: Double, label: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme.primary; val rest = ink.goldSoft; val gold = ink.gold
    Box(modifier.widthIn(max = 260.dp).aspectRatio(1.9f).clearAndSetSemantics { contentDescription = "$label: ${pct(value)}" }, Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width * 0.13f; val r = (size.width - w) / 2; val o = Offset(w / 2, size.height - r - w * 0.15f); val s = Size(r * 2, r * 2)
            drawArc(rest, 180f, 180f, false, o, s, style = Stroke(w)); val sweep = 180f * value.coerceIn(0.0, 1.0).toFloat(); drawArc(c, 180f, sweep, false, o, s, style = Stroke(w))
            if (sweep > 2) { val a = Math.toRadians(180.0 + sweep); val m = Offset(o.x + r + (r * Math.cos(a)).toFloat(), o.y + r + (r * Math.sin(a)).toFloat()); diamond(m, w * 0.62f, gold) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(pct(value), style = MaterialTheme.typography.displaySmall); Muted(label, style = MaterialTheme.typography.labelMedium) }
    }
}
fun DrawScope.diamond(at: Offset, r: Float, c: Color) = drawPath(Path().apply { moveTo(at.x, at.y - r); lineTo(at.x + r, at.y); lineTo(at.x, at.y + r); lineTo(at.x - r, at.y); close() }, c)

/** Progress along a line, with milestones as diamonds. In exams the diamonds are the breaks. */
@Composable fun PathBar(value: Float, marks: List<Float> = emptyList(), modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val rest = ink.line; val gold = ink.gold; val paper = MaterialTheme.colorScheme.background
    Canvas(modifier.fillMaxWidth().height(14.dp)) { val y = size.height / 2; val e = 3.dp.toPx(); val w = size.width - 2 * e; val h = 4.dp.toPx()
        drawLine(rest, Offset(e, y), Offset(e + w, y), h, StrokeCap.Round); if (value > 0) drawLine(color, Offset(e, y), Offset(e + w * value.coerceIn(0f, 1f), y), h, StrokeCap.Round)
        marks.forEach { m -> val at = Offset(e + w * m, y); diamond(at, 7.dp.toPx(), paper); diamond(at, 5.dp.toPx(), if (value >= m) gold else rest) } }
}
@Composable fun HBar(label: String, value: Double, right: String, color: Color = MaterialTheme.colorScheme.primary) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(5.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) { Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium); Text(right, style = MaterialTheme.typography.labelLarge) }
    Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(ink.line)) { Box(Modifier.fillMaxWidth(value.coerceIn(0.0, 1.0).toFloat()).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(color)) }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Key(items: List<Pair<String, Color>>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { items.forEach { (n, c) -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(c)); Muted(n, style = MaterialTheme.typography.labelMedium) } } }

private fun nice(max: Double): Double { if (max <= 0) return 1.0; val p = Math.pow(10.0, Math.floor(Math.log10(max))); return listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0).map { it * p }.first { it >= max - 1e-9 } }
private fun short(v: Double) = if (v >= 1000 && v % 1000 == 0.0) "${(v / 1000).toLong()}k" else com.pmpmastery.engine.Scoring.fmt(Math.round(v * 100) / 100.0)

/** Stacked bars. Each series is a list with one value for each label. */
@Composable fun Bars(labels: List<String>, series: List<Triple<String, List<Double>, Color>>, unit: String = "", modifier: Modifier = Modifier, showValues: Boolean = false) {
    val tm = rememberTextMeasurer(); val st = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant); val grid = ink.line
    val totals = labels.indices.map { i -> series.sumOf { it.second.getOrElse(i) { 0.0 } } }; val top = nice(totals.maxOrNull() ?: 1.0)
    Column(modifier, Arrangement.spacedBy(8.dp)) { if (series.size > 1) Key(series.map { it.first to it.third })
        Canvas(Modifier.fillMaxWidth().height(170.dp).clearAndSetSemantics { contentDescription = labels.indices.joinToString { "${labels[it]}: ${short(totals[it])}$unit" } }) {
            val l = tm.measure(short(top) + unit, st).size.width + 8.dp.toPx(); val b = 20.dp.toPx(); val h = size.height - b - 8.dp.toPx(); val t0 = 8.dp.toPx()
            for (k in 0..2) { val y = t0 + h * (1 - k / 2f); drawLine(grid, Offset(l, y), Offset(size.width, y), 1f); val m = tm.measure(short(top * k / 2) + unit, st); drawText(m, topLeft = Offset(l - m.size.width - 6.dp.toPx(), y - m.size.height / 2)) }
            val step = (size.width - l) / labels.size.coerceAtLeast(1); val bw = minOf(step * 0.62f, 34.dp.toPx())
            labels.forEachIndexed { i, n -> val x = l + step * i + (step - bw) / 2; var y = t0 + h
                series.forEach { s -> val v = s.second.getOrElse(i) { 0.0 }; val bh = (h * v / top).toFloat(); if (bh > 0.5f) { y -= bh; drawRoundRect(s.third, Offset(x, y), Size(bw, (bh - 1.5f).coerceAtLeast(1f)), CornerRadius(3.dp.toPx())) } }
                val m = tm.measure(n, st); if (labels.size <= 8 || i % ((labels.size + 7) / 8) == 0) drawText(m, topLeft = Offset(l + step * i + (step - m.size.width) / 2, size.height - m.size.height))
                if (showValues && totals[i] > 0) { val q = tm.measure(short(totals[i]), st); drawText(q, topLeft = Offset(l + step * i + (step - q.size.width) / 2, (y - q.size.height - 1).coerceAtLeast(0f))) } }
        } }
}
/** Lines. A series whose name contains "limit" or "Target" is drawn as a thin dashed guide. */
@Composable fun Lines(labels: List<String>, series: List<Triple<String, List<Double>, Color>>, unit: String = "", modifier: Modifier = Modifier, zero: Boolean = true, max: Double? = null) {
    val tm = rememberTextMeasurer(); val st = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant); val grid = ink.line; val dot = MaterialTheme.colorScheme.surfaceContainerLowest
    val all = series.flatMap { it.second }; val hi = max ?: if (zero) nice(all.maxOrNull() ?: 1.0) else (all.maxOrNull() ?: 1.0) + 1; val lo = if (zero) 0.0 else (all.minOrNull() ?: 0.0) - 1
    Column(modifier, Arrangement.spacedBy(8.dp)) { if (series.size > 1) Key(series.map { it.first to it.third })
        Canvas(Modifier.fillMaxWidth().height(180.dp).clearAndSetSemantics { contentDescription = series.joinToString(". ") { s -> s.first + ": " + s.second.indices.joinToString { "${labels.getOrElse(it) { "" }} ${short(s.second[it])}$unit" } } }) {
            val l = maxOf(tm.measure(short(hi) + unit, st).size.width, tm.measure(short(lo) + unit, st).size.width) + 14.dp.toPx(); val t0 = 8.dp.toPx(); val h = size.height - 20.dp.toPx() - t0; val w = size.width - l - 8.dp.toPx()
            fun y(v: Double) = t0 + (h * (1 - (v - lo) / (hi - lo))).toFloat()
            fun x(i: Int) = l + if (labels.size < 2) w / 2 else w * i / (labels.size - 1)
            for (k in 0..2) { val v = lo + (hi - lo) * k / 2; drawLine(grid, Offset(l - 6.dp.toPx(), y(v)), Offset(size.width, y(v)), 1f); val m = tm.measure(short(v) + unit, st); drawText(m, topLeft = Offset(l - m.size.width - 12.dp.toPx(), y(v) - m.size.height / 2)) }
            series.forEach { s -> val guide = s.first.contains("limit", true) || s.first == "Target"; val p = Path(); s.second.forEachIndexed { i, v -> if (i == 0) p.moveTo(x(i), y(v)) else p.lineTo(x(i), y(v)) }
                drawPath(p, s.third, style = Stroke((if (guide) 1.3f else 2.4f) * density, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = if (guide) PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) else null))
                if (!guide) s.second.forEachIndexed { i, v -> drawCircle(s.third, 4.dp.toPx(), Offset(x(i), y(v))); drawCircle(dot, 2.dp.toPx(), Offset(x(i), y(v))) } }
            val every = (labels.size + 6) / 7; labels.forEachIndexed { i, n -> if (i % every == 0) { val m = tm.measure(n, st); drawText(m, topLeft = Offset((x(i) - m.size.width / 2).coerceIn(0f, size.width - m.size.width), size.height - m.size.height)) } }
        } }
}
