package com.novacamera.s24.core.imaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromaAnchorTest {
    private fun wall(r: Int, g: Int, b: Int, n: Int = 400) = IntArray(n) { Px.argb(r, g, b) }

    @Test fun madeiraRosadaVoltaParaACorDoQuadroDeReferencia() {
        // Medidas da mesa: referência R/G 1,10 e B/G 0,90; resultado 1,23 e 1,06 (g = 100).
        val ref = ChromaAnchor.stats(wall(110, 100, 90))!!
        val out = wall(123, 100, 106)
        val g = ChromaAnchor.gains(ref, ChromaAnchor.stats(out)!!)
        ChromaAnchor.applyTile(out, g)
        val s = ChromaAnchor.stats(out)!!
        assertEquals(1.10f, s.rg, 0.03f); assertEquals(0.90f, s.bg, 0.04f)
    }

    @Test fun corIgualNaoMexe() {
        val ref = ChromaAnchor.stats(wall(110, 100, 90))!!
        val g = ChromaAnchor.gains(ref, ref)
        assertEquals(1f, g[0], 0f); assertEquals(1f, g[1], 0f)
        val px = wall(110, 100, 90); ChromaAnchor.applyTile(px, g)
        assertEquals(Px.argb(110, 100, 90), px[0])
    }

    @Test fun correcaoELimitada() {
        val ref = ChromaAnchor.stats(wall(150, 100, 60))!!
        val g = ChromaAnchor.gains(ref, ChromaAnchor.stats(wall(100, 100, 100))!!)
        assertEquals(ChromaAnchor.MAX_GAIN, g[0], 0.001f); assertEquals(ChromaAnchor.MIN_GAIN, g[1], 0.001f)
    }

    @Test fun altasLucesFicamBrancas() {
        val px = intArrayOf(Px.argb(250, 250, 250)); ChromaAnchor.applyTile(px, floatArrayOf(0.85f, 0.85f))
        assertEquals(Px.argb(250, 250, 250), px[0])
    }

    @Test fun luminanciaPreservada() {
        val px = wall(123, 100, 106, 1); ChromaAnchor.applyTile(px, floatArrayOf(0.89f, 0.85f))
        fun y(c: Int) = 0.2126f * Px.r(c) + 0.7152f * Px.g(c) + 0.0722f * Px.b(c)
        assertTrue(Math.abs(y(px[0]) - y(Px.argb(123, 100, 106))) < 1.5f)
    }

    @Test fun poucosPixelsDeMeioTomNaoMedem() {
        assertNull(ChromaAnchor.stats(IntArray(400) { Px.argb(3, 3, 3) }))
        assertEquals(1.10f, ChromaAnchor.Stats.decode("1.1000,0.9000")!!.rg, 0.001f)
        assertNull(ChromaAnchor.Stats.decode("lixo"))
    }
}
