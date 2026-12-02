package com.novacamera.s24.core.imaging

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Ruído de um bloco antes da IA: mediana do laplaciano da luminância, convertida em σ (8 bits) supondo
 * ruído gaussiano. Contorno e textura só aumentam a estimativa, então um bloco detalhado nunca é
 * pulado por engano; só céu, parede e fundo já limpos deixam de passar pela rede.
 */
object TileNoise {
    /** Abaixo disto o bloco já está limpo para a rede (que mistura 75%): pular não muda a foto. */
    const val CLEAN_SIGMA = 1.2f
    private val SCALE = 1f / (0.6745f * sqrt(20f))

    fun sigma(argb: IntArray, w: Int, h: Int, step: Int = 2): Float {
        if (w < 3 || h < 3) return Float.MAX_VALUE
        val hist = IntArray(1021 * 3)
        var n = 0
        fun luma(p: Int) = ((p shr 16 and 255) * 77 + (p shr 8 and 255) * 150 + (p and 255) * 29) shr 8
        for (y in 1 until h - 1 step step) for (x in 1 until w - 1 step step) {
            val i = y * w + x
            val l = 4 * luma(argb[i]) - luma(argb[i - 1]) - luma(argb[i + 1]) - luma(argb[i - w]) - luma(argb[i + w])
            hist[abs(l).coerceAtMost(hist.size - 1)]++; n++
        }
        var seen = 0
        for (v in hist.indices) { seen += hist[v]; if (seen * 2 >= n) return v * SCALE }
        return Float.MAX_VALUE
    }

    /** Luminância (0..255) do bloco. */
    private fun lumaOf(argb: IntArray) = IntArray(argb.size) { val p = argb[it]; ((p shr 16 and 255) * 77 + (p shr 8 and 255) * 150 + (p and 255) * 29) shr 8 }

    /** Média 2×2 (filtro de área). */
    private fun halve(l: IntArray, w: Int, h: Int): IntArray {
        val hw = w / 2; val hh = h / 2
        return IntArray(hw * hh) { i -> val x = i % hw; val y = i / hw; val o = 2 * y * w + 2 * x; (l[o] + l[o + 1] + l[o + w] + l[o + w + 1] + 2) shr 2 }
    }

    private fun sigmaLuma(l: IntArray, w: Int, h: Int, step: Int = 2): Float {
        if (w < 3 || h < 3) return Float.MAX_VALUE
        val hist = IntArray(1021 * 3)
        var n = 0
        for (y in 1 until h - 1 step step) for (x in 1 until w - 1 step step) {
            val i = y * w + x
            val v = 4 * l[i] - l[i - 1] - l[i + 1] - l[i - w] - l[i + w]
            hist[abs(v).coerceAtMost(hist.size - 1)]++; n++
        }
        var seen = 0
        for (v in hist.indices) { seen += hist[v]; if (seen * 2 >= n) return v * SCALE }
        return Float.MAX_VALUE
    }

    /**
     * σ em duas escalas. Ruído branco cai pela metade a cada média 2×2 (então 2·σ₂ ≈ σ₁); o grão manchado da fusão
     * (correlacionado) não cai, e a escala fina sozinha o subestima (Diagnóstico 0.38.2: σ=0,3 numa foto com grão visível).
     * Nunca menor que [sigma].
     */
    fun sigmaMulti(argb: IntArray, w: Int, h: Int): Float {
        if (w < 8 || h < 8) return sigma(argb, w, h)
        val l1 = lumaOf(argb)
        val fine = sigmaLuma(l1, w, h)
        val coarse = sigmaLuma(halve(l1, w, h), w / 2, h / 2)
        return maxOf(fine, if (coarse == Float.MAX_VALUE) fine else 2f * coarse)
    }

    /** Luminância média (0..255) do bloco. */
    fun meanLuma(argb: IntArray): Float {
        if (argb.isEmpty()) return 0f
        var s = 0L
        for (p in argb) s += ((p shr 16 and 255) * 77 + (p shr 8 and 255) * 150 + (p and 255) * 29) shr 8
        return s.toFloat() / argb.size
    }

    fun clean(argb: IntArray, w: Int, h: Int) = sigmaMulti(argb, w, h) < CLEAN_SIGMA
}
