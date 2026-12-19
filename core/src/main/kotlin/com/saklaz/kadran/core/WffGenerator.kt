package com.saklaz.kadran.core

import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** watchface.xml ve kaynak metinleri. */
class WffResult(val xml: String, val strings: Map<String, String>)

/** Resim kaynak adı: Android kaynak adı kurallarına uyar (küçük harf, rakam, alt çizgi). */
fun imageResName(imageId: String): String =
    "img_" + imageId.lowercase().replace(Regex("[^a-z0-9_]"), "_")

fun fontResName(fontId: String): String = "font_$fontId"

fun argb(c: Long): String = "#%08X".format(c and 0xFFFFFFFFL)

private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/**
 * Tasarımı Watch Face Format v4 XML'ine çevirir.
 * Bütün öğeler kendi Group'u içinde, kendi çerçevesinde çizilir; AOD'da gizlenecekler alfa 0 olur.
 */
object WffGenerator {

    const val PREVIEW_TIME = "10:08:32"

    fun generate(d: Design): WffResult {
        val strings = linkedMapOf("watch_face_name" to d.name.ifBlank { "Kadranım" }.take(40))
        val sb = StringBuilder()
        var groupNo = 0
        fun gname() = "g${groupNo++}"
        var slotNo = 0
        val hasAnalog = d.elements.any { it is Element.AnalogHands }

        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        sb.append("<WatchFace width=\"$CANVAS\" height=\"$CANVAS\" clipShape=\"CIRCLE\">")
        sb.append("<Metadata key=\"CLOCK_TYPE\" value=\"${if (hasAnalog) "ANALOG" else "DIGITAL"}\"/>")
        sb.append("<Metadata key=\"PREVIEW_TIME\" value=\"$PREVIEW_TIME\"/>")
        val bg = d.background
        val sceneColor = if (bg.type == BackgroundType.SOLID) argb(bg.color) else "#FF000000"
        sb.append("<Scene backgroundColor=\"$sceneColor\">")

        // Arka plan
        when (bg.type) {
            BackgroundType.SOLID -> Unit
            BackgroundType.LINEAR, BackgroundType.RADIAL -> {
                sb.append("<Group name=\"${gname()}\" x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\">")
                sb.append(ambientHide())
                sb.append("<PartDraw x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\">")
                sb.append("<Rectangle x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\"><Fill color=\"${argb(bg.color)}\">")
                if (bg.type == BackgroundType.LINEAR) {
                    val a = Math.toRadians(bg.angle.toDouble())
                    val r = CANVAS / 2.0
                    val sx = r - cos(a) * r; val sy = r - sin(a) * r
                    val ex = r + cos(a) * r; val ey = r + sin(a) * r
                    sb.append("<LinearGradient startX=\"${f(sx)}\" startY=\"${f(sy)}\" endX=\"${f(ex)}\" endY=\"${f(ey)}\" colors=\"${argb(bg.color)} ${argb(bg.color2)}\" positions=\"0 1\"/>")
                } else {
                    sb.append("<RadialGradient centerX=\"225\" centerY=\"225\" radius=\"318\" colors=\"${argb(bg.color)} ${argb(bg.color2)}\" positions=\"0 1\"/>")
                }
                sb.append("</Fill></Rectangle></PartDraw></Group>")
            }
            BackgroundType.PHOTO -> {
                val id = bg.imageId
                if (id != null) {
                    sb.append("<Group name=\"${gname()}\" x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\">")
                    if (!bg.photoInAmbient) sb.append(ambientHide()) else sb.append(ambientAlpha(90))
                    sb.append("<PartImage x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\"><Image resource=\"${imageResName(id)}\"/></PartImage>")
                    if (bg.dim > 0) {
                        val a = (bg.dim.coerceIn(0, 95) * 255 / 100)
                        sb.append("<PartDraw x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\"><Rectangle x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\"><Fill color=\"${"#%02X000000".format(a)}\"/></Rectangle></PartDraw>")
                    }
                    sb.append("</Group>")
                }
            }
        }

        // Düz renkli arka plan AOD'da siyaha döner (ekran yanmasın, pil gitmesin).
        if (bg.type == BackgroundType.SOLID && (bg.color and 0xFFFFFF) != 0L) {
            sb.append("<Group name=\"${gname()}\" x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\" alpha=\"0\">")
            sb.append(ambientAlpha(255))
            sb.append("<PartDraw x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\"><Rectangle x=\"0\" y=\"0\" width=\"$CANVAS\" height=\"$CANVAS\"><Fill color=\"#FF000000\"/></Rectangle></PartDraw></Group>")
        }

        for (e in d.elements) {
            // Komplikasyon yuvaları Scene'in doğrudan çocuğu olmak zorunda (Group içine giremez).
            if (e is Element.Complication) {
                if (slotNo < MAX_SLOTS) {
                    val key = "slot_$slotNo"
                    strings[key] = e.title.ifBlank { "Yuva ${slotNo + 1}" }
                    complication(sb, e, slotNo, key)
                    slotNo++
                }
                continue
            }
            sb.append("<Group name=\"${gname()}\" x=\"${e.x}\" y=\"${e.y}\" width=\"${e.w.coerceAtLeast(1)}\" height=\"${e.h.coerceAtLeast(1)}\">")
            when (e) {
                is Element.Picture -> sb.append(if (e.ambient) ambientAlpha(e.ambientAlpha) else ambientHide())
                is Element.Complication -> Unit // yuva kendi Variant'ını taşır
                else -> if (!e.ambient) sb.append(ambientHide())
            }
            when (e) {
                is Element.DigitalTime -> time(sb, e)
                is Element.AnalogHands -> hands(sb, e)
                is Element.Dial -> dial(sb, e)
                is Element.DateText -> date(sb, e)
                is Element.DataText -> data(sb, e)
                is Element.Gauge -> gauge(sb, e)
                is Element.Label -> sb.append(partText(0, 0, e.w, e.h, e.style, null, emptyList(), literal = e.text))
                is Element.Picture -> sb.append("<PartImage x=\"0\" y=\"0\" width=\"${e.w}\" height=\"${e.h}\" alpha=\"${e.alpha.coerceIn(0, 255)}\"><Image resource=\"${imageResName(e.imageId)}\"/></PartImage>")
                is Element.Shape -> shape(sb, e)
                is Element.Complication -> Unit
            }
            sb.append("</Group>")
        }
        sb.append("</Scene></WatchFace>\n")
        return WffResult(sb.toString(), strings)
    }

    /** WFF bir kadranda en fazla 8 komplikasyon yuvasına izin veriyor. */
    const val MAX_SLOTS = 8

    private fun f(v: Double) = ((v * 10).roundToInt() / 10.0).let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() }

