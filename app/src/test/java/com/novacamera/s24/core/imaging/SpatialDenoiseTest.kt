package com.novacamera.s24.core.imaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class SpatialDenoiseTest {
    private val w = 96; private val h = 96
    private fun g(v: Int) = Px.argb(v.coerceIn(0, 255), v.coerceIn(0, 255), v.coerceIn(0, 255))
    private fun lum(p: Int) = (Px.r(p) * 77 + Px.g(p) * 150 + Px.b(p) * 29) shr 8
    private fun std(a: IntArray, x0: Int, x1: Int, y0: Int, y1: Int): Double {
        var s = 0.0; var s2 = 0.0; var n = 0
        for (y in y0 until y1) for (x in x0 until x1) { val v = lum(a[y * w + x]).toDouble(); s += v; s2 += v * v; n++ }
        val m = s / n; return Math.sqrt(s2 / n - m * m)
    }

    @Test fun planoComGraoFicaMaisLiso() {
        val r = Random(3)
        val px = IntArray(w * h) { g((120 + r.nextGaussian() * 4).toInt()) }
        val before = std(px, 10, 86, 10, 86)
        val changed = SpatialDenoise.applyBand(px, w, h, 3f)
        assertTrue(changed > 0)
        assertTrue("antes=$before depois=${std(px, 10, 86, 10, 86)}", std(px, 10, 86, 10, 86) < before * 0.8)
    }

    @Test fun bordaForteContinuaNitida() {
        val r = Random(4)
        val px = IntArray(w * h) { i -> g((if ((i % w) < w / 2) 40 else 200) + (r.nextGaussian() * 3).toInt()) }
        SpatialDenoise.applyBand(px, w, h, 3f)
        val left = lum(px[50 * w + w / 2 - 3]); val right = lum(px[50 * w + w / 2 + 3])
        assertTrue("esq=$left dir=$right", right - left > 140)
    }

    @Test fun fotoLimpaNaoEMexida() {
        val px = IntArray(w * h) { g(90) }
        assertEquals(0, SpatialDenoise.applyBand(px, w, h, 0.5f))
    }

    @Test fun corNaoMuda() {
        val r = Random(5)
        val px = IntArray(w * h) { Px.argb((150 + r.nextGaussian() * 4).toInt().coerceIn(0, 255), 100, 60) }
        val before = px.map { Px.g(it) }.toIntArray()
        SpatialDenoise.applyBand(px, w, h, 3f)
        // G e B só variam pelo mesmo delta de brilho aplicado: a diferença R−G continua ~ a do original dentro do passo
        val avgG = px.map { Px.g(it) }.average()
        assertTrue(Math.abs(avgG - before.average()) < 3.0)
    }
}
