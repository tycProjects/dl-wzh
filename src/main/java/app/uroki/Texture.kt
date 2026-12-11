package app.uroki

import android.graphics.*
import kotlin.math.abs

/** Своя монохромная текстура для каждого предмета (штрихи, точки, сетка, кольца, волны). */
object Texture {
    fun make(key: String, w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val W = w.toFloat(); val H = h.toFloat(); val k = abs(key.hashCode())
        c.clipPath(Path().apply { addRoundRect(0f, 0f, W, H, H * .18f, H * .18f, Path.Direction.CW) })
        val g = 22 + k % 3 * 9
        p.shader = LinearGradient(0f, 0f, W, H, Color.rgb(g + 22, g + 22, g + 24), Color.rgb(g - 8, g - 8, g - 6), Shader.TileMode.CLAMP)
        c.drawPaint(p); p.shader = null
        p.color = Color.argb(40, 255, 255, 255); p.style = Paint.Style.STROKE; p.strokeWidth = H / 100f + 1.5f
        val s = H / 10f
        when (k / 3 % 5) {
            0 -> { var x = -H; while (x < W) { c.drawLine(x, H, x + H, 0f, p); x += s } }
            1 -> { p.style = Paint.Style.FILL; var x = s / 2; while (x < W) { var y = s / 2; while (y < H) { c.drawCircle(x, y, s / 9, p); y += s }; x += s } }
            2 -> { var x = 0f; while (x < W) { c.drawLine(x, 0f, x, H, p); x += s * 1.4f }; var y = 0f; while (y < H) { c.drawLine(0f, y, W, y, p); y += s * 1.4f } }
            3 -> { var r = s * 2; while (r < W * 1.2f) { c.drawCircle(W * .85f, H * .1f, r, p); r += s * 1.2f } }
            else -> { var y = s; while (y < H) { val q = Path().apply { moveTo(0f, y); var x = 0f; while (x < W) { quadTo(x + s, y - s / 2, x + 2 * s, y); x += 2 * s } }; c.drawPath(q, p); y += s } }
        }
        return b
    }
}