    private fun ambientHide() = "<Variant mode=\"AMBIENT\" target=\"alpha\" value=\"0\"/>"
    private fun ambientAlpha(a: Int) = "<Variant mode=\"AMBIENT\" target=\"alpha\" value=\"${a.coerceIn(0, 255)}\"/>"

    private fun font(st: TextStyle, color: Long = st.color, size: Int = st.size) =
        "<Font family=\"${FontCatalog.wffFamily(st.font)}\" size=\"${size.coerceAtLeast(4)}\" weight=\"${st.weight.wff}\" color=\"${argb(color)}\">"

    /** Bir metin parçası. template null ise literal yazılır. */
    fun partText(
        x: Int, y: Int, w: Int, h: Int, st: TextStyle, template: String?, params: List<String>,
        literal: String? = null, color: Long = st.color, align: Align = st.align, upper: Boolean = false, size: Int = st.size,
    ): String {
        val inner = if (template != null) {
            val t = "<Template><![CDATA[$template]]>" + params.joinToString("") { "<Parameter expression=\"$it\"/>" } + "</Template>"
            if (upper) "<Upper>$t</Upper>" else t
        } else esc(literal ?: "")
        return "<PartText x=\"$x\" y=\"$y\" width=\"${w.coerceAtLeast(1)}\" height=\"${h.coerceAtLeast(1)}\">" +
            "<Text align=\"${align.wff}\" ellipsis=\"TRUE\">${font(st, color, size)}$inner</Font></Text></PartText>"
    }

    fun timeParts(fmt: TimeFormat): Pair<String, List<String>> = when (fmt) {
        TimeFormat.HH_MM -> "%s:%s" to listOf("[HOUR_0_23_Z]", "[MINUTE_Z]")
        TimeFormat.HH_MM_SS -> "%s:%s:%s" to listOf("[HOUR_0_23_Z]", "[MINUTE_Z]", "[SECOND_Z]")
        TimeFormat.H12_MM -> "%s:%s" to listOf("[HOUR_1_12]", "[MINUTE_Z]")
        TimeFormat.H12_MM_AMPM -> "%s:%s %s" to listOf("[HOUR_1_12]", "[MINUTE_Z]", "[AMPM_STRING]")
        TimeFormat.HH -> "%s" to listOf("[HOUR_0_23_Z]")
        TimeFormat.MM -> "%s" to listOf("[MINUTE_Z]")
    }

