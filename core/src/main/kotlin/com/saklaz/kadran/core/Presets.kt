package com.saklaz.kadran.core

/** Hazır başlangıç tasarımları. */
object Presets {
    /** Uygulamayla gelen hazır resimler (telefon tarafında assets/builtin/<id>.png). */
    const val ASEDEN_LOGO = "aseden_logo"
    const val ASEDEN_MARK = "aseden_isaret"
    val BUILTIN_IMAGES = setOf(ASEDEN_LOGO, ASEDEN_MARK)

    private var n = 0
    private fun id(p: String) = "$p${n++}"

    fun all(newId: String): List<Design> = listOf(aseden(newId), analog(newId), sport(newId), minimal(newId), blank(newId))

    fun blank(newId: String) = Design(
        id = newId, name = "Boş kadran",
        elements = listOf(
            Element.DigitalTime(id("t"), 75, 165, 300, 110, style = TextStyle(size = 88, weight = Weight.BOLD)),
        ),
    )

    fun aseden(newId: String): Design {
        val blue = 0xFF6EA8F5
        val sl = 68; val sb = 72
        fun slot(cx: Int, cy: Int, s: Int, p: Provider, t: String) =
            Element.Complication(id("c"), cx - s / 2, cy - s / 2, s, s, provider = p, ringColor = blue, title = t)
        return Design(
            id = newId, name = "ASEDEN",
            background = Background(type = BackgroundType.RADIAL, color = 0xFF16325C, color2 = 0xFF050B16),
            elements = listOf(
                Element.Picture(id("i"), 161, 30, 128, 74, imageId = ASEDEN_LOGO, ambientAlpha = 110, ambient = true),
                Element.DigitalTime(id("t"), 96, 112, 258, 108, style = TextStyle(size = 84, weight = Weight.BOLD)),
                Element.DateText(id("d"), 100, 218, 250, 36, style = TextStyle(size = 26, weight = Weight.MEDIUM, color = blue)),
                Element.DataText(id("w"), 100, 254, 250, 32, source = DataSource.TEMPERATURE, style = TextStyle(size = 21, color = 0xFFE0E6F0)),
                slot(62, 140, sl, Provider.BATTERY, "Sol üst"),
                slot(58, 225, sl, Provider.HEART_RATE, "Sol orta"),
                slot(62, 310, sl, Provider.STEPS, "Sol alt"),
                slot(388, 140, sl, Provider.SUNRISE_SUNSET, "Sağ üst"),
                slot(392, 225, sl, Provider.NOTIFICATIONS, "Sağ orta"),
                slot(388, 310, sl, Provider.NEXT_EVENT, "Sağ alt"),
                slot(182, 360, sb, Provider.WORLD_CLOCK, "Alt sol"),
                slot(268, 360, sb, Provider.APP_SHORTCUT, "Alt sağ"),
            ),
        )
    }

    fun analog(newId: String) = Design(
        id = newId, name = "Klasik analog",
        background = Background(type = BackgroundType.RADIAL, color = 0xFF20242C, color2 = 0xFF000000),
        elements = listOf(
            Element.Dial(id("k"), 0, 0, 450, 450, ticks = TickStyle.LINES, numerals = Numerals.TWELVE, accentColor = 0xFFE8C35A),
            Element.DateText(id("d"), 290, 205, 90, 40, format = DateFormat.DAY_ONLY, style = TextStyle(size = 26, weight = Weight.BOLD, color = 0xFFE8C35A)),
            Element.Complication(id("c"), 175, 280, 100, 100, provider = Provider.STEPS, ringColor = 0xFFE8C35A, title = "Alt"),
            Element.Complication(id("c"), 175, 70, 100, 100, provider = Provider.BATTERY, ringColor = 0xFFE8C35A, title = "Üst"),
            Element.AnalogHands(id("h"), 0, 0, 450, 450, style = HandStyle.CLASSIC, secondColor = 0xFFE8C35A),
        ),
    )

    fun sport(newId: String) = Design(
        id = newId, name = "Sportif",
        background = Background(type = BackgroundType.SOLID, color = 0xFF000000),
        elements = listOf(
            Element.Gauge(id("g"), 12, 12, 426, 426, source = GaugeSource.STEPS, startAngle = 200, sweep = 140, thickness = 14, color = 0xFFFF8A3D),
            Element.Gauge(id("g"), 12, 12, 426, 426, source = GaugeSource.BATTERY, startAngle = 20, sweep = 140, thickness = 14, color = 0xFF3DDC84),
            Element.DigitalTime(id("t"), 60, 110, 330, 230, format = TimeFormat.HH_MM, stacked = true,
                style = TextStyle(font = "bebas", size = 118, color = 0xFFFFFFFF), minuteColor = 0xFFFF8A3D),
            Element.DateText(id("d"), 110, 62, 230, 40, uppercase = true, style = TextStyle(font = "bebas", size = 34, color = 0xFFB0B8C4)),
            Element.DataText(id("s"), 70, 340, 160, 40, source = DataSource.STEPS, suffix = " adım", style = TextStyle(size = 24, color = 0xFFFF8A3D, align = Align.CENTER)),
            Element.DataText(id("b"), 230, 340, 150, 40, source = DataSource.HEART_RATE, prefix = "♥ ", style = TextStyle(size = 24, color = 0xFFFF5A5F, align = Align.CENTER)),
        ),
    )

    fun minimal(newId: String) = Design(
        id = newId, name = "Sade",
        background = Background(type = BackgroundType.LINEAR, color = 0xFF0F2027, color2 = 0xFF2C5364, angle = 90),
        elements = listOf(
            Element.Shape(id("s"), 25, 25, 400, 400, kind = ShapeKind.RING, color = 0x40FFFFFF, thickness = 2),
            Element.DigitalTime(id("t"), 50, 150, 350, 120, style = TextStyle(font = "audiowide", size = 80, color = 0xFFFFFFFF)),
            Element.DateText(id("d"), 75, 275, 300, 40, format = DateFormat.FULL, style = TextStyle(size = 24, color = 0xFFB0D8E8)),
            Element.Gauge(id("g"), 25, 25, 400, 400, source = GaugeSource.SECONDS, startAngle = 0, sweep = 360, thickness = 2, color = 0xFFFFFFFF, trackColor = 0x00000000, rounded = false),
        ),
    )
}
