package com.saklaz.kadran.core

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Yalnız kaynaklardan oluşan (kodsuz) Watch Face Format APK'sı paketler.
 * İkili AndroidManifest.xml, res/xml/watch_face_info.xml, resources.arsc ve hizalanmış zip yazar.
 * Çıktı imzasızdır; imzayı telefon tarafı apksig ile atar.
 * (Kadran için yazdığımız Python paketleyicinin Kotlin karşılığı; aapt2 gerektirmez.)
 */
object ApkPacker {

    class Input(
        val packageName: String,
        val versionCode: Int,
        val versionName: String,
        val wffVersion: Int = 4,
        val minSdk: Int = 36,
        val targetSdk: Int = 36,
        val watchfaceXml: ByteArray,
        val strings: Map<String, String>,
        /** kaynak adı -> (uzantı, içerik), ör. "preview" -> ("png", bytes). "preview" zorunlu. */
        val drawables: Map<String, Pair<String, ByteArray>>,
        /** kaynak adı -> ttf içeriği */
        val fonts: Map<String, ByteArray> = emptyMap(),
        /** Manifest'e eklenecek özellikler (Watch Face Push'ta metadata olarak okunabilir). */
        val properties: Map<String, String> = emptyMap(),
    )

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    private val ATTR_IDS = mapOf(
        "label" to 0x01010001, "icon" to 0x01010002, "name" to 0x01010003, "hasCode" to 0x0101000c,
        "value" to 0x01010024, "minSdkVersion" to 0x0101020c, "versionCode" to 0x0101021b,
        "versionName" to 0x0101021c, "targetSdkVersion" to 0x01010270, "required" to 0x0101028e,
    )
    private const val T_REF = 0x01
    private const val T_STRING = 0x03
    private const val T_INT_DEC = 0x10
    private const val T_BOOL = 0x12

    // ---- küçük ikili yazma yardımcıları ----
    private class Buf {
        val out = ByteArrayOutputStream()
        fun u8(v: Int) = apply { out.write(v and 0xff) }
        fun u16(v: Int) = apply { out.write(v and 0xff); out.write((v shr 8) and 0xff) }
        fun u32(v: Long) = apply { for (i in 0 until 4) out.write(((v shr (8 * i)) and 0xff).toInt()) }
        fun u32(v: Int) = u32(v.toLong() and 0xffffffffL)
        fun bytes(b: ByteArray) = apply { out.write(b) }
        fun size() = out.size()
        fun toByteArray(): ByteArray = out.toByteArray()
    }

    private fun pad4(b: ByteArray): ByteArray {
        val p = (4 - b.size % 4) % 4
        return if (p == 0) b else b + ByteArray(p)
    }

    /** UTF-16 dize havuzu parçası */
    private fun stringPool(strings: List<String>): ByteArray {
        val offs = ArrayList<Int>()
        val data = Buf()
        for (s in strings) {
            offs.add(data.size())
            val u = s.toByteArray(Charsets.UTF_16LE)
            val n = u.size / 2
            if (n > 0x7fff) { data.u16(0x8000 or (n shr 16)); data.u16(n and 0xffff) } else data.u16(n)
            data.bytes(u); data.u16(0)
        }
        val d = pad4(data.toByteArray())
        val hdr = 28
        val stringsStart = hdr + 4 * strings.size
        val body = Buf().apply { offs.forEach { u32(it) }; bytes(d) }.toByteArray()
        return Buf().u16(0x0001).u16(hdr).u32(hdr + body.size).u32(strings.size).u32(0).u32(0).u32(stringsStart).u32(0)
            .bytes(body).toByteArray()
    }

    private class Entry(val key: String, val value: String)
    private class ResTable(val pkg: String) {
        val types = ArrayList<Pair<String, List<Entry>>>()
        val ids = HashMap<String, Int>()
        fun addType(name: String, entries: List<Entry>) {
            if (entries.isEmpty()) return
            val tid = types.size + 1
            types.add(name to entries)
            entries.forEachIndexed { i, e -> ids["@$name/${e.key}"] = (0x7f shl 24) or (tid shl 16) or i }
        }
    }

    /** XML düğümü: (etiket, [(ns, ad, değer)], çocuklar). Değer String, Int veya Boolean. */
    private class Node(val tag: String, val attrs: List<Triple<String?, String, Any>>, val kids: List<Node> = emptyList())