    private fun hourExpr(fmt: TimeFormat) = if (fmt == TimeFormat.H12_MM || fmt == TimeFormat.H12_MM_AMPM) "[HOUR_1_12]" else "[HOUR_0_23_Z]"

    private fun time(sb: StringBuilder, e: Element.DigitalTime) {
        val st = e.style
        val twoPart = e.format != TimeFormat.HH && e.format != TimeFormat.MM
        val mc = e.minuteColor ?: st.color
        if (twoPart && e.stacked) {
            val half = e.h / 2
            sb.append(partText(0, 0, e.w, half, st, "%s", listOf(hourExpr(e.format))))
            val rest = when (e.format) {
                TimeFormat.HH_MM_SS -> "%s:%s" to listOf("[MINUTE_Z]", "[SECOND_Z]")
                TimeFormat.H12_MM_AMPM -> "%s %s" to listOf("[MINUTE_Z]", "[AMPM_STRING]")
                else -> "%s" to listOf("[MINUTE_Z]")
            }
            sb.append(partText(0, half, e.w, e.h - half, st, rest.first, rest.second, color = mc))
        } else if (twoPart && e.minuteColor != null) {
            // İki renkli: saat sağa dayalı sol yarıda, iki nokta ortada, dakika sola dayalı sağ yarıda
            val colonW = (st.size * 0.34).roundToInt().coerceAtLeast(6)
            val left = (e.w - colonW) / 2
            sb.append(partText(0, 0, left, e.h, st, "%s", listOf(hourExpr(e.format)), align = Align.END))
            sb.append(partText(left, 0, colonW, e.h, st, null, emptyList(), literal = ":", align = Align.CENTER))
            val rest = when (e.format) {
                TimeFormat.HH_MM_SS -> "%s:%s" to listOf("[MINUTE_Z]", "[SECOND_Z]")
                TimeFormat.H12_MM_AMPM -> "%s %s" to listOf("[MINUTE_Z]", "[AMPM_STRING]")
                else -> "%s" to listOf("[MINUTE_Z]")
            }
            sb.append(partText(left + colonW, 0, e.w - left - colonW, e.h, st, rest.first, rest.second, color = mc, align = Align.START))
        } else {
            val (t, p) = timeParts(e.format)
            sb.append(partText(0, 0, e.w, e.h, st, t, p, color = if (e.format == TimeFormat.MM) mc else st.color))
        }
    }

    fun dateParts(fmt: DateFormat): Pair<String, List<String>> = when (fmt) {
        DateFormat.DOW_DAY_MON -> "%s %s %s" to listOf("[DAY_OF_WEEK_S]", "[DAY]", "[MONTH_S]")
        DateFormat.DOW_FULL -> "%s" to listOf("[DAY_OF_WEEK_F]")
        DateFormat.DAY_MONTH_FULL -> "%s %s" to listOf("[DAY]", "[MONTH_F]")
        DateFormat.NUMERIC -> "%s.%s.%s" to listOf("[DAY_Z]", "[MONTH_Z]", "[YEAR]")
        DateFormat.DAY_ONLY -> "%s" to listOf("[DAY]")
        DateFormat.FULL -> "%s, %s %s" to listOf("[DAY_OF_WEEK_F]", "[DAY]", "[MONTH_F]")
    }

    private fun date(sb: StringBuilder, e: Element.DateText) {
        val (t, p) = dateParts(e.format)
        sb.append(partText(0, 0, e.w, e.h, e.style, t, p, upper = e.uppercase))
    }

    fun dataParts(src: DataSource): Pair<String, List<String>> = when (src) {
        DataSource.BATTERY -> "%d%%" to listOf("[BATTERY_PERCENT]")
        DataSource.STEPS -> "%d" to listOf("[STEP_COUNT]")
        DataSource.HEART_RATE -> "%d" to listOf("[HEART_RATE]")
        DataSource.TEMPERATURE -> "%s°" to listOf("[WEATHER.TEMPERATURE]")
        DataSource.WEATHER_TEXT -> "%s" to listOf("[WEATHER.CONDITION_NAME]")
        DataSource.TEMP_HIGH_LOW -> "%s° / %s°" to listOf("[WEATHER.TEMPERATURE_HIGH]", "[WEATHER.TEMPERATURE_LOW]")
        DataSource.RAIN_CHANCE -> "%s%%" to listOf("[WEATHER.CHANCE_OF_PRECIPITATION]")
        DataSource.NOTIFICATIONS -> "%d" to listOf("[UNREAD_NOTIFICATION_COUNT]")
        DataSource.DAY_OF_YEAR -> "%d" to listOf("[DAY_OF_YEAR]")
        DataSource.WEEK -> "%d" to listOf("[WEEK_IN_YEAR]")
        DataSource.SECONDS -> "%s" to listOf("[SECOND_Z]")
    }

