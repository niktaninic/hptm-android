package cloud.nikt.hptm.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cloud.nikt.hptm.R

/*
 * "Tachograph" - same look as the web panel: graphite asphalt, one accent (road-sign yellow, changeable),
 * a condensed face for headings, digits like a speedometer, lines instead of cards with shadows.
 */
object Hp {
    val bg = Color(0xFF0E0F0C)
    val panel = Color(0xFF141510)
    val raise = Color(0xFF1B1C16)
    val line = Color(0xFF2A2B23)
    val line2 = Color(0xFF3A3B31)
    val ink = Color(0xFFECE7D8)
    val dim = Color(0xFF948F7E)
    val faint = Color(0xFF5F5B4F)
    val go = Color(0xFF8FDC6A)
    val hold = Color(0xFFFFB02E)
    val bad = Color(0xFFFF5B45)
    val done = Color(0xFF63B3FF)
}

/** accent colours to pick from (same as the panel): colour and the text on it. */
val ACCENTS = listOf(
    "znak" to (Color(0xFFFFC61A) to Color(0xFF171300)),
    "neon" to (Color(0xFF3EF0C8) to Color(0xFF00140F)),
    "sygnał" to (Color(0xFFFF5B45) to Color(0xFF1A0500)),
    "lód" to (Color(0xFF7CC4FF) to Color(0xFF001426)),
    "fiolet" to (Color(0xFFC69BFF) to Color(0xFF12002A)),
)

fun accentColor(name: String) = (ACCENTS.firstOrNull { it.first == name } ?: ACCENTS[0]).second.first
fun accentInk(name: String) = (ACCENTS.firstOrNull { it.first == name } ?: ACCENTS[0]).second.second

val Cond = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_extrabold_italic, FontWeight.ExtraBold, FontStyle.Italic),
)
val Body = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)
val Mono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.jetbrains_mono, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

@Composable
fun HptmTheme(accent: String, content: @Composable () -> Unit) {
    val a = accentColor(accent)
    val body = TextStyle(fontFamily = Body, fontSize = 15.sp, color = Hp.ink)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = a, onPrimary = accentInk(accent), secondary = a, onSecondary = accentInk(accent),
            background = Hp.bg, surface = Hp.panel, surfaceVariant = Hp.raise, surfaceContainer = Hp.panel,
            surfaceContainerHigh = Hp.raise, surfaceContainerHighest = Hp.raise,
            onBackground = Hp.ink, onSurface = Hp.ink, onSurfaceVariant = Hp.dim,
            outline = Hp.line2, outlineVariant = Hp.line, error = Hp.bad,
            secondaryContainer = Hp.line2, onSecondaryContainer = Hp.ink, surfaceContainerLow = Hp.panel,
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(2.dp), small = RoundedCornerShape(3.dp), medium = RoundedCornerShape(3.dp),
            large = RoundedCornerShape(4.dp), extraLarge = RoundedCornerShape(4.dp),
        ),
        typography = Typography(
            bodyLarge = body, bodyMedium = body.copy(fontSize = 14.sp), bodySmall = body.copy(fontSize = 13.sp, color = Hp.dim),
            labelLarge = TextStyle(fontFamily = Cond, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = 0.8.sp),
            labelMedium = TextStyle(fontFamily = Cond, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 1.sp),
            titleMedium = TextStyle(fontFamily = Cond, fontWeight = FontWeight.SemiBold, fontSize = 19.sp),
        ),
        content = content,
    )
}

// ---------------------------------------------------------------- building blocks

/** section header: "01 ─── DRIVE ────" */
@Composable
fun SectionTitle(no: String?, title: String, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (no != null) {
            Text(no, fontFamily = Mono, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
        }
        Caps(title, color = Hp.dim, size = 13.sp)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Hp.line))
        trailing()
    }
}

/** small caps text (labels, units). */
@Composable
fun Caps(text: String, modifier: Modifier = Modifier, color: Color = Hp.faint, size: TextUnit = 11.sp) {
    Text(text.uppercase(), modifier, fontFamily = Cond, fontWeight = FontWeight.SemiBold, fontSize = size, letterSpacing = (size.value * 0.13f).sp, color = color)
}

/** line between sections. */
@Composable
fun Rule(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(Hp.line))

/** button: rectangle with a thin border; primary - solid accent. */
@Composable
fun HButton(
    text: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    active: Boolean = false,
    enabled: Boolean = true,
    trailing: ImageVector? = null,
) {
    val a = MaterialTheme.colorScheme.primary
    val fg = when { primary -> MaterialTheme.colorScheme.onPrimary; active -> a; else -> Hp.ink }
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .heightIn(min = if (primary) 50.dp else 40.dp)
            .background(if (primary) a else Color.Transparent, RoundedCornerShape(3.dp))
            .border(BorderStroke(1.dp, if (primary || active) a else Hp.line2), RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (text == null) 10.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (trailing != null) Arrangement.SpaceBetween else Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = fg)
            if (icon != null && text != null) Spacer(Modifier.width(7.dp))
            if (text != null) Text(
                text.uppercase(), color = fg, fontFamily = Cond,
                fontWeight = if (primary) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontStyle = FontStyle.Normal, fontSize = if (primary) 17.sp else 14.sp, letterSpacing = 0.8.sp,
            )
        }
        if (trailing != null) Icon(trailing, null, Modifier.size(20.dp), tint = fg)
    }
}

/** a switch of several cells in one frame (driving style, rate). */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier, mono: Boolean = false) {
    val a = MaterialTheme.colorScheme.primary
    Row(modifier.border(1.dp, Hp.line2, RoundedCornerShape(3.dp))) {
        options.forEachIndexed { i, (v, label) ->
            val on = v == selected
            if (i > 0) Box(Modifier.width(1.dp).height(40.dp).background(Hp.line2))
            Box(
                Modifier.weight(1f).height(40.dp).background(if (on) a else Color.Transparent).clickable { onSelect(v) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (mono) label else label.uppercase(),
                    color = if (on) MaterialTheme.colorScheme.onPrimary else Hp.ink,
                    fontFamily = if (mono) Mono else Cond, fontWeight = if (mono) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 14.sp, letterSpacing = if (mono) 0.sp else 0.8.sp,
                )
            }
        }
    }
}

/** a number with a caption below (result sheet, ride readout). */
@Composable
fun Stat(value: String, label: String, modifier: Modifier = Modifier, size: TextUnit = 17.sp) {
    Column(modifier) {
        Text(value, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = size, letterSpacing = (-0.3).sp, maxLines = 1)
        Caps(label)
    }
}

/** "sheet" frame - cells split by lines. */
@Composable
fun Sheet(cells: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().border(1.dp, Hp.line)) {
        cells.forEachIndexed { i, (v, l) ->
            if (i > 0) Box(Modifier.width(1.dp).height(52.dp).background(Hp.line))
            // longer values get more room (like the panel), otherwise "1 h 45 min" gets cut next to "74"
            Stat(v, l, Modifier.weight(maxOf(4, v.length).toFloat()).padding(horizontal = 9.dp, vertical = 8.dp), size = 16.sp)
        }
    }
}

/** brand mark: HPTM + hazard stripes. */
@Composable
fun Brand(sub: String) {
    val a = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("HPTM", fontFamily = Cond, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 26.sp)
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(4) { Box(Modifier.size(width = 5.dp, height = 12.dp).background(a)) }
        }
        Spacer(Modifier.width(10.dp))
        Text(sub, fontFamily = Mono, fontSize = 11.sp, color = Hp.faint)
    }
}
