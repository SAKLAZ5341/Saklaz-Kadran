package com.saklaz.kadran.core

import java.time.LocalDateTime
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Önizleme çizimi için dolgu. */
sealed class KFill {
    data class Solid(val color: Long) : KFill()
    data class Linear(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val colors: List<Long>) : KFill()
    data class Radial(val cx: Float, val cy: Float, val r: Float, val colors: List<Long>) : KFill()
}

data class KStroke(val color: Long, val width: Float, val round: Boolean = false)

/**
 * Telefonda (android.graphics) ve bilgisayarda (Java2D) aynı önizlemeyi çizebilmek için küçük tuval arayüzü.
 * Açılar Android kuralıyla: 0 derece saat 3 yönü, saat yönünde artar.
 */
interface KCanvas {
    fun save()
    fun restore()
    fun translate(dx: Float, dy: Float)
    fun rotate(deg: Float, px: Float, py: Float)
    fun clipRect(x: Float, y: Float, w: Float, h: Float)
    fun clipCircle(cx: Float, cy: Float, r: Float)
    fun rect(x: Float, y: Float, w: Float, h: Float, fill: KFill?, stroke: KStroke? = null)
    fun roundRect(x: Float, y: Float, w: Float, h: Float, rx: Float, ry: Float, fill: KFill?, stroke: KStroke? = null)
    fun oval(x: Float, y: Float, w: Float, h: Float, fill: KFill?, stroke: KStroke? = null)
    fun arc(x: Float, y: Float, w: Float, h: Float, startDeg: Float, sweepDeg: Float, stroke: KStroke)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, stroke: KStroke)
    /** Metni kutunun içinde dikeyde ortalar, yatayda align'a göre yerleştirir, kutuya kırpar. */
    fun text(text: String, x: Float, y: Float, w: Float, h: Float, style: TextStyle, color: Long, align: Align)
    /** Yazı genişliği (iki renkli saat için). */
    fun measure(text: String, style: TextStyle): Float
    fun image(imageId: String, x: Float, y: Float, w: Float, h: Float, alpha: Int)
}

/** Önizlemede gösterilen örnek veriler. */
data class SampleData(
    val now: LocalDateTime = LocalDateTime.of(2026, 12, 19, 10, 8, 32),
    val battery: Int = 76,
    val steps: Int = 6240,
    val stepGoal: Int = 10000,
    val heartRate: Int = 72,
    val temperature: Int = 18,
    val condition: String = "Parçalı bulutlu",
    val high: Int = 21,
    val low: Int = 12,
    val rain: Int = 20,
    val notifications: Int = 3,
)

object TrNames {
    val dayShort = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
    val dayFull = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
    val monShort = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
    val monFull = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
    fun upper(s: String) = s.uppercase(java.util.Locale.forLanguageTag("tr"))
}

/** Tasarımı bir KCanvas'a çizer. Saatte görünecek olanın yaklaşık hali (WFF çizimiyle aynı yerleşim). */
object PreviewRenderer {

    /**
     * @param ambient true ise ekran her zaman açık (AOD) görünümü
     * @param hints true ise düzenleyici ipuçları (boş komplikasyon çerçeveleri) çizilir
     */
    fun render(c: KCanvas, d: Design, s: SampleData = SampleData(), ambient: Boolean = false, hints: Boolean = false) {
        val n = CANVAS.toFloat()
        c.save()
        c.clipCircle(n / 2, n / 2, n / 2)
        background(c, d.background, ambient)
        for (e in d.elements) {
            val alpha = when {
                !ambient -> 255
                e is Element.Picture -> if (e.ambient) e.ambientAlpha else 0
                e.ambient -> 255
                else -> 0
            }
            if (alpha == 0) continue
            c.save()
            c.translate(e.x.toFloat(), e.y.toFloat())
            when (e) {
                is Element.DigitalTime -> time(c, e, s)
                is Element.AnalogHands -> hands(c, e, s, ambient)
                is Element.Dial -> dial(c, e)
                is Element.DateText -> date(c, e, s)
                is Element.DataText -> data(c, e, s)
                is Element.Gauge -> gauge(c, e, s)
                is Element.Label -> c.text(e.text, 0f, 0f, e.w.toFloat(), e.h.toFloat(), e.style, e.style.color, e.style.align)
                is Element.Picture -> c.image(e.imageId, 0f, 0f, e.w.toFloat(), e.h.toFloat(), if (ambient) alpha else e.alpha)
                is Element.Shape -> shape(c, e)
                is Element.Complication -> complication(c, e, s, hints)
            }
            c.restore()
        }
        c.restore()
    }

