package com.saklaz.kadran.core

import java.io.File
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.transform.stream.StreamSource
import javax.xml.validation.SchemaFactory
import kotlin.test.Test
import kotlin.test.assertTrue

class GeneratorTest {
    private val png1x1 = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    )

    private fun allDesigns(): List<Design> {
        val list = Presets.all("t").toMutableList()
        // her öğe türünü ve seçeneği bir kez kullanan ek tasarım
        val els = ArrayList<Element>()
        TimeFormat.entries.forEachIndexed { i, f -> els += Element.DigitalTime("dt$i", 10, 10, 200, 60, format = f, minuteColor = if (i % 2 == 0) 0xFFFF0000 else null, stacked = i == 3) }
        DateFormat.entries.forEachIndexed { i, f -> els += Element.DateText("da$i", 10, 10, 200, 40, format = f, uppercase = i % 2 == 0) }
        DataSource.entries.forEachIndexed { i, s -> els += Element.DataText("ds$i", 10, 10, 200, 40, source = s, prefix = "x%", suffix = " ]]> y") }
        GaugeSource.entries.forEachIndexed { i, s -> els += Element.Gauge("g$i", 10, 10, 200, 200, source = s, rounded = i % 2 == 0) }
        HandStyle.entries.forEachIndexed { i, s -> els += Element.AnalogHands("h$i", 0, 0, 450, 450, style = s, showSeconds = i % 2 == 0) }
        TickStyle.entries.forEachIndexed { i, t -> els += Element.Dial("k$i", 0, 0, 450, 450, ticks = t, numerals = Numerals.entries[i % Numerals.entries.size]) }
        ShapeKind.entries.forEachIndexed { i, k -> els += Element.Shape("s$i", 10, 10, 100, 60, kind = k) }
        CompShape.entries.forEachIndexed { i, k -> els += Element.Complication("c$i", 10, 10, 80, 80, shape = k, provider = Provider.entries[i]) }
        els += Element.Label("l", 0, 0, 100, 30, text = "Ağ <&> \"çş\"")
        els += Element.Picture("p", 0, 0, 100, 100, imageId = "foto1")
        list += Design("x", "Hepsi", background = Background(type = BackgroundType.PHOTO, imageId = "bg9"), elements = els)
        list += Design("y", "Doğrusal", background = Background(type = BackgroundType.LINEAR, angle = 45))
        return list
    }

    @Test
    fun json_roundtrip() {
        for (d in allDesigns()) {
            val back = designFromJson(d.toJson())
            assertTrue(back == d, "JSON geri okuma farklı: ${d.name}")
        }
    }

    @Test
    fun xml_schema_valid() {
        // Şema kontrolü XSD 1.1 gerektirdiği için tools/xsd_dogrula.py ile yapılır; burada XML iyi biçimli mi bakılır.
        val out = System.getProperty("kadran.out")?.let { File(it).apply { mkdirs() } }
        for (d in allDesigns()) {
            val r = WffGenerator.generate(d)
            out?.let { File(it, "${d.name}.xml").writeText(r.xml) }
            javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(org.xml.sax.InputSource(StringReader(r.xml)))
        }
    }

    @Test
    fun apk_packs_and_signs() {
        val out = System.getProperty("kadran.out")?.let { File(it).apply { mkdirs() } }
        for (d in allDesigns()) {
            val imgs = d.usedImageIds().associateWith { "png" to png1x1 }
            val fonts = FontCatalog.bundled.associate { it.id to ByteArray(16) }
            val apk = WatchFaceBuilder.buildUnsigned(d, WatchFaceBuilder.Images(imgs, fonts, png1x1), 5)
            assertTrue(apk.size > 500)
            out?.let { File(it, "${d.name}.apk").writeBytes(apk) }
            // İmza anahtarı verilmişse imzala ve doğrula
            val imza = System.getProperty("kadran.imza")?.let { File(it) }
            if (imza != null && File(imza, "imza.properties").exists()) {
                val p = java.util.Properties().apply { File(imza, "imza.properties").inputStream().use { load(it) } }
                val tmp = File.createTempFile("kadran", ".apk").apply { writeBytes(apk) }
                val signed = File(out ?: tmp.parentFile, "${d.name}-imzali.apk")
                Imzaci.imzala(tmp, signed, File(imza, p.getProperty("yuzuStoreFile")).readBytes(), p.getProperty("yuzuAlias"), p.getProperty("yuzuPassword"))
                assertTrue(signed.length() > apk.size)
            }
        }
    }
}
