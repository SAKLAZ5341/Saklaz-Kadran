package com.saklaz.kadran.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Kadran tuvali: Watch Face Format'ta 450 x 450 kare, saatte daire olarak kırpılır. */
const val CANVAS = 450

@Serializable
data class Design(
    val id: String,
    val name: String,
    val background: Background = Background(),
    val elements: List<Element> = emptyList(),
    val updatedAt: Long = 0L,
    val schema: Int = 1,
)

@Serializable
enum class BackgroundType { SOLID, LINEAR, RADIAL, PHOTO }

@Serializable
data class Background(
    val type: BackgroundType = BackgroundType.SOLID,
    val color: Long = 0xFF000000,
    val color2: Long = 0xFF16325C,
    /** Doğrusal geçişin yönü, derece (0 = soldan sağa, 90 = yukarıdan aşağı). */
    val angle: Int = 90,
    /** Fotoğrafın telefon tarafındaki kimliği (images klasöründeki dosya). */
    val imageId: String? = null,
    /** Fotoğraf üstüne konan karartma, yüzde 0..90. */
    val dim: Int = 25,
    /** Ekran her zaman açıkken (AOD) fotoğraf görünsün mü. Kapalıyken siyah olur, pil dostu. */
    val photoInAmbient: Boolean = false,
)

@Serializable
enum class Weight(val wff: String) {
    THIN("THIN"), LIGHT("LIGHT"), NORMAL("NORMAL"), MEDIUM("MEDIUM"),
    SEMI_BOLD("SEMI_BOLD"), BOLD("BOLD"), BLACK("BLACK")
}

@Serializable
enum class Align(val wff: String) { START("START"), CENTER("CENTER"), END("END") }

@Serializable
data class TextStyle(
    val font: String = FontCatalog.SYSTEM,
    val size: Int = 32,
    val color: Long = 0xFFFFFFFF,
    val weight: Weight = Weight.NORMAL,
    val align: Align = Align.CENTER,
)

@Serializable
enum class TimeFormat { HH_MM, HH_MM_SS, H12_MM, H12_MM_AMPM, HH, MM }

@Serializable
enum class DateFormat {
    /** CMT 19 ARA */ DOW_DAY_MON,
    /** Cumartesi */ DOW_FULL,
    /** 19 Aralık */ DAY_MONTH_FULL,
    /** 19.12.2026 */ NUMERIC,
    /** 19 */ DAY_ONLY,
    /** Cumartesi, 19 Aralık */ FULL,
}

@Serializable
enum class DataSource(val label: String) {
    BATTERY("Pil"), STEPS("Adım"), HEART_RATE("Nabız"), TEMPERATURE("Sıcaklık"),
    WEATHER_TEXT("Hava durumu"), TEMP_HIGH_LOW("En yüksek / en düşük"), RAIN_CHANCE("Yağış ihtimali"),
    NOTIFICATIONS("Okunmamış bildirim"), DAY_OF_YEAR("Yılın günü"), WEEK("Hafta numarası"), SECONDS("Saniye"),
}

@Serializable
enum class GaugeSource(val label: String) {
    BATTERY("Pil"), STEPS("Adım hedefi"), SECONDS("Saniye"), MINUTES("Dakika"),
    HOUR("Saat"), HEART_RATE("Nabız (40-180)"), DAY_OF_MONTH("Ayın günü"),
}

@Serializable
enum class HandStyle(val label: String) { CLASSIC("Klasik"), SLIM("İnce"), SPORT("Sportif"), BATON("Kalın çubuk"), ARROW("Ok uçlu") }

@Serializable
enum class TickStyle(val label: String) { NONE("Yok"), LINES("Çizgi"), HOURS_ONLY("Sadece saatler"), DOTS("Nokta"), BOLD("Kalın") }

@Serializable
enum class Numerals(val label: String) { NONE("Yok"), FOUR("4 rakam"), TWELVE("12 rakam"), ROMAN_FOUR("4 Roma"), ROMAN_TWELVE("12 Roma") }

@Serializable
enum class CompShape(val label: String) { CIRCLE("Daire"), ROUNDED("Yuvarlak köşe"), NONE("Arka plansız") }

/**
 * Saatin sistem veri sağlayıcıları. Kullanıcı saatte uzun basıp her yuvayı başka bir
 * sağlayıcıya değiştirebilir; burada seçilen ilk açılıştaki varsayılandır.
 */
