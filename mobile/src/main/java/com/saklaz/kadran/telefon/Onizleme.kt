package com.saklaz.kadran.telefon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import com.saklaz.kadran.core.CANVAS
import com.saklaz.kadran.core.Design
import com.saklaz.kadran.core.Element
import com.saklaz.kadran.core.PreviewRenderer
import com.saklaz.kadran.core.SampleData
import com.saklaz.kadran.core.withFrame
import kotlin.math.abs
import kotlin.math.roundToInt

/** Sadece çizim (liste küçük resimleri). */
@Composable
fun KadranResmi(d: Design, depo: Depo, modifier: Modifier, aod: Boolean = false, ornek: SampleData = SampleData()) {
    Canvas(modifier) {
        drawIntoCanvas { cv ->
            val nc = cv.nativeCanvas
            val s = size.minDimension / CANVAS
            nc.save()
            nc.scale(s, s)
            PreviewRenderer.render(AndroidCanvas(nc, depo::font, depo::bitmap), d, ornek, aod)
            nc.restore()
        }
    }
}

/** Düzenleyicideki önizleme: dokununca seçer, sürükleyince taşır, köşeden çekince boyutlandırır. */
@Composable
fun DuzenlenebilirKadran(
    d: Design,
    depo: Depo,
    secili: String?,
    aod: Boolean,
    ornek: SampleData,
    modifier: Modifier,
    onSec: (String?) -> Unit,
    onSurukleBasla: () -> Unit,
    onOgeDegisti: (Element) -> Unit,
) {
    val tasarim by rememberUpdatedState(d)
    val seciliId by rememberUpdatedState(secili)

    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val s = size.width / CANVAS.toFloat()
                    val x = p.x / s; val y = p.y / s
                    // Üst üste öğelerde tekrar dokununca alttakini seç
                    val altindakiler = tasarim.elements.filter { x >= it.x && x <= it.x + it.w && y >= it.y && y <= it.y + it.h }.reversed()
                    val i = altindakiler.indexOfFirst { it.id == seciliId }
                    val yeni = when {
                        altindakiler.isEmpty() -> null
                        i < 0 -> altindakiler.first()
                        else -> altindakiler[(i + 1) % altindakiler.size]
                    }
                    onSec(yeni?.id)
                }
            }
            .pointerInput(Unit) {
                var hedef: Element? = null
                var boyut = false
                var dx = 0f; var dy = 0f
                detectDragGestures(
                    onDragStart = { p ->
                        val s = size.width / CANVAS.toFloat()
                        val x = p.x / s; val y = p.y / s
                        val sec = tasarim.elements.firstOrNull { it.id == seciliId }
                        val kose = 28f
                        hedef = when {
                            sec != null && abs(x - (sec.x + sec.w)) < kose && abs(y - (sec.y + sec.h)) < kose -> { boyut = true; sec }
                            sec != null && x >= sec.x && x <= sec.x + sec.w && y >= sec.y && y <= sec.y + sec.h -> { boyut = false; sec }
                            else -> {
                                boyut = false
                                PreviewRenderer.hitTest(tasarim, x, y)?.also { onSec(it.id) }
                            }
                        }
                        dx = 0f; dy = 0f
                        if (hedef != null) onSurukleBasla()
                    },
                    onDragEnd = { hedef = null },
                    onDragCancel = { hedef = null },
                    onDrag = { change, miktar ->
                        val h = hedef ?: return@detectDragGestures
                        change.consume()
                        val s = size.width / CANVAS.toFloat()
                        dx += miktar.x / s; dy += miktar.y / s
                        val yeni = if (boyut) {
                            h.withFrame(w = (h.w + dx).roundToInt().coerceIn(8, CANVAS), h = (h.h + dy).roundToInt().coerceIn(8, CANVAS))
                        } else {
                            h.withFrame(x = (h.x + dx).roundToInt().coerceIn(-h.w / 2, CANVAS - h.w / 2),
                                y = (h.y + dy).roundToInt().coerceIn(-h.h / 2, CANVAS - h.h / 2))
                        }
                        onOgeDegisti(yeni)
                    },
                )
            },
    ) {
        drawIntoCanvas { cv ->
            val nc = cv.nativeCanvas
            val s = size.minDimension / CANVAS
            nc.save()
            nc.scale(s, s)
            val ac = AndroidCanvas(nc, depo::font, depo::bitmap)
            PreviewRenderer.render(ac, d, ornek, aod, hints = true)
            d.elements.firstOrNull { it.id == secili }?.let { e ->
                ac.selection(e.x.toFloat(), e.y.toFloat(), e.w.toFloat(), e.h.toFloat(), s)
            }
            nc.restore()
        }
    }
}