    private fun isWeather(src: DataSource) = src == DataSource.TEMPERATURE || src == DataSource.WEATHER_TEXT ||
        src == DataSource.TEMP_HIGH_LOW || src == DataSource.RAIN_CHANCE

    private fun pctEscape(s: String) = s.replace("%", "%%").replace("]]>", "]] >")

    private fun data(sb: StringBuilder, e: Element.DataText) {
        val (t, p) = dataParts(e.source)
        val tmpl = pctEscape(e.prefix) + t + pctEscape(e.suffix)
        val text = partText(0, 0, e.w, e.h, e.style, tmpl, p)
        if (isWeather(e.source)) {
            sb.append("<Condition><Expressions><Expression name=\"hava\"><![CDATA[[WEATHER.IS_AVAILABLE]]]></Expression></Expressions>")
            sb.append("<Compare expression=\"hava\">$text</Compare></Condition>")
        } else sb.append(text)
    }

    fun gaugeExpr(src: GaugeSource): String = when (src) {
        GaugeSource.BATTERY -> "[BATTERY_PERCENT] / 100"
        GaugeSource.STEPS -> "clamp([STEP_PERCENT], 0, 100) / 100"
        GaugeSource.SECONDS -> "[SECOND] / 60"
        GaugeSource.MINUTES -> "[MINUTE] / 60"
        GaugeSource.HOUR -> "[HOUR_0_11_MINUTE] / 12"
        GaugeSource.HEART_RATE -> "(clamp([HEART_RATE], 40, 180) - 40) / 140"
        GaugeSource.DAY_OF_MONTH -> "[DAY] / [DAYS_IN_MONTH]"
    }

    private fun gauge(sb: StringBuilder, e: Element.Gauge) {
        val t = e.thickness.coerceIn(1, 60)
        val m = t / 2.0 + 1
        val w = e.w - 2 * m; val h = e.h - 2 * m
        if (w <= 0 || h <= 0) return
        val cx = e.w / 2.0; val cy = e.h / 2.0
        val cap = if (e.rounded) "ROUND" else "BUTT"
        val start = e.startAngle; val end = e.startAngle + e.sweep
        sb.append("<PartDraw x=\"0\" y=\"0\" width=\"${e.w}\" height=\"${e.h}\">")
        sb.append("<Arc centerX=\"${f(cx)}\" centerY=\"${f(cy)}\" width=\"${f(w)}\" height=\"${f(h)}\" startAngle=\"$start\" endAngle=\"$end\"><Stroke thickness=\"$t\" color=\"${argb(e.trackColor)}\" cap=\"$cap\"/></Arc>")
        sb.append("<Arc centerX=\"${f(cx)}\" centerY=\"${f(cy)}\" width=\"${f(w)}\" height=\"${f(h)}\" startAngle=\"$start\" endAngle=\"$end\"><Stroke thickness=\"$t\" color=\"${argb(e.color)}\" cap=\"$cap\"/>")
        sb.append("<Transform target=\"endAngle\" value=\"$start + (clamp(${gaugeExpr(e.source)}, 0, 1)) * ${e.sweep}\"/></Arc>")
        sb.append("</PartDraw>")
    }