    private fun axml(root: Node, res: ResTable): ByteArray {
        val idAttrs = ArrayList<String>()
        val other = ArrayList<String>()
        fun walk(n: Node) {
            for ((ns, name, _) in n.attrs) {
                if (ns == ANDROID_NS) { if (name !in idAttrs) idAttrs.add(name) } else if (name !in other) other.add(name)
            }
            if (n.tag !in other) other.add(n.tag)
            n.kids.forEach { walk(it) }
        }
        walk(root)
        idAttrs.sortBy { ATTR_IDS.getValue(it) }
        val usesNs = idAttrs.isNotEmpty()
        val strings = ArrayList<String>(idAttrs)
        fun si(s: String): Int { val i = strings.indexOf(s); if (i >= 0) return i; strings.add(s); return strings.size - 1 }
        other.forEach { si(it) }
        if (usesNs) { si("android"); si(ANDROID_NS) }

        val chunks = ArrayList<ByteArray>()
        fun elem(n: Node) {
            class Enc(val sortKey: Triple<Int, Int, String>, val bytes: ByteArray)
            val enc = ArrayList<Enc>()
            for ((ns, name, v) in n.attrs) {
                var type: Int; var data: Long; var raw: Int = -1
                when {
                    v is Boolean -> { type = T_BOOL; data = if (v) 0xffffffffL else 0 }
                    v is Int -> { type = T_INT_DEC; data = v.toLong() and 0xffffffffL }
                    v is String && v.startsWith("@") -> { type = T_REF; data = res.ids.getValue(v).toLong() and 0xffffffffL }
                    v is String && ns != null && (v == "true" || v == "false") -> { type = T_BOOL; data = if (v == "true") 0xffffffffL else 0 }
                    v is String && ns != null && v.isNotEmpty() && v.all { it.isDigit() } -> { type = T_INT_DEC; data = v.toLong() }
                    else -> { type = T_STRING; val i = si(v.toString()); data = i.toLong(); raw = i }
                }
                val nsi = if (ns != null) si(ns) else -1
                val b = Buf().u32(nsi).u32(si(name)).u32(raw).u16(8).u8(0).u8(type).u32(data).toByteArray()
                enc.add(Enc(Triple(if (ns != null) 0 else 1, ATTR_IDS[name] ?: 0, name), b))
            }
            enc.sortWith(compareBy({ it.sortKey.first }, { it.sortKey.second }, { it.sortKey.third }))
            val body = Buf().u32(-1).u32(si(n.tag)).u16(20).u16(20).u16(enc.size).u16(0).u16(0).u16(0)
                .apply { enc.forEach { bytes(it.bytes) } }.toByteArray()
            chunks.add(Buf().u16(0x0102).u16(16).u32(16 + body.size).u32(1).u32(-1).bytes(body).toByteArray())
            n.kids.forEach { elem(it) }
            val endBody = Buf().u32(-1).u32(si(n.tag)).toByteArray()
            chunks.add(Buf().u16(0x0103).u16(16).u32(16 + endBody.size).u32(1).u32(-1).bytes(endBody).toByteArray())
        }
        // ilk tur bütün dizeleri kaydeder
        elem(root); chunks.clear()
        val poolSize = strings.size
        val pool = stringPool(strings)
        val resmap = if (idAttrs.isNotEmpty()) {
            val ids = Buf().apply { idAttrs.forEach { u32(ATTR_IDS.getValue(it)) } }.toByteArray()
            Buf().u16(0x0180).u16(8).u32(8 + ids.size).bytes(ids).toByteArray()
        } else ByteArray(0)
        val out = ArrayList<ByteArray>()
        val nsb = if (usesNs) Buf().u32(si("android")).u32(si(ANDROID_NS)).toByteArray() else ByteArray(0)
        if (usesNs) out.add(Buf().u16(0x0100).u16(16).u32(24).u32(1).u32(-1).bytes(nsb).toByteArray())
        elem(root)
        out.addAll(chunks)
        if (usesNs) out.add(Buf().u16(0x0101).u16(16).u32(24).u32(1).u32(-1).bytes(nsb).toByteArray())
        check(strings.size == poolSize) { "string pool changed: " + strings.drop(poolSize) }
        val body = Buf().bytes(pool).bytes(resmap).apply { out.forEach { bytes(it) } }.toByteArray()
        return Buf().u16(0x0003).u16(8).u32(8 + body.size).bytes(body).toByteArray()
    }