    private fun background(c: KCanvas, bg: Background, ambient: Boolean) {
        val n = CANVAS.toFloat()
        if (ambient) {
            c.rect(0f, 0f, n, n, KFill.Solid(0xFF000000))
            if (bg.type == BackgroundType.PHOTO && bg.photoInAmbient && bg.imageId != null) {
                c.image(bg.imageId, 0f, 0f, n, n, 90)
            }
            return
        }
        when (bg.type) {
            BackgroundType.SOLID -> c.rect(0f, 0f, n, n, KFill.Solid(bg.color))
            BackgroundType.LINEAR -> {
                val a = Math.toRadians(bg.angle.toDouble()); val r = n / 2.0
                c.rect(0f, 0f, n, n, KFill.Linear(
                    (r - cos(a) * r).toFloat(), (r - sin(a) * r).toFloat(),
                    (r + cos(a) * r).toFloat(), (r + sin(a) * r).toFloat(), listOf(bg.color, bg.color2)))
            }
            BackgroundType.RADIAL -> c.rect(0f, 0f, n, n, KFill.Radial(225f, 225f, 318f, listOf(bg.color, bg.color2)))
            BackgroundType.PHOTO -> {
                c.rect(0f, 0f, n, n, KFill.Solid(0xFF000000))
                if (bg.imageId != null) {
                    c.image(bg.imageId, 0f, 0f, n, n, 255)
                    if (bg.dim > 0) {
                        val a = (bg.dim.coerceIn(0, 95) * 255 / 100).toLong()
                        c.rect(0f, 0f, n, n, KFill.Solid(a shl 24))
                    }
                }
            }
        }
    }

    // ---------- metinler ----------

    private fun two(i: Int) = i.toString().padStart(2, '0')
    private fun h12(h: Int) = if (h % 12 == 0) 12 else h % 12

    fun hourText(fmt: TimeFormat, s: SampleData): String =
        if (fmt == TimeFormat.H12_MM || fmt == TimeFormat.H12_MM_AMPM) h12(s.now.hour).toString() else two(s.now.hour)

    private fun ampm(s: SampleData) = if (s.now.hour < 12) "ÖÖ" else "ÖS"

    fun timeText(fmt: TimeFormat, s: SampleData): String {
        val m = two(s.now.minute); val sec = two(s.now.second)
        return when (fmt) {
            TimeFormat.HH_MM -> "${hourText(fmt, s)}:$m"
            TimeFormat.HH_MM_SS -> "${hourText(fmt, s)}:$m:$sec"
            TimeFormat.H12_MM -> "${hourText(fmt, s)}:$m"
            TimeFormat.H12_MM_AMPM -> "${hourText(fmt, s)}:$m ${ampm(s)}"
            TimeFormat.HH -> hourText(fmt, s)
            TimeFormat.MM -> m
        }
    }

    private fun restText(fmt: TimeFormat, s: SampleData): String = when (fmt) {
        TimeFormat.HH_MM_SS -> "${two(s.now.minute)}:${two(s.now.second)}"
        TimeFormat.H12_MM_AMPM -> "${two(s.now.minute)} ${ampm(s)}"
        else -> two(s.now.minute)
    }

