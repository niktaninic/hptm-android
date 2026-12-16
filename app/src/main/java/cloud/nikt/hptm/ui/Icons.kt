package cloud.nikt.hptm.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** icons like the web panel: 1.75 stroke on a 24 grid, SVG paths (circles written as arcs). */
private fun icon(name: String, vararg paths: String): ImageVector {
    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    for (d in paths) b.addPath(
        PathParser().parsePathString(d).toNodes(),
        stroke = SolidColor(Color.White), strokeLineWidth = 1.75f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    )
    return b.build()
}

private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0"

object HIcons {
    val Sun = icon("sun", circle(12f, 12f, 4f), "M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4")
    val Moon = icon("moon", "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z")
    val Traffic = icon("traffic", "M10 2.5h4a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2v-15a2 2 0 0 1 2-2z", circle(12f, 7f, 1.4f), circle(12f, 12f, 1.4f), circle(12f, 17f, 1.4f))
    val Signs = icon("signs", "M12 3l9 16H3z", "M12 10v4M12 17h.01")
    val Plus = icon("plus", "M12 5v14M5 12h14")
    val Swap = icon("swap", "M7 4v16M7 4L4 7M7 4l3 3M17 20V4M17 20l-3-3M17 20l3-3")
    val X = icon("x", "M6 6l12 12M18 6L6 18")
    val Pause = icon("pause", "M9 5v14M15 5v14")
    val Play = icon("play", "M7 4.5v15l12-7.5z")
    val Stop = icon("stop", "M7 6h10a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z")
    val Fuel = icon("fuel", "M4 21V5a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v16M3 21h12M4 10h10M14 8l3 2v7a1.5 1.5 0 0 0 3 0V8l-3-3")
    val Coffee = icon("coffee", "M4 9h12v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM16 10h1.5a2.5 2.5 0 0 1 0 5H16M8 3v3M12 3v3")
    val Clock = icon("clock", circle(12f, 12f, 9f), "M12 7v5l3 2")
    val Trash = icon("trash", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13")
    val Arrow = icon("arrow", "M5 12h14M13 6l6 6-6 6")
    val Save = icon("save", "M6 3h10l4 4v14H4V3zM8 3v5h7V3M8 21v-7h8v7")
    val Search = icon("search", circle(11f, 11f, 6.5f), "M16 16l4.5 4.5")
    val Map = icon("map", "M3 6l6-2 6 2 6-2v14l-6 2-6-2-6 2z", "M9 4v14M15 6v14")
    val Check = icon("check", "M5 12.5l4.5 4.5L19 7.5")
    val Phone = icon("phone", "M9 2.5h6a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2v-15a2 2 0 0 1 2-2z", "M11 18.5h2")
}