    private fun arsc(res: ResTable, gstrings: List<String>): ByteArray {
        val gpool = stringPool(gstrings)
        val typeNames = res.types.map { it.first }
        val keys = ArrayList<String>()
        res.types.forEach { (_, ents) -> ents.forEach { if (it.key !in keys) keys.add(it.key) } }
        val tpool = stringPool(typeNames); val kpool = stringPool(keys)
        val pkgHdr = 288
        val tchunks = Buf()
        res.types.forEachIndexed { idx, (_, ents) ->
            val tid = idx + 1
            val n = ents.size
            tchunks.u16(0x0202).u16(16).u32(16 + 4 * n).u8(tid).u8(0).u16(1).u32(n).bytes(ByteArray(4 * n))
            val config = Buf().u32(64).bytes(ByteArray(60)).toByteArray()
            val hsize = 20 + config.size
            val offs = ArrayList<Int>()
            val edata = Buf()
            for (e in ents) {
                offs.add(edata.size())
                edata.u16(8).u16(0).u32(keys.indexOf(e.key))
                edata.u16(8).u8(0).u8(T_STRING).u32(gstrings.indexOf(e.value))
            }
            val entriesStart = hsize + 4 * n
            val tbody = Buf().apply { offs.forEach { u32(it) } }.bytes(edata.toByteArray()).toByteArray()
            tchunks.u16(0x0201).u16(hsize).u32(hsize + tbody.size).u8(tid).u8(0).u16(0).u32(n).u32(entriesStart)
                .bytes(config).bytes(tbody)
        }
        val nameBytes = res.pkg.toByteArray(Charsets.UTF_16LE).copyOf(256)
        val typeOff = pkgHdr; val keyOff = pkgHdr + tpool.size
        val pkgBody = Buf().bytes(tpool).bytes(kpool).bytes(tchunks.toByteArray()).toByteArray()
        val pkg = Buf().u16(0x0200).u16(pkgHdr).u32(pkgHdr + pkgBody.size).u32(0x7f).bytes(nameBytes)
            .u32(typeOff).u32(typeNames.size).u32(keyOff).u32(keys.size).u32(0)
        check(pkg.size() == pkgHdr)
        pkg.bytes(pkgBody)
        val body = Buf().bytes(gpool).bytes(pkg.toByteArray()).toByteArray()
        return Buf().u16(0x0002).u16(12).u32(12 + body.size).u32(1).bytes(body).toByteArray()
    }