@Serializable
enum class Provider(val wff: String, val type: String, val label: String) {
    BATTERY("WATCH_BATTERY", "RANGED_VALUE", "Pil"),
    STEPS("STEP_COUNT", "SHORT_TEXT", "Adım"),
    HEART_RATE("HEART_RATE", "SHORT_TEXT", "Nabız"),
    SUNRISE_SUNSET("SUNRISE_SUNSET", "SHORT_TEXT", "Gün doğumu / batımı"),
    NOTIFICATIONS("UNREAD_NOTIFICATION_COUNT", "SHORT_TEXT", "Bildirimler"),
    NEXT_EVENT("NEXT_EVENT", "SHORT_TEXT", "Sıradaki etkinlik"),
    WORLD_CLOCK("WORLD_CLOCK", "SHORT_TEXT", "Dünya saati"),
    DATE("DAY_OF_WEEK", "SHORT_TEXT", "Haftanın günü"),
    DAY_AND_DATE("DAY_AND_DATE", "SHORT_TEXT", "Gün ve tarih"),
    APP_SHORTCUT("APP_SHORTCUT", "SMALL_IMAGE", "Uygulama kısayolu"),
    EMPTY("EMPTY", "EMPTY", "Boş (saatte seçerim)"),
}

@Serializable
enum class ShapeKind(val label: String) { RING("Halka"), CIRCLE("Daire"), RECT("Dikdörtgen"), ROUNDED_RECT("Yuvarlak dikdörtgen"), LINE("Çizgi") }

@Serializable
sealed class Element {
    abstract val id: String
    abstract val x: Int
    abstract val y: Int
    abstract val w: Int
    abstract val h: Int
    /** Ekran her zaman açık (AOD) modunda görünsün mü. */
    abstract val ambient: Boolean

    @Serializable @SerialName("time")
    data class DigitalTime(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = true,
        val format: TimeFormat = TimeFormat.HH_MM,
        val style: TextStyle = TextStyle(size = 84, weight = Weight.BOLD),
        /** Dakika için ayrı renk (iki renkli saat). null ise saat rengiyle aynı. */
        val minuteColor: Long? = null,
        /** Saat üstte, dakika altta. */
        val stacked: Boolean = false,
    ) : Element()

    @Serializable @SerialName("hands")
    data class AnalogHands(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = true,
        val style: HandStyle = HandStyle.CLASSIC,
        val hourColor: Long = 0xFFFFFFFF,
        val minuteColor: Long = 0xFFFFFFFF,
        val secondColor: Long = 0xFFFF5A5F,
        val showSeconds: Boolean = true,
        val centerColor: Long = 0xFFFFFFFF,
    ) : Element()

    @Serializable @SerialName("dial")
    data class Dial(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = true,
        val ticks: TickStyle = TickStyle.LINES,
        val numerals: Numerals = Numerals.TWELVE,
        val color: Long = 0xFFFFFFFF,
        val accentColor: Long = 0xFF6EA8F5,
        val numeralStyle: TextStyle = TextStyle(size = 30, weight = Weight.MEDIUM),
    ) : Element()

    @Serializable @SerialName("date")
    data class DateText(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = true,
        val format: DateFormat = DateFormat.DOW_DAY_MON,
        val style: TextStyle = TextStyle(size = 26, weight = Weight.MEDIUM, color = 0xFF6EA8F5),
        val uppercase: Boolean = false,
    ) : Element()

    @Serializable @SerialName("data")
    data class DataText(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = false,
        val source: DataSource = DataSource.BATTERY,
        val prefix: String = "",
        val suffix: String = "",
        val style: TextStyle = TextStyle(size = 22),
    ) : Element()

    @Serializable @SerialName("gauge")
    data class Gauge(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = false,
        val source: GaugeSource = GaugeSource.BATTERY,
        val startAngle: Int = -140,
        val sweep: Int = 280,
        val thickness: Int = 8,
        val color: Long = 0xFF3DDC84,
        val trackColor: Long = 0x40FFFFFF,
        val rounded: Boolean = true,
    ) : Element()

    @Serializable @SerialName("text")
    data class Label(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = false,
        val text: String = "Yazı",
        val style: TextStyle = TextStyle(size = 24),
    ) : Element()

    @Serializable @SerialName("image")
    data class Picture(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = false,
        val imageId: String,
        val alpha: Int = 255,
        /** AOD modunda soluk göster (alfa). 0 = gizli. */
        val ambientAlpha: Int = 110,
    ) : Element()

    @Serializable @SerialName("comp")
    data class Complication(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = false,
        val provider: Provider = Provider.STEPS,
        val shape: CompShape = CompShape.CIRCLE,
        val bgColor: Long = 0xB3000000,
        val ringColor: Long = 0xFF6EA8F5,
        val textColor: Long = 0xFFFFFFFF,
        val title: String = "",
    ) : Element()