    private fun time(c: KCanvas, e: Element.DigitalTime, s: SampleData) {
        val st = e.style
        val w = e.w.toFloat(); val h = e.h.toFloat()
        val twoPart = e.format != TimeFormat.HH && e.format != TimeFormat.MM
        val mc = e.minuteColor ?: st.color
        if (twoPart && e.stacked) {
            val half = (e.h / 2).toFloat()
            c.text(hourText(e.format, s), 0f, 0f, w, half, st, st.color, st.align)
            c.text(restText(e.format, s), 0f, half, w, h - half, st, mc, st.align)
        } else if (twoPart && e.minuteColor != null) {
            val colonW = (st.size * 0.34).roundToInt().coerceAtLeast(6)
            val left = ((e.w - colonW) / 2).toFloat()
            c.text(hourText(e.format, s), 0f, 0f, left, h, st, st.color, Align.END)
            c.text(":", left, 0f, colonW.toFloat(), h, st, st.color, Align.CENTER)
            c.text(restText(e.format, s), left + colonW, 0f, w - left - colonW, h, st, mc, Align.START)
        } else {
            c.text(timeText(e.format, s), 0f, 0f, w, h, st, if (e.format == TimeFormat.MM) mc else st.color, st.align)
        }
    }

    fun dateText(fmt: DateFormat, s: SampleData): String {
        val d = s.now
        val dow = d.dayOfWeek.value - 1
        return when (fmt) {
            DateFormat.DOW_DAY_MON -> "${TrNames.dayShort[dow]} ${d.dayOfMonth} ${TrNames.monShort[d.monthValue - 1]}"
            DateFormat.DOW_FULL -> TrNames.dayFull[dow]
            DateFormat.DAY_MONTH_FULL -> "${d.dayOfMonth} ${TrNames.monFull[d.monthValue - 1]}"
            DateFormat.NUMERIC -> "${two(d.dayOfMonth)}.${two(d.monthValue)}.${d.year}"
            DateFormat.DAY_ONLY -> d.dayOfMonth.toString()
            DateFormat.FULL -> "${TrNames.dayFull[dow]}, ${d.dayOfMonth} ${TrNames.monFull[d.monthValue - 1]}"
        }
    }

    private fun date(c: KCanvas, e: Element.DateText, s: SampleData) {
        val t = dateText(e.format, s).let { if (e.uppercase) TrNames.upper(it) else it }
        c.text(t, 0f, 0f, e.w.toFloat(), e.h.toFloat(), e.style, e.style.color, e.style.align)
    }

