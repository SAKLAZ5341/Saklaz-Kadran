package com.saklaz.kadran.telefon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.saklaz.kadran.core.Align
import com.saklaz.kadran.core.CANVAS
import com.saklaz.kadran.core.FontCatalog
import com.saklaz.kadran.core.KCanvas
import com.saklaz.kadran.core.KFill
import com.saklaz.kadran.core.KStroke
import com.saklaz.kadran.core.TextStyle
import com.saklaz.kadran.core.Weight

/** Önizlemeyi telefonda android.graphics ile çizer (core'daki PreviewRenderer'ın tuvali). */
class AndroidCanvas(
    private val c: Canvas,
    private val fonts: (String) -> Typeface?,
    private val images: (String) -> Bitmap?,
) : KCanvas {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; isFilterBitmap = true }
    private val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply { isSubpixelText = true }
    private val imgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private val r = RectF()

    private fun col(v: Long): Int = v.toInt()

    override fun save() { c.save() }
    override fun restore() { c.restore() }
    override fun translate(dx: Float, dy: Float) = c.translate(dx, dy)
    override fun rotate(deg: Float, px: Float, py: Float) = c.rotate(deg, px, py)
    override fun clipRect(x: Float, y: Float, w: Float, h: Float) { c.clipRect(x, y, x + w, y + h) }
    override fun clipCircle(cx: Float, cy: Float, r: Float) {
        c.clipPath(Path().apply { addCircle(cx, cy, r, Path.Direction.CW) })
    }

    private fun prepFill(f: KFill) {
        fill.shader = null
        when (f) {
            is KFill.Solid -> fill.color = col(f.color)
            is KFill.Linear -> {
                fill.color = 0xFFFFFFFF.toInt()
                fill.shader = LinearGradient(f.x0, f.y0, f.x1, f.y1, f.colors.map { col(it) }.toIntArray(), null, Shader.TileMode.CLAMP)
            }
            is KFill.Radial -> {
                fill.color = 0xFFFFFFFF.toInt()
                fill.shader = RadialGradient(f.cx, f.cy, f.r, f.colors.map { col(it) }.toIntArray(), null, Shader.TileMode.CLAMP)
            }
        }
    }

    private fun prepStroke(s: KStroke) {
        strokeP.color = col(s.color)
        strokeP.strokeWidth = s.width
        strokeP.strokeCap = if (s.round) Paint.Cap.ROUND else Paint.Cap.BUTT
        strokeP.pathEffect = null
    }

    override fun rect(x: Float, y: Float, w: Float, h: Float, fill: KFill?, stroke: KStroke?) {
        if (fill != null) { prepFill(fill); c.drawRect(x, y, x + w, y + h, this.fill) }
        if (stroke != null) { prepStroke(stroke); c.drawRect(x, y, x + w, y + h, strokeP) }
    }

    override fun roundRect(x: Float, y: Float, w: Float, h: Float, rx: Float, ry: Float, fill: KFill?, stroke: KStroke?) {
        r.set(x, y, x + w, y + h)
        if (fill != null) { prepFill(fill); c.drawRoundRect(r, rx, ry, this.fill) }
        if (stroke != null) { prepStroke(stroke); c.drawRoundRect(r, rx, ry, strokeP) }
    }

    override fun oval(x: Float, y: Float, w: Float, h: Float, fill: KFill?, stroke: KStroke?) {
        r.set(x, y, x + w, y + h)
        if (fill != null) { prepFill(fill); c.drawOval(r, this.fill) }
        if (stroke != null) { prepStroke(stroke); c.drawOval(r, strokeP) }
    }

    override fun arc(x: Float, y: Float, w: Float, h: Float, startDeg: Float, sweepDeg: Float, stroke: KStroke) {
        r.set(x, y, x + w, y + h)
        prepStroke(stroke)
        c.drawArc(r, startDeg, sweepDeg, false, strokeP)
    }

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, stroke: KStroke) {
        prepStroke(stroke)
        c.drawLine(x1, y1, x2, y2, strokeP)
    }

    private fun prepText(st: TextStyle) {
        val bold = st.weight.ordinal >= Weight.SEMI_BOLD.ordinal
        val base = if (st.font == FontCatalog.SYSTEM) null else fonts(st.font)
        textP.typeface = base ?: Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textP.textSize = st.size.toFloat()
    }

    override fun measure(text: String, style: TextStyle): Float { prepText(style); return textP.measureText(text) }

    override fun text(text: String, x: Float, y: Float, w: Float, h: Float, style: TextStyle, color: Long, align: Align) {
        prepText(style)
        textP.color = col(color)
        val tw = textP.measureText(text)
        val fm = textP.fontMetrics
        val tx = when (align) { Align.START -> x; Align.CENTER -> x + (w - tw) / 2; Align.END -> x + w - tw }
        val ty = y + h / 2 - (fm.ascent + fm.descent) / 2
        c.save()
        c.clipRect(x, y, x + w, y + h)
        c.drawText(text, tx, ty, textP)
        c.restore()
    }

    override fun image(imageId: String, x: Float, y: Float, w: Float, h: Float, alpha: Int) {
        val b = images(imageId) ?: return
        imgP.alpha = alpha.coerceIn(0, 255)
        r.set(x, y, x + w, y + h)
        c.drawBitmap(b, null, r, imgP)
    }

    /** Seçili öğenin çerçevesi (düzenleyicide). */
    fun selection(x: Float, y: Float, w: Float, h: Float, scale: Float) {
        strokeP.color = 0xFFFFD54F.toInt()
        strokeP.strokeWidth = 2.5f / scale
        strokeP.strokeCap = Paint.Cap.BUTT
        strokeP.pathEffect = DashPathEffect(floatArrayOf(10f / scale, 6f / scale), 0f)
        c.drawRect(x, y, x + w, y + h, strokeP)
        strokeP.pathEffect = null
        fill.shader = null
        fill.color = 0xFFFFD54F.toInt()
        val k = 9f / scale
        c.drawRect(x + w - k, y + h - k, x + w + k, y + h + k, fill)
    }

    companion object {
        /** Kadranın 450x450 önizleme resmi (saatin kadran listesinde görünür). */
        fun bitmap(size: Int, fonts: (String) -> Typeface?, images: (String) -> Bitmap?, draw: (KCanvas) -> Unit): Bitmap {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)
            val s = size / CANVAS.toFloat()
            cv.scale(s, s)
            draw(AndroidCanvas(cv, fonts, images))
            return bmp
        }
    }
}