    fun pack(inp: Input): ByteArray {
        require(inp.drawables.containsKey("preview")) { "preview resmi gerekli" }
        val res = ResTable(inp.packageName)
        val gstrings = ArrayList<String>()
        fun g(s: String): String { if (s !in gstrings) gstrings.add(s); return s }
        val drawables = inp.drawables.toSortedMap()
        val fonts = inp.fonts.toSortedMap()
        res.addType("drawable", drawables.map { (k, v) -> Entry(k, g("res/drawable/$k.${v.first}")) })
        res.addType("font", fonts.map { (k, _) -> Entry(k, g("res/font/$k.ttf")) })
        res.addType("raw", listOf(Entry("watchface", g("res/raw/watchface.xml"))))
        res.addType("string", inp.strings.toSortedMap().map { (k, v) -> Entry(k, g(v)) })
        res.addType("xml", listOf(Entry("watch_face_info", g("res/xml/watch_face_info.xml"))))

        val A = ANDROID_NS
        val appKids = ArrayList<Node>()
        appKids.add(Node("meta-data", listOf(Triple(A, "name", "com.google.android.wearable.standalone"), Triple(A, "value", "true"))))
        appKids.add(Node("property", listOf(Triple(A, "name", "com.google.wear.watchface.format.version"), Triple(A, "value", inp.wffVersion.toString()))))
        appKids.add(Node("property", listOf(Triple(A, "name", "com.google.wear.watchface.format.publisher"), Triple(A, "value", "Saklaz-Kadran-1.0"))))
        inp.properties.forEach { (k, v) -> appKids.add(Node("property", listOf(Triple(A, "name", k), Triple(A, "value", v)))) }
        val manifest = Node("manifest", listOf(Triple(null, "package", inp.packageName), Triple(A, "versionCode", inp.versionCode), Triple(A, "versionName", inp.versionName)), listOf(
            Node("uses-sdk", listOf(Triple(A, "minSdkVersion", inp.minSdk), Triple(A, "targetSdkVersion", inp.targetSdk))),
            Node("uses-feature", listOf(Triple(A, "name", "android.hardware.type.watch"))),
            Node("application", listOf(Triple(A, "label", "@string/watch_face_name"), Triple(A, "hasCode", false)), appKids),
        ))
        val info = Node("WatchFaceInfo", emptyList(), listOf(
            Node("Preview", listOf(Triple(null, "value", "@drawable/preview"))),
            Node("Category", listOf(Triple(null, "value", "CATEGORY_EMPTY"))),
            Node("AvailableInRetail", listOf(Triple(null, "value", "false"))),
            Node("MultipleInstancesAllowed", listOf(Triple(null, "value", "false"))),
            Node("Editable", listOf(Triple(null, "value", "true"))),
        ))
        val files = ArrayList<Triple<String, ByteArray, Boolean>>()
        files.add(Triple("AndroidManifest.xml", axml(manifest, res), false))
        files.add(Triple("resources.arsc", arsc(res, gstrings), true))
        files.add(Triple("res/xml/watch_face_info.xml", axml(info, res), false))
        files.add(Triple("res/raw/watchface.xml", inp.watchfaceXml, false))
        drawables.forEach { (k, v) -> files.add(Triple("res/drawable/$k.${v.first}", v.second, true)) }
        fonts.forEach { (k, v) -> files.add(Triple("res/font/$k.ttf", v, false)) }
        return writeZip(files)
    }

    /** Zip yazar. Sıkıştırılmamış girdiler 4 bayta hizalanır (zipalign gibi). */
    fun writeZip(files: List<Triple<String, ByteArray, Boolean>>): ByteArray {
        val out = ByteArrayOutputStream()
        val central = ByteArrayOutputStream()
        val dosTime = 0 // 00:00:00
        val dosDate = ((2026 - 1980) shl 9) or (12 shl 5) or 19
        var count = 0
        for ((name, data, store) in files) {
            val nameB = name.toByteArray(Charsets.UTF_8)
            val crc = CRC32().apply { update(data) }.value
            val payload: ByteArray
            val method: Int
            if (store) { payload = data; method = 0 } else {
                val d = Deflater(Deflater.BEST_COMPRESSION, true)
                d.setInput(data); d.finish()
                val bo = ByteArrayOutputStream(); val tmp = ByteArray(8192)
                while (!d.finished()) { val n = d.deflate(tmp); bo.write(tmp, 0, n) }
                d.end()
                payload = bo.toByteArray(); method = 8
            }
            val offset = out.size()
            var extra = ByteArray(0)
            if (store) {
                var l = 6
                while ((offset + 30 + nameB.size + l) % 4 != 0) l++
                val bb = ByteBuffer.allocate(l).order(ByteOrder.LITTLE_ENDIAN)
                bb.putShort(0xd935.toShort()); bb.putShort((l - 4).toShort()); bb.putShort(4)
                extra = bb.array()
            }
            val lh = Buf().u32(0x04034b50).u16(20).u16(0x0800).u16(method).u16(dosTime).u16(dosDate)
                .u32(crc).u32(payload.size).u32(data.size).u16(nameB.size).u16(extra.size).bytes(nameB).bytes(extra)
            out.write(lh.toByteArray()); out.write(payload)
            val ch = Buf().u32(0x02014b50).u16(20).u16(20).u16(0x0800).u16(method).u16(dosTime).u16(dosDate)
                .u32(crc).u32(payload.size).u32(data.size).u16(nameB.size).u16(0).u16(0).u16(0).u16(0).u32(0).u32(offset)
                .bytes(nameB)
            central.write(ch.toByteArray())
            count++
        }
        val cdOffset = out.size()
        val cd = central.toByteArray()
        out.write(cd)
        out.write(Buf().u32(0x06054b50).u16(0).u16(0).u16(count).u16(count).u32(cd.size).u32(cdOffset).u16(0).toByteArray())
        return out.toByteArray()
    }
}