    fun dataValue(src: DataSource, s: SampleData): String = when (src) {
        DataSource.BATTERY -> "${s.battery}%"
        DataSource.STEPS -> s.steps.toString()
        DataSource.HEART_RATE -> s.heartRate.toString()
        DataSource.TEMPERATURE -> "${s.temperature}°"
        DataSource.WEATHER_TEXT -> s.condition
        DataSource.TEMP_HIGH_LOW -> "${s.high}° / ${s.low}°"
        DataSource.RAIN_CHANCE -> "${s.rain}%"
        DataSource.NOTIFICATIONS -> s.notifications.toString()
        DataSource.DAY_OF_YEAR -> s.now.dayOfYear.toString()
        DataSource.WEEK -> s.now.get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR).toString()
        DataSource.SECONDS -> two(s.now.second)
    }

    private fun data(c: KCanvas, e: Element.DataText, s: SampleData) {
        c.text(e.prefix + dataValue(e.source, s) + e.suffix, 0f, 0f, e.w.toFloat(), e.h.toFloat(), e.style, e.style.color, e.style.align)
    }

    // ---------- göstergeler ve şekiller ----------

    fun gaugeValue(src: GaugeSource, s: SampleData): Double = when (src) {
        GaugeSource.BATTERY -> s.battery / 100.0
        GaugeSource.STEPS -> s.steps.toDouble() / s.stepGoal
        GaugeSource.SECONDS -> s.now.second / 60.0
        GaugeSource.MINUTES -> s.now.minute / 60.0
        GaugeSource.HOUR -> ((s.now.hour % 12) + s.now.minute / 60.0) / 12.0
        GaugeSource.HEART_RATE -> (s.heartRate.coerceIn(40, 180) - 40) / 140.0
        GaugeSource.DAY_OF_MONTH -> s.now.dayOfMonth.toDouble() / s.now.toLocalDate().lengthOfMonth()
    }.coerceIn(0.0, 1.0)

    private fun gauge(c: KCanvas, e: Element.Gauge, s: SampleData) {
        val t = e.thickness.coerceIn(1, 60).toFloat()
        val m = t / 2f + 1f
        val w = e.w - 2 * m; val h = e.h - 2 * m
        if (w <= 0 || h <= 0) return
        // WFF: 0 = saat 12, Android: 0 = saat 3
        val start = e.startAngle - 90f
        c.arc(m, m, w, h, start, e.sweep.toFloat(), KStroke(e.trackColor, t, e.rounded))
        val v = gaugeValue(e.source, s)
        if (v > 0) c.arc(m, m, w, h, start, (e.sweep * v).toFloat(), KStroke(e.color, t, e.rounded))
    }

    private fun shape(c: KCanvas, e: Element.Shape) {
        val t = e.thickness.coerceIn(1, 80).toFloat()
        val w = e.w.toFloat(); val h = e.h.toFloat()
        when (e.kind) {
            ShapeKind.RING -> c.oval(t / 2, t / 2, w - t, h - t, null, KStroke(e.color, t))
            ShapeKind.CIRCLE -> c.oval(0f, 0f, w, h, KFill.Solid(e.color))
            ShapeKind.RECT -> c.rect(0f, 0f, w, h, KFill.Solid(e.color))
            ShapeKind.ROUNDED_RECT -> {
                val r = (min(e.w, e.h) / 4).toFloat()
                c.roundRect(0f, 0f, w, h, r, r, KFill.Solid(e.color))
            }
            ShapeKind.LINE -> c.line(0f, h / 2, w, h / 2, KStroke(e.color, t, true))
        }
    }

    // ---------- analog ----------

    private fun hands(c: KCanvas, e: Element.AnalogHands, s: SampleData, ambient: Boolean) {
        val sz = min(e.w, e.h)
        val ox = ((e.w - sz) / 2).toFloat(); val oy = ((e.h - sz) / 2).toFloat()
        val r = sz / 2.0
        val now = s.now
        fun hand(which: Int, color: Long, angle: Double) {
            val g = WffGenerator.handGeom(e.style, which, r)
            c.save()
            c.translate(ox, oy)
            c.rotate(angle.toFloat(), r.toFloat(), r.toFloat())
            val w = g.width; val top = r - g.length; val h = g.length + g.tail
            val rr = if (e.style == HandStyle.BATON || e.style == HandStyle.SPORT) w / 2 else w / 3
            c.roundRect((r - w / 2).toFloat(), top.toFloat(), w.toFloat(), h.toFloat(), rr.toFloat(), rr.toFloat(), KFill.Solid(color))
            if (e.style == HandStyle.ARROW && which < 2) {
                val aw = w * 2.6; val ah = g.length * 0.18
                c.roundRect((r - aw / 2).toFloat(), top.toFloat(), aw.toFloat(), ah.toFloat(), (aw / 2).toFloat(), (aw / 2).toFloat(), KFill.Solid(color))
            }
            if (e.style == HandStyle.SPORT && which < 2) {
                val iw = w * 0.4
                c.roundRect((r - iw / 2).toFloat(), (top + w).toFloat(), iw.toFloat(), (g.length * 0.6).toFloat(), (iw / 2).toFloat(), (iw / 2).toFloat(), KFill.Solid(0x80000000))
            }
            c.restore()
        }
        val hourA = ((now.hour % 12) + now.minute / 60.0) * 30
        val minA = (now.minute + now.second / 60.0) * 6
        hand(0, e.hourColor, hourA)
        hand(1, e.minuteColor, minA)
        if (e.showSeconds && !ambient) hand(2, e.secondColor, now.second * 6.0)
        val cd = (r * 0.09).toFloat()
        c.oval(ox + r.toFloat() - cd / 2, oy + r.toFloat() - cd / 2, cd, cd, KFill.Solid(e.centerColor))
    }

    private fun dial(c: KCanvas, e: Element.Dial) {
        val sz = min(e.w, e.h)
        val ox = (e.w - sz) / 2.0; val oy = (e.h - sz) / 2.0
        val r = sz / 2.0
        val cx = ox + r; val cy = oy + r
        if (e.ticks != TickStyle.NONE) {
            for (i in 0 until 60) {
                val hour = i % 5 == 0
                if (e.ticks == TickStyle.HOURS_ONLY && !hour) continue
                val a = Math.toRadians(i * 6.0 - 90)
                val col = if (hour) e.accentColor else e.color
                if (e.ticks == TickStyle.DOTS) {
                    val d = if (hour) r * 0.045 else r * 0.018
                    val rr = r * 0.95
                    val px = cx + cos(a) * rr; val py = cy + sin(a) * rr
                    c.oval((px - d / 2).toFloat(), (py - d / 2).toFloat(), d.toFloat(), d.toFloat(), KFill.Solid(col))
                } else {
                    val len = if (hour) r * (if (e.ticks == TickStyle.BOLD) 0.13 else 0.09) else r * 0.045
                    val th = if (hour) (if (e.ticks == TickStyle.BOLD) r * 0.035 else r * 0.018) else r * 0.008
                    val r1 = r * 0.985; val r0 = r1 - len
                    c.line((cx + cos(a) * r0).toFloat(), (cy + sin(a) * r0).toFloat(), (cx + cos(a) * r1).toFloat(), (cy + sin(a) * r1).toFloat(),
                        KStroke(col, th.coerceAtLeast(1.0).toFloat()))
                }
            }
        }
        if (e.numerals != Numerals.NONE) {
            val ns = e.numeralStyle
            val rr = r * (if (e.ticks == TickStyle.NONE) 0.86 else 0.76)
            val box = (ns.size * 2.2).roundToInt()
            val bh = (ns.size * 1.4).roundToInt()
            for (i in 0 until 12) {
                val t = WffGenerator.numeralText(e.numerals, i) ?: continue
                val a = Math.toRadians(i * 30.0 - 90)
                val px = cx + cos(a) * rr; val py = cy + sin(a) * rr
                c.text(t, (px - box / 2.0).roundToInt().toFloat(), (py - bh / 2.0).roundToInt().toFloat(), box.toFloat(), bh.toFloat(), ns, ns.color, Align.CENTER)
            }
        }
    }

    // ---------- komplikasyonlar ----------

    /** Önizlemede sağlayıcıya göre gösterilen örnek: (metin, başlık, ilerleme 0..1 veya null). */
    fun compSample(p: Provider, s: SampleData): Triple<String?, String?, Double?> = when (p) {
        Provider.BATTERY -> Triple("${s.battery}%", null, s.battery / 100.0)
        Provider.STEPS -> Triple(s.steps.toString(), null, null)
        Provider.HEART_RATE -> Triple(s.heartRate.toString(), "nabız", null)
        Provider.SUNRISE_SUNSET -> Triple("16:42", "batım", null)
        Provider.NOTIFICATIONS -> Triple(s.notifications.toString(), null, null)
        Provider.NEXT_EVENT -> Triple("14:00", "toplantı", null)
        Provider.WORLD_CLOCK -> Triple("07:08", "Londra", null)
        Provider.DATE -> Triple(TrNames.upper(TrNames.dayShort[s.now.dayOfWeek.value - 1]), null, null)
        Provider.DAY_AND_DATE -> Triple(s.now.dayOfMonth.toString(), TrNames.dayShort[s.now.dayOfWeek.value - 1], null)
        Provider.APP_SHORTCUT -> Triple(null, null, null)
        Provider.EMPTY -> Triple(null, null, null)
    }

    private fun complication(c: KCanvas, e: Element.Complication, s: SampleData, hints: Boolean) {
        val w = e.w.toFloat(); val h = e.h.toFloat()
        val m = min(e.w, e.h).toFloat()
        if (e.provider == Provider.EMPTY) {
            if (hints) {
                val st = KStroke(0x66FFFFFF, 2f)
                if (e.shape == CompShape.CIRCLE) c.oval(1f, 1f, w - 2, h - 2, null, st) else c.roundRect(1f, 1f, w - 2, h - 2, m / 3, m / 3, null, st)
                c.text("+", 0f, 0f, w, h, TextStyle(size = (m * 0.35).roundToInt().coerceAtLeast(8)), 0x99FFFFFF, Align.CENTER)
            }
            return
        }
        when (e.shape) {
            CompShape.CIRCLE -> c.oval(0f, 0f, w, h, KFill.Solid(e.bgColor))
            CompShape.ROUNDED -> c.roundRect(0f, 0f, w, h, m / 3, m / 3, KFill.Solid(e.bgColor))
            CompShape.NONE -> Unit
        }
        val (text, title, progress) = compSample(e.provider, s)
        if (progress != null) {
            val mm = 5f
            c.arc(mm, mm, w - 2 * mm, h - 2 * mm, -140f - 90f, 280f, KStroke(0x40FFFFFF, 5f, true))
            c.arc(mm, mm, w - 2 * mm, h - 2 * mm, -140f - 90f, (280 * progress).toFloat(), KStroke(e.ringColor, 5f, true))
        } else {
            when (e.shape) {
                CompShape.CIRCLE -> c.oval(2f, 2f, w - 4, h - 4, null, KStroke(e.ringColor, 2f))
                CompShape.ROUNDED -> c.roundRect(1f, 1f, w - 2, h - 2, m / 3, m / 3, null, KStroke(e.ringColor, 2f))
                CompShape.NONE -> Unit
            }
        }
        val txt = TextStyle(size = (m * 0.27).roundToInt().coerceAtLeast(10), color = e.textColor, weight = Weight.BOLD)
        val small = txt.copy(size = (m * 0.18).roundToInt().coerceAtLeast(8), weight = Weight.NORMAL)
        val padX = (w * 0.10f).roundToInt().toFloat()
        val tw = w - 2 * padX
        val th = (txt.size * 1.3f).roundToInt().toFloat()
        if (e.provider == Provider.APP_SHORTCUT) {
            val si = m * 0.42f
            c.roundRect((w - si) / 2, (h - si) / 2, si, si, si / 4, si / 4, KFill.Solid(e.ringColor))
            return
        }
        if (text != null && title != null) {
            c.text(text, padX, (h * 0.22f).roundToInt().toFloat(), tw, th, txt, e.textColor, Align.CENTER)
            c.text(title, padX, (h * 0.56f).roundToInt().toFloat(), tw, (small.size * 1.3f).roundToInt().toFloat(), small, e.ringColor, Align.CENTER)
        } else if (text != null) {
            c.text(text, padX, (h - th) / 2, tw, th, txt, e.textColor, Align.CENTER)
        }
    }

    /** Dokunulan noktadaki en üstteki öğe (önizleme koordinatlarında). */
    fun hitTest(d: Design, x: Float, y: Float): Element? =
        d.elements.lastOrNull { x >= it.x && x <= it.x + it.w && y >= it.y && y <= it.y + it.h }
}