    private fun shape(sb: StringBuilder, e: Element.Shape) {
        val t = e.thickness.coerceIn(1, 80)
        val c = argb(e.color)
        sb.append("<PartDraw x=\"0\" y=\"0\" width=\"${e.w}\" height=\"${e.h}\">")
        when (e.kind) {
            ShapeKind.RING -> {
                val m = t / 2.0
                sb.append("<Ellipse x=\"${f(m)}\" y=\"${f(m)}\" width=\"${f(e.w - t.toDouble())}\" height=\"${f(e.h - t.toDouble())}\"><Stroke thickness=\"$t\" color=\"$c\"/></Ellipse>")
            }
            ShapeKind.CIRCLE -> sb.append("<Ellipse x=\"0\" y=\"0\" width=\"${e.w}\" height=\"${e.h}\"><Fill color=\"$c\"/></Ellipse>")
            ShapeKind.RECT -> sb.append("<Rectangle x=\"0\" y=\"0\" width=\"${e.w}\" height=\"${e.h}\"><Fill color=\"$c\"/></Rectangle>")
            ShapeKind.ROUNDED_RECT -> {
                val r = minOf(e.w, e.h) / 4
                sb.append("<RoundRectangle x=\"0\" y=\"0\" width=\"${e.w}\" height=\"${e.h}\" cornerRadiusX=\"$r\" cornerRadiusY=\"$r\"><Fill color=\"$c\"/></RoundRectangle>")
            }
            ShapeKind.LINE -> {
                val my = e.h / 2.0
                sb.append("<Line startX=\"0\" startY=\"${f(my)}\" endX=\"${e.w}\" endY=\"${f(my)}\"><Stroke thickness=\"$t\" color=\"$c\" cap=\"ROUND\"/></Line>")
            }
        }
        sb.append("</PartDraw>")
    }

    /** Akrep/yelkovan geometrisi, öğe kutusuna göre (r = yarıçap). Önizleme de aynısını kullanır. */
    data class HandGeom(val length: Double, val tail: Double, val width: Double, val tipWidth: Double)

    fun handGeom(style: HandStyle, which: Int, r: Double): HandGeom {
        // which: 0 akrep, 1 yelkovan, 2 saniye
        return when (which) {
            0 -> when (style) {
                HandStyle.CLASSIC -> HandGeom(r * 0.55, r * 0.12, r * 0.075, r * 0.05)
                HandStyle.SLIM -> HandGeom(r * 0.55, r * 0.08, r * 0.035, r * 0.035)
                HandStyle.SPORT -> HandGeom(r * 0.58, r * 0.10, r * 0.10, r * 0.10)
                HandStyle.BATON -> HandGeom(r * 0.55, r * 0.0, r * 0.12, r * 0.12)
                HandStyle.ARROW -> HandGeom(r * 0.56, r * 0.10, r * 0.06, r * 0.06)
            }
            1 -> when (style) {
                HandStyle.CLASSIC -> HandGeom(r * 0.82, r * 0.12, r * 0.06, r * 0.04)
                HandStyle.SLIM -> HandGeom(r * 0.86, r * 0.08, r * 0.03, r * 0.03)
                HandStyle.SPORT -> HandGeom(r * 0.86, r * 0.10, r * 0.08, r * 0.08)
                HandStyle.BATON -> HandGeom(r * 0.84, r * 0.0, r * 0.09, r * 0.09)
                HandStyle.ARROW -> HandGeom(r * 0.84, r * 0.10, r * 0.05, r * 0.05)
            }
            else -> HandGeom(r * 0.9, r * 0.18, r * 0.018, r * 0.018)
        }
    }

    private fun hands(sb: StringBuilder, e: Element.AnalogHands) {
        val s = minOf(e.w, e.h)
        val ox = (e.w - s) / 2; val oy = (e.h - s) / 2
        val r = s / 2.0
        fun hand(which: Int, color: Long, expr: String, name: String) {
            val g = handGeom(e.style, which, r)
            sb.append("<Group name=\"$name\" x=\"$ox\" y=\"$oy\" width=\"$s\" height=\"$s\" pivotX=\"0.5\" pivotY=\"0.5\">")
            if (which == 2) sb.append(ambientHide())
            sb.append("<Transform target=\"angle\" value=\"$expr\"/>")
            sb.append("<PartDraw x=\"0\" y=\"0\" width=\"$s\" height=\"$s\">")
            val c = argb(color)
            val w = g.width; val top = r - g.length; val h = g.length + g.tail
            val rr = if (e.style == HandStyle.BATON || e.style == HandStyle.SPORT) w / 2 else w / 3
            sb.append("<RoundRectangle x=\"${f(r - w / 2)}\" y=\"${f(top)}\" width=\"${f(w)}\" height=\"${f(h)}\" cornerRadiusX=\"${f(rr)}\" cornerRadiusY=\"${f(rr)}\"><Fill color=\"$c\"/></RoundRectangle>")
            if (e.style == HandStyle.ARROW && which < 2) {
                // ok ucu: uçta daha geniş kısa bir çubuk
                val aw = w * 2.6; val ah = g.length * 0.18
                sb.append("<RoundRectangle x=\"${f(r - aw / 2)}\" y=\"${f(top)}\" width=\"${f(aw)}\" height=\"${f(ah)}\" cornerRadiusX=\"${f(aw / 2)}\" cornerRadiusY=\"${f(aw / 2)}\"><Fill color=\"$c\"/></RoundRectangle>")
            }
            if (e.style == HandStyle.SPORT && which < 2) {
                // ortasında koyu şerit (lume görünümü)
                val iw = w * 0.4
                sb.append("<RoundRectangle x=\"${f(r - iw / 2)}\" y=\"${f(top + w)}\" width=\"${f(iw)}\" height=\"${f(g.length * 0.6)}\" cornerRadiusX=\"${f(iw / 2)}\" cornerRadiusY=\"${f(iw / 2)}\"><Fill color=\"#80000000\"/></RoundRectangle>")
            }
            sb.append("</PartDraw></Group>")
        }
        hand(0, e.hourColor, "[HOUR_0_11_MINUTE] * 30", "akrep")
        hand(1, e.minuteColor, "[MINUTE_SECOND] * 6", "yelkovan")
        if (e.showSeconds) hand(2, e.secondColor, "[SECOND] * 6", "saniye")
        val cd = r * 0.09
        sb.append("<PartDraw x=\"$ox\" y=\"$oy\" width=\"$s\" height=\"$s\">")
        sb.append("<Ellipse x=\"${f(r - cd / 2)}\" y=\"${f(r - cd / 2)}\" width=\"${f(cd)}\" height=\"${f(cd)}\"><Fill color=\"${argb(e.centerColor)}\"/></Ellipse>")
        sb.append("</PartDraw>")
    }

