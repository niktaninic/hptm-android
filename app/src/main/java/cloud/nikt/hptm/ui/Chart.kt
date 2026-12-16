package cloud.nikt.hptm.ui

import cloud.nikt.hptm.i18n.t
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/**
 * wykres prędkości po kilometrach (to samo co w panelu): linia = jak jedzie, przerywane schodki = limit.
 * dotknij / przeciągnij, żeby odczytać km, prędkość i limit.
 */
@Composable
fun SpeedChart(data: List<List<Double>>, modifier: Modifier = Modifier) {
    if (data.size < 2) return
    val a = MaterialTheme.colorScheme.primary
    var pick by remember(data) { mutableStateOf<Int?>(null) }
    val maxKm = data.last()[0].coerceAtLeast(0.1)
    val top = maxOf(60.0, ceil(data.maxOf { maxOf(it[1], it.getOrElse(2) { 0.0 }) } / 20) * 20)
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(14.dp).height(2.dp).background(a))
            Text("  prędkość", fontSize = 12.sp, color = Hp.dim)
            Spacer(Modifier.width(14.dp))
            Box(Modifier.width(14.dp).height(1.5.dp).background(Hp.dim))
            Text("  limit", fontSize = 12.sp, color = Hp.dim)
            Spacer(Modifier.weight(1f))
            pick?.let { i ->
                val d = data[i]
                Text(
                    String.format(Locale.ROOT, "km %.1f · %d km/h", d[0], d[1].toInt()) + if (d.getOrElse(2) { 0.0 } > 0) " · " + t("limit") + " ${d[2].toInt()}" else "",
                    fontSize = 11.sp, fontFamily = Mono,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        fun nearest(xPx: Float, w: Float): Int {
            val km = (xPx / w) * maxKm
            return data.indices.minBy { abs(data[it][0] - km) }
        }
        Canvas(
            Modifier.fillMaxWidth().height(130.dp)
                .pointerInput(data) { detectTapGestures { pick = nearest(it.x, size.width.toFloat()) } }
                .pointerInput(data) { detectDragGestures(onDragEnd = {}) { c, _ -> pick = nearest(c.position.x, size.width.toFloat()) } },
        ) {
            val w = size.width
            val h = size.height
            fun x(km: Double) = (km / maxKm * w).toFloat()
            fun y(v: Double) = (h - v / top * h).toFloat()
            for (v in listOf(0.0, top / 2, top)) drawLine(Hp.line, Offset(0f, y(v)), Offset(w, y(v)), 1f)
            // limit - schodki, przerwa tam, gdzie nie wiadomo
            val lim = Path()
            var open = false
            for (i in data.indices) {
                val l = data[i].getOrElse(2) { 0.0 }
                if (l <= 0) { open = false; continue }
                if (!open) { lim.moveTo(x(data[i][0]), y(l)); open = true }
                else { lim.lineTo(x(data[i][0]), y(data[i - 1][2])); lim.lineTo(x(data[i][0]), y(l)) }
            }
            drawPath(lim, Hp.dim, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
            val sp = Path()
            data.forEachIndexed { i, d -> if (i == 0) sp.moveTo(x(d[0]), y(d[1])) else sp.lineTo(x(d[0]), y(d[1])) }
            drawPath(sp, a, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
            pick?.let { i ->
                val d = data[i]
                drawLine(Hp.ink.copy(alpha = 0.35f), Offset(x(d[0]), 0f), Offset(x(d[0]), h), 1f)
                drawCircle(Hp.bg, 6.dp.toPx(), Offset(x(d[0]), y(d[1])))
                drawCircle(a, 4.dp.toPx(), Offset(x(d[0]), y(d[1])))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            Text("0", fontSize = 10.sp, fontFamily = Mono, color = Hp.faint)
            Spacer(Modifier.weight(1f))
            Text(t("{v} km/h max skali", "v" to top.toInt()) + " · ${maxKm.toInt()} km", fontSize = 10.sp, fontFamily = Mono, color = Hp.faint)
        }
    }
}
