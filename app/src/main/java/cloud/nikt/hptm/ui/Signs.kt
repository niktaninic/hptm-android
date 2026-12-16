package cloud.nikt.hptm.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * signs along the route (traffic light, STOP, give way, crossing, rail crossing, speed camera) - drawn once, same as the panel.
 * 24-unit grid, a bitmap [px] per side (on the map and in lists).
 */
object Signs {
    private val cache = HashMap<String, Bitmap>()

    fun bitmap(kind: String, px: Int = 72): Bitmap = cache.getOrPut("$kind@$px") { draw(kind, px) }

    /** position arrow (heading) in the accent colour. */
    fun arrow(color: Int, px: Int = 84): Bitmap = cache.getOrPut("arrow$color@$px") {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.scale(px / 28f, px / 28f)
        val path = Path().apply { moveTo(14f, 2f); lineTo(24f, 25f); lineTo(14f, 19.5f); lineTo(4f, 25f); close() }
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0xFF0E0F0C.toInt(); style = Paint.Style.STROKE; strokeWidth = 2f; strokeJoin = Paint.Join.ROUND })
        b
    }

    /** position dot (no heading) */
    fun dot(color: Int, px: Int = 84): Bitmap = cache.getOrPut("dot$color@$px") {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.scale(px / 28f, px / 28f)
        c.drawCircle(14f, 14f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = 0xFF0E0F0C.toInt() })
        c.drawCircle(14f, 14f, 6.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        b
    }

    private fun draw(kind: String, px: Int): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.scale(px / 24f, px / 24f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
        fun f(col: Long) = fill.apply { color = col.toInt() }
        fun s(col: Long, w: Float) = stroke.apply { color = col.toInt(); strokeWidth = w }
        when (kind) {
            "signal" -> {
                val r = RectF(7f, 1.5f, 17f, 22.5f)
                c.drawRoundRect(r, 2.5f, 2.5f, f(0xFF0E0F0C)); c.drawRoundRect(r, 2.5f, 2.5f, s(0xFFECE7D8, 1.2f))
                c.drawCircle(12f, 6f, 2.6f, f(0xFFFF4B3A)); c.drawCircle(12f, 12f, 2.6f, f(0xFFFFC61A)); c.drawCircle(12f, 18f, 2.6f, f(0xFF58D36A))
            }
            "stop" -> {
                val p = Path()
                for (i in 0 until 8) {
                    val a = PI / 8 + i * PI / 4
                    val x = (12 + 10.5 * cos(a)).toFloat(); val y = (12 + 10.5 * sin(a)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                c.drawPath(p, f(0xFFD9251D)); c.drawPath(p, s(0xFFFFFFFF, 1.4f))
                val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 6.4f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
                c.drawText("STOP", 12f, 14.6f, t)
            }
            "give_way" -> {
                val p = Path().apply { moveTo(2.5f, 4f); lineTo(21.5f, 4f); lineTo(12f, 21f); close() }
                c.drawPath(p, f(0xFFFFFFFF)); c.drawPath(p, s(0xFFD9251D, 2.6f))
            }
            "crossing" -> {
                val r = RectF(2f, 2f, 22f, 22f)
                c.drawRoundRect(r, 2f, 2f, f(0xFF1D5FD1)); c.drawRoundRect(r, 2f, 2f, s(0xFFFFFFFF, 1.2f))
                f(0xFFFFFFFF)
                for (i in 0 until 4) c.drawRect(5f + i * 4, 14f, 7.4f + i * 4, 19f, fill)
                c.drawCircle(12f, 6.5f, 1.8f, fill); c.drawRect(11f, 8.6f, 13f, 13f, fill)
            }
            "rail" -> {
                for (deg in listOf(45f, -45f)) {
                    c.save(); c.rotate(deg, 12f, 12f)
                    c.drawRect(1f, 9.4f, 23f, 14.6f, f(0xFFFFFFFF)); c.drawRect(1f, 9.4f, 23f, 14.6f, s(0xFF0E0F0C, 0.8f))
                    f(0xFFD9251D); c.drawRect(1f, 9.4f, 6f, 14.6f, fill); c.drawRect(18f, 9.4f, 23f, 14.6f, fill)
                    c.restore()
                }
            }
            "camera" -> {
                val r = RectF(2f, 4f, 22f, 20f)
                c.drawRoundRect(r, 2.5f, 2.5f, f(0xFFFFC61A)); c.drawRoundRect(r, 2.5f, 2.5f, s(0xFF0E0F0C, 1.4f))
                c.drawCircle(12f, 12f, 5f, f(0xFF0E0F0C)); c.drawCircle(12f, 12f, 2.2f, f(0xFFFFC61A))
                c.drawRect(4.5f, 6f, 7.5f, 8f, f(0xFF0E0F0C))
            }
        }
        return b
    }
}