    @Serializable @SerialName("shape")
    data class Shape(
        override val id: String, override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        override val ambient: Boolean = false,
        val kind: ShapeKind = ShapeKind.RING,
        val color: Long = 0xFF6EA8F5,
        val thickness: Int = 4,
    ) : Element()
}

fun Element.withFrame(x: Int = this.x, y: Int = this.y, w: Int = this.w, h: Int = this.h): Element = when (this) {
    is Element.DigitalTime -> copy(x = x, y = y, w = w, h = h)
    is Element.AnalogHands -> copy(x = x, y = y, w = w, h = h)
    is Element.Dial -> copy(x = x, y = y, w = w, h = h)
    is Element.DateText -> copy(x = x, y = y, w = w, h = h)
    is Element.DataText -> copy(x = x, y = y, w = w, h = h)
    is Element.Gauge -> copy(x = x, y = y, w = w, h = h)
    is Element.Label -> copy(x = x, y = y, w = w, h = h)
    is Element.Picture -> copy(x = x, y = y, w = w, h = h)
    is Element.Complication -> copy(x = x, y = y, w = w, h = h)
    is Element.Shape -> copy(x = x, y = y, w = w, h = h)
}

fun Element.withAmbient(v: Boolean): Element = when (this) {
    is Element.DigitalTime -> copy(ambient = v)
    is Element.AnalogHands -> copy(ambient = v)
    is Element.Dial -> copy(ambient = v)
    is Element.DateText -> copy(ambient = v)
    is Element.DataText -> copy(ambient = v)
    is Element.Gauge -> copy(ambient = v)
    is Element.Label -> copy(ambient = v)
    is Element.Picture -> copy(ambient = v)
    is Element.Complication -> copy(ambient = v)
    is Element.Shape -> copy(ambient = v)
}

/** Kullanıcıya gösterilen öğe türü adı. */
val Element.kindLabel: String
    get() = when (this) {
        is Element.DigitalTime -> "Dijital saat"
        is Element.AnalogHands -> "Akrep ve yelkovan"
        is Element.Dial -> "Kadran çizgileri ve rakamlar"
        is Element.DateText -> "Tarih"
        is Element.DataText -> "Veri: ${source.label}"
        is Element.Gauge -> "Gösterge halkası: ${source.label}"
        is Element.Label -> "Yazı: ${text.take(14)}"
        is Element.Picture -> "Resim / logo"
        is Element.Complication -> "Komplikasyon: ${provider.label}"
        is Element.Shape -> "Şekil: ${kind.label}"
    }

/** Fontlar: SYNC_TO_DEVICE (saatin kendi yazı tipi) ve uygulamaya gömülü açık lisanslı fontlar. */
object FontCatalog {
    const val SYSTEM = "system"

    data class FontInfo(val id: String, val label: String, val file: String)

    val bundled = listOf(
        FontInfo("bebas", "Bebas Neue", "bebas.ttf"),
        FontInfo("anton", "Anton", "anton.ttf"),
        FontInfo("audiowide", "Audiowide", "audiowide.ttf"),
        FontInfo("chakra", "Chakra Petch", "chakra.ttf"),
        FontInfo("righteous", "Righteous", "righteous.ttf"),
    )

    val all: List<Pair<String, String>> = listOf(SYSTEM to "Saatin yazı tipi") + bundled.map { it.id to it.label }

    fun label(id: String) = all.firstOrNull { it.first == id }?.second ?: "Saatin yazı tipi"

    /** WFF'teki family değeri: res/font içindeki kaynak adı. */
    fun wffFamily(id: String) = if (id == SYSTEM || bundled.none { it.id == id }) "SYNC_TO_DEVICE" else "font_$id"
}

val DesignJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
    classDiscriminator = "tur"
}

fun Design.toJson(): String = DesignJson.encodeToString(Design.serializer(), this)
fun designFromJson(s: String): Design = DesignJson.decodeFromString(Design.serializer(), s)

/** Tasarımda kullanılan resim kimlikleri (arka plan fotoğrafı + resim öğeleri). */
fun Design.usedImageIds(): Set<String> = buildSet {
    if (background.type == BackgroundType.PHOTO) background.imageId?.let { add(it) }
    elements.filterIsInstance<Element.Picture>().forEach { add(it.imageId) }
}

/** Tasarımda kullanılan gömülü font kimlikleri. */
fun Design.usedFonts(): Set<String> = buildSet {
    for (e in elements) {
        val f = when (e) {
            is Element.DigitalTime -> e.style.font
            is Element.DateText -> e.style.font
            is Element.DataText -> e.style.font
            is Element.Label -> e.style.font
            is Element.Dial -> if (e.numerals != Numerals.NONE) e.numeralStyle.font else null
            else -> null
        }
        if (f != null && FontCatalog.bundled.any { it.id == f }) add(f)
    }
}
