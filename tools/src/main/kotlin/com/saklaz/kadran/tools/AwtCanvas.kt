package com.saklaz.kadran.tools

import com.saklaz.kadran.core.Align
import com.saklaz.kadran.core.FontCatalog
import com.saklaz.kadran.core.KCanvas
import com.saklaz.kadran.core.KFill
import com.saklaz.kadran.core.KStroke
import com.saklaz.kadran.core.TextStyle
import com.saklaz.kadran.core.Weight
import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.MultipleGradientPaint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.geom.Arc2D
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import java.util.ArrayDeque
import javax.imageio.ImageIO

/** Bilgisayarda (Java2D) önizleme çizer: varsayılan kadranın önizleme resmi ve testler için. */
class AwtCanvas(
    private val g: Graphics2D,
    private val fontDir: File?,
    private val images: (String) -> BufferedImage?,
) : KCanvas {
    private val stack = ArrayDeque<Pair<AffineTransform, java.awt.Shape?>>()
    private val fonts = HashMap<String, Font?>()

    init {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
    }

    private fun col(c: Long) = Color(((c shr 16) and 0xFF).toInt(), ((c shr 8) and 0xFF).toInt(), (c and 0xFF).toInt(), ((c shr 24) and 0xFF).toInt())

    override fun save() { stack.push(g.transform to g.clip) }
    override fun restore() { val (t, c) = stack.pop(); g.transform = t; g.clip = c }
    override fun translate(dx: Float, dy: Float) = g.translate(dx.toDouble(), dy.toDouble())
    override fun rotate(deg: Float, px: Float, py: Float) = g.rotate(Math.toRadians(deg.toDouble()), px.toDouble(), py.toDouble())
    override fun clipRect(x: Float, y: Float, w: Float, h: Float) = g.clip(Rectangle2D.Float(x, y, w, h))
    override fun clipCircle(cx: Float, cy: Float, r: Float) = g.clip(Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r))

    private fun paint(f: KFill) = when (f) {
        is KFill.Solid -> col(f.color)
        is KFill.Linear -> GradientPaint(f.x0, f.y0, col(f.colors[0]), f.x1, f.y1, col(f.colors.last()))
        is KFill.Radial -> RadialGradientPaint(f.cx, f.cy, f.r, floatArrayOf(0f, 1f), arrayOf(col(f.colors[0]), col(f.colors.last())),
            MultipleGradientPaint.CycleMethod.NO_CYCLE)
    }

    private fun draw(s: java.awt.Shape, fill: KFill?, stroke: KStroke?) {
        if (fill != null) { g.paint = paint(fill); g.fill(s) }
        if (stroke != null) {
            g.paint = col(stroke.color)
            g.stroke = BasicStroke(stroke.width, if (stroke.round) BasicStroke.CAP_ROUND else BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND)
            g.draw(s)
        }
    }

    override fun rect(x: Float, y: Float, w: Float, h: Float, fill: KFill?, stroke: KStroke?) = draw(Rectangle2D.Float(x, y, w, h), fill, stroke)
    override fun roundRect(x: Float, y: Float, w: Float, h: Float, rx: Float, ry: Float, fill: KFill?, stroke: KStroke?) =
        draw(RoundRectangle2D.Float(x, y, w, h, 2 * rx, 2 * ry), fill, stroke)
    override fun oval(x: Float, y: Float, w: Float, h: Float, fill: KFill?, stroke: KStroke?) = draw(Ellipse2D.Float(x, y, w, h), fill, stroke)
    // Java2D: açı saat yönünün tersine ve 0 = saat 3. Android kuralını çeviriyoruz.
    override fun arc(x: Float, y: Float, w: Float, h: Float, startDeg: Float, sweepDeg: Float, stroke: KStroke) =
        draw(Arc2D.Float(x, y, w, h, -startDeg, -sweepDeg, Arc2D.OPEN), null, stroke)
    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, stroke: KStroke) = draw(Line2D.Float(x1, y1, x2, y2), null, stroke)

    private fun font(st: TextStyle): Font {
        val base = if (st.font == FontCatalog.SYSTEM) null else fonts.getOrPut(st.font) {
            val info = FontCatalog.bundled.firstOrNull { it.id == st.font }
            val f = info?.let { fontDir?.resolve(it.file) }
            if (f != null && f.exists()) Font.createFont(Font.TRUETYPE_FONT, f) else null
        }
        val bold = st.weight.ordinal >= Weight.SEMI_BOLD.ordinal
        return (base ?: Font(Font.SANS_SERIF, if (bold) Font.BOLD else Font.PLAIN, 10)).deriveFont(if (base == null && bold) Font.BOLD else Font.PLAIN, st.size.toFloat())
    }

    override fun measure(text: String, style: TextStyle): Float = g.getFontMetrics(font(style)).stringWidth(text).toFloat()

    override fun text(text: String, x: Float, y: Float, w: Float, h: Float, style: TextStyle, color: Long, align: Align) {
        save()
        clipRect(x, y, w, h)
        val f = font(style)
        g.font = f
        g.paint = col(color)
        val fm = g.getFontMetrics(f)
        val tw = fm.stringWidth(text)
        val tx = when (align) { Align.START -> x; Align.CENTER -> x + (w - tw) / 2; Align.END -> x + w - tw }
        val ty = y + h / 2 + (fm.ascent - fm.descent) / 2f
        g.drawString(text, tx, ty)
        restore()
    }

    override fun image(imageId: String, x: Float, y: Float, w: Float, h: Float, alpha: Int) {
        val img = images(imageId) ?: return
        val old = g.composite
        g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha.coerceIn(0, 255) / 255f)
        // oranı koruyarak kutuya sığdır (WFF de resmi kutuya gerer; düzenleyici kutuyu resim oranında açar)
        g.drawImage(img, x.toInt(), y.toInt(), w.toInt(), h.toInt(), null)
        g.composite = old
    }

    companion object {
        fun renderPng(size: Int, draw: (KCanvas) -> Unit, fontDir: File?, images: (String) -> BufferedImage?): ByteArray {
            val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
            val g = img.createGraphics()
            val sc = size / com.saklaz.kadran.core.CANVAS.toDouble()
            g.scale(sc, sc)
            draw(AwtCanvas(g, fontDir, images))
            g.dispose()
            val out = java.io.ByteArrayOutputStream()
            ImageIO.write(img, "png", out)
            return out.toByteArray()
        }

        fun loadImage(f: File): BufferedImage? = if (f.exists()) ImageIO.read(f) else null
    }
}