    val ROMAN = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")

    fun numeralText(n: Numerals, i: Int): String? = when (n) {
        Numerals.NONE -> null
        Numerals.FOUR -> if (i % 3 == 0) (if (i == 0) "12" else "$i") else null
        Numerals.TWELVE -> if (i == 0) "12" else "$i"
        Numerals.ROMAN_FOUR -> if (i % 3 == 0) ROMAN[i] else null
        Numerals.ROMAN_TWELVE -> ROMAN[i]
    }

    private fun dial(sb: StringBuilder, e: Element.Dial) {
        val s = minOf(e.w, e.h)
        val ox = (e.w - s) / 2.0; val oy = (e.h - s) / 2.0
        val r = s / 2.0
        val cx = ox + r; val cy = oy + r
        if (e.ticks != TickStyle.NONE) {
            sb.append("<PartDraw x=\"0\" y=\"0\" width=\"${e.w}\" height=\"${e.h}\">")
            for (i in 0 until 60) {
                val hour = i % 5 == 0
                if (e.ticks == TickStyle.HOURS_ONLY && !hour) continue
                val a = Math.toRadians(i * 6.0 - 90)
                val c = argb(if (hour) e.accentColor else e.color)
                if (e.ticks == TickStyle.DOTS) {
                    val d = if (hour) r * 0.045 else r * 0.018
                    val rr = r * 0.95
                    val px = cx + cos(a) * rr; val py = cy + sin(a) * rr
                    sb.append("<Ellipse x=\"${f(px - d / 2)}\" y=\"${f(py - d / 2)}\" width=\"${f(d)}\" height=\"${f(d)}\"><Fill color=\"$c\"/></Ellipse>")
                } else {
                    val len = if (hour) r * (if (e.ticks == TickStyle.BOLD) 0.13 else 0.09) else r * 0.045
                    val th = if (hour) (if (e.ticks == TickStyle.BOLD) r * 0.035 else r * 0.018) else r * 0.008
                    val r1 = r * 0.985; val r0 = r1 - len
                    sb.append("<Line startX=\"${f(cx + cos(a) * r0)}\" startY=\"${f(cy + sin(a) * r0)}\" endX=\"${f(cx + cos(a) * r1)}\" endY=\"${f(cy + sin(a) * r1)}\"><Stroke thickness=\"${f(th.coerceAtLeast(1.0))}\" color=\"$c\" cap=\"BUTT\"/></Line>")
                }
            }
            sb.append("</PartDraw>")
        }
        if (e.numerals != Numerals.NONE) {
            val ns = e.numeralStyle
            val rr = r * (if (e.ticks == TickStyle.NONE) 0.86 else 0.76)
            val box = (ns.size * 2.2).roundToInt()
            val bh = (ns.size * 1.4).roundToInt()
            for (i in 0 until 12) {
                val t = numeralText(e.numerals, i) ?: continue
                val a = Math.toRadians(i * 30.0 - 90)
                val px = cx + cos(a) * rr; val py = cy + sin(a) * rr
                sb.append(partText((px - box / 2.0).roundToInt(), (py - bh / 2.0).roundToInt(), box, bh, ns, null, emptyList(), literal = t, align = Align.CENTER))
            }
        }
    }

