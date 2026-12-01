package com.novacamera.s24.core.imaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class TileNoiseMultiTest {
    private val n = 288

    private fun gray(v: Int) = Px.argb(v.coerceIn(0, 255), v.coerceIn(0, 255), v.coerceIn(0, 255))

    private fun whiteNoise(sigma: Float, seed: Long = 1): IntArray {
        val r = Random(seed)
        return IntArray(n * n) { gray((120 + r.nextGaussian() * sigma).toInt()) }
    }

    /** Ruído com a mesma variância, mas manchado (média 4×4): o que a fusão deixa. */
    private fun blotchyNoise(sigma: Float, seed: Long = 2): IntArray {
        val r = Random(seed)
        val raw = DoubleArray(n * n) { r.nextGaussian() }
        val out = IntArray(n * n)
        val k = 4
        for (y in 0 until n) for (x in 0 until n) {
            var s = 0.0; var c = 0
            for (dy in 0 until k) for (dx in 0 until k) { val yy = y + dy; val xx = x + dx; if (yy < n && xx < n) { s += raw[yy * n + xx]; c++ } }
            out[y * n + x] = gray((120 + (s / c) * k * sigma).toInt())
        }
        return out
    }

    @Test fun ruidoBrancoContinuaMedidoComoAntes() {
        val img = whiteNoise(4f)
        val fine = TileNoise.sigma(img, n, n); val multi = TileNoise.sigmaMulti(img, n, n)
        assertEquals(fine, multi, fine * 0.35f)
        assertTrue(multi >= fine)
    }

    @Test fun graoManchadoEMaiorNaMedidaEmDuasEscalas() {
        val img = blotchyNoise(1f)
        val fine = TileNoise.sigma(img, n, n); val multi = TileNoise.sigmaMulti(img, n, n)
        assertTrue("multi=$multi fine=$fine", multi > fine * 1.3f)
    }

    @Test fun blocoPlanoContinuaLimpo() {
        val img = IntArray(n * n) { gray(40) }
        assertTrue(TileNoise.clean(img, n, n))
    }

    @Test fun blocosPretosNaoPuxamAMedidaParaBaixo() {
        // 5 blocos escuros (σ 0,3) e 4 claros (σ 1,5): a mediana de todos dava 0,3 e a foto era chamada de "limpa".
        val sig = floatArrayOf(1.5f, 1.5f, 1.5f, 1.5f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f)
        val mean = floatArrayOf(110f, 110f, 95f, 90f, 6f, 6f, 5f, 4f, 6f)
        assertEquals(0.3f, AiQuality.median(sig), 0.01f)
        assertEquals(1.5f, AiQuality.aggregate(sig, mean), 0.01f)
    }

    @Test fun tudoEscuroUsaAMedianaDeTodos() {
        val sig = floatArrayOf(0.3f, 0.4f, 0.3f)
        assertEquals(0.3f, AiQuality.aggregate(sig, floatArrayOf(5f, 6f, 4f)), 0.01f)
    }
}