    private fun complication(sb: StringBuilder, e: Element.Complication, slotId: Int, nameKey: String) {
        val w = e.w; val h = e.h
        val round = e.shape == CompShape.CIRCLE
        val T = "[COMPLICATION.TEXT]"; val TI = "[COMPLICATION.TITLE]"; val MI = "[COMPLICATION.MONOCHROMATIC_IMAGE]"
        val txt = TextStyle(font = FontCatalog.SYSTEM, size = (minOf(w, h) * 0.27).roundToInt().coerceAtLeast(10), color = e.textColor, weight = Weight.BOLD)
        val small = txt.copy(size = (minOf(w, h) * 0.18).roundToInt().coerceAtLeast(8), weight = Weight.NORMAL, color = e.ringColor)
        fun bgShape(): String = when (e.shape) {
            CompShape.CIRCLE -> "<PartDraw x=\"0\" y=\"0\" width=\"$w\" height=\"$h\"><Ellipse x=\"0\" y=\"0\" width=\"$w\" height=\"$h\"><Fill color=\"${argb(e.bgColor)}\"/></Ellipse></PartDraw>"
            CompShape.ROUNDED -> {
                val r = minOf(w, h) / 3
                "<PartDraw x=\"0\" y=\"0\" width=\"$w\" height=\"$h\"><RoundRectangle x=\"0\" y=\"0\" width=\"$w\" height=\"$h\" cornerRadiusX=\"$r\" cornerRadiusY=\"$r\"><Fill color=\"${argb(e.bgColor)}\"/></RoundRectangle></PartDraw>"
            }
            CompShape.NONE -> ""
        }
        fun ring(): String = when (e.shape) {
            CompShape.CIRCLE -> "<PartDraw x=\"0\" y=\"0\" width=\"$w\" height=\"$h\"><Ellipse x=\"2\" y=\"2\" width=\"${w - 4}\" height=\"${h - 4}\"><Stroke thickness=\"2\" color=\"${argb(e.ringColor)}\"/></Ellipse></PartDraw>"
            CompShape.ROUNDED -> {
                val r = minOf(w, h) / 3
                "<PartDraw x=\"0\" y=\"0\" width=\"$w\" height=\"$h\"><RoundRectangle x=\"1\" y=\"1\" width=\"${w - 2}\" height=\"${h - 2}\" cornerRadiusX=\"$r\" cornerRadiusY=\"$r\"><Stroke thickness=\"2\" color=\"${argb(e.ringColor)}\"/></RoundRectangle></PartDraw>"
            }
            CompShape.NONE -> ""
        }
        fun icon(x: Int, y: Int, s: Int, res: String) =
            "<PartImage x=\"$x\" y=\"$y\" width=\"$s\" height=\"$s\" tintColor=\"${argb(e.textColor)}\"><Image resource=\"$res\"/></PartImage>"
        val m = minOf(w, h)
        val padX = (w * 0.10).roundToInt()
        val tw = w - 2 * padX
        val th = (txt.size * 1.3).roundToInt()
        fun textBlock(): String {
            val ic = (m * 0.30).roundToInt()
            val sbx = StringBuilder()
            sbx.append("<Condition><Expressions>")
            sbx.append("<Expression name=\"img_text\"><![CDATA[$MI != null && $T != null]]></Expression>")
            sbx.append("<Expression name=\"title_text\"><![CDATA[$TI != null && $T != null]]></Expression>")
            sbx.append("<Expression name=\"text\"><![CDATA[$T != null]]></Expression>")
            sbx.append("<Expression name=\"img\"><![CDATA[$MI != null]]></Expression>")
            sbx.append("</Expressions>")
            sbx.append("<Compare expression=\"img_text\">" + icon((w - ic) / 2, (h * 0.17).roundToInt(), ic, MI) +
                partText(padX, (h * 0.48).roundToInt(), tw, th, txt, "%s", listOf(T)) + "</Compare>")
            sbx.append("<Compare expression=\"title_text\">" + partText(padX, (h * 0.22).roundToInt(), tw, th, txt, "%s", listOf(T)) +
                partText(padX, (h * 0.56).roundToInt(), tw, (small.size * 1.3).roundToInt(), small, "%s", listOf(TI)) + "</Compare>")
            sbx.append("<Compare expression=\"text\">" + partText(padX, (h - th) / 2, tw, th, txt, "%s", listOf(T)) + "</Compare>")
            val bi = (m * 0.42).roundToInt()
            sbx.append("<Compare expression=\"img\">" + icon((w - bi) / 2, (h - bi) / 2, bi, MI) + "</Compare>")
            sbx.append("</Condition>")
            return sbx.toString()
        }
        fun arc(expr: String): String {
            val mm = 5.0; val aw = w - 2 * mm; val ah = h - 2 * mm
            val c1 = aw / 2; val c2 = ah / 2
            return "<PartDraw x=\"${f(mm)}\" y=\"${f(mm)}\" width=\"${f(aw)}\" height=\"${f(ah)}\">" +
                "<Arc centerX=\"${f(c1)}\" centerY=\"${f(c2)}\" width=\"${f(aw)}\" height=\"${f(ah)}\" startAngle=\"-140\" endAngle=\"140\"><Stroke thickness=\"5\" color=\"#40FFFFFF\" cap=\"ROUND\"/></Arc>" +
                "<Arc centerX=\"${f(c1)}\" centerY=\"${f(c2)}\" width=\"${f(aw)}\" height=\"${f(ah)}\" startAngle=\"-140\" endAngle=\"140\"><Stroke thickness=\"5\" color=\"${argb(e.ringColor)}\" cap=\"ROUND\"/>" +
                "<Transform target=\"endAngle\" value=\"-140 + ($expr) * 280\"/></Arc></PartDraw>"
        }
        val ranged = "(clamp([COMPLICATION.RANGED_VALUE_VALUE], [COMPLICATION.RANGED_VALUE_MIN], [COMPLICATION.RANGED_VALUE_MAX]) - [COMPLICATION.RANGED_VALUE_MIN])" +
            " / ([COMPLICATION.RANGED_VALUE_MAX] - [COMPLICATION.RANGED_VALUE_MIN])"
        val goal = "clamp([COMPLICATION.GOAL_PROGRESS_VALUE], 0, [COMPLICATION.GOAL_PROGRESS_TARGET_VALUE]) / [COMPLICATION.GOAL_PROGRESS_TARGET_VALUE]"
        val simg = (m * 0.62).roundToInt()
        val bounding = if (round) "<BoundingOval x=\"0\" y=\"0\" width=\"$w\" height=\"$h\" outlinePadding=\"2\"/>"
        else "<BoundingRoundBox x=\"0\" y=\"0\" width=\"$w\" height=\"$h\" cornerRadius=\"${m / 3}\" outlinePadding=\"2\"/>"
        sb.append("<ComplicationSlot x=\"${e.x}\" y=\"${e.y}\" width=\"$w\" height=\"$h\" slotId=\"$slotId\" displayName=\"$nameKey\" ")
        sb.append("supportedTypes=\"SHORT_TEXT RANGED_VALUE GOAL_PROGRESS SMALL_IMAGE MONOCHROMATIC_IMAGE EMPTY\" isCustomizable=\"TRUE\">")
        if (e.provider == Provider.EMPTY) {
            sb.append("<DefaultProviderPolicy defaultSystemProvider=\"EMPTY\" defaultSystemProviderType=\"EMPTY\"/>")
        } else {
            sb.append("<DefaultProviderPolicy defaultSystemProvider=\"${e.provider.wff}\" defaultSystemProviderType=\"${e.provider.type}\"/>")
        }
        sb.append(bounding)
        if (!e.ambient) sb.append(ambientHide())
        sb.append("<Complication type=\"SHORT_TEXT\">${bgShape()}${ring()}${textBlock()}</Complication>")
        sb.append("<Complication type=\"RANGED_VALUE\">${bgShape()}${arc(ranged)}${textBlock()}</Complication>")
        sb.append("<Complication type=\"GOAL_PROGRESS\">${bgShape()}${arc(goal)}${textBlock()}</Complication>")
        sb.append("<Complication type=\"SMALL_IMAGE\">${bgShape()}${ring()}<PartImage x=\"${(w - simg) / 2}\" y=\"${(h - simg) / 2}\" width=\"$simg\" height=\"$simg\"><Image resource=\"[COMPLICATION.SMALL_IMAGE]\"/></PartImage></Complication>")
        val mi = (m * 0.45).roundToInt()
        sb.append("<Complication type=\"MONOCHROMATIC_IMAGE\">${bgShape()}${ring()}${icon((w - mi) / 2, (h - mi) / 2, mi, MI)}</Complication>")
        sb.append("<Complication type=\"EMPTY\"></Complication>")
        sb.append("</ComplicationSlot>")
    }
}
