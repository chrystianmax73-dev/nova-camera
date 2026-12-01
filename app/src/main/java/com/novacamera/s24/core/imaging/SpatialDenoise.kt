package com.novacamera.s24.core.imaging

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Limpeza clássica de luminância (sem IA, sem GPU, sem depender de calor): média ponderada em 13 pontos com peso pela
 * diferença de brilho (bilateral). Plano com grão vira plano; contorno, letra e pelo ficam (diferença grande = peso ~0).
 * A variação de brilho é aplicada igual em R, G e B: a cor não muda.
 *
 * Medido (foto do dono, Noturno 5×, parede, 01/12): grão de luminância (HF) 3,76 → 2,45 (−35%), energia de bordas na manta 95%.
 * Não remove manchas escuras maiores que ~2 px: essas só a rede de IA trata.
 */
object SpatialDenoise {
    /** σ do ruído abaixo disto: nada a limpar. */
    const val MIN_SIGMA = 1.5f
    const val SIGMA_SCALE = 1.5f
    const val RANGE_K = 2.2f
    const val STRENGTH = 0.85f

    private val DX = intArrayOf(0, 1, -1, 0, 0, 1, 1, -1, -1, 2, -2, 0, 0)
    private val DY = intArrayOf(0, 0, 0, 1, -1, 1, -1, 1, -1, 0, 0, 2, -2)
    private val SW = floatArrayOf(1f, .8f, .8f, .8f, .8f, .65f, .65f, .65f, .65f, .5f, .5f, .5f, .5f)

    private fun luma(p: Int) = (Px.r(p) * 77 + Px.g(p) * 150 + Px.b(p) * 29) shr 8

    /** Tabela de peso pela diferença absoluta de brilho (0..255). */
    fun rangeTable(sigma: Float): FloatArray {
        val s = (RANGE_K * sigma * SIGMA_SCALE).coerceAtLeast(0.5f)
        return FloatArray(256) { d -> exp(-(d * d) / (2f * s * s)) }
    }

    /**
     * Limpa as linhas [validTop, validBottom) de [px] (w×h); as demais são vizinhança. Devolve quantos pixels mudaram.
     */
    fun applyBand(px: IntArray, w: Int, h: Int, sigma: Float, validTop: Int = 0, validBottom: Int = h): Int {
        if (sigma < MIN_SIGMA || w < 5 || h < 5) return 0
        val table = rangeTable(sigma)
        val y = IntArray(w * h) { luma(px[it]) }
        val out = px.copyOf()
        var changed = 0
        for (r in maxOf(2, validTop) until minOf(h - 2, validBottom)) for (x in 2 until w - 2) {
            val i = r * w + x
            val c = y[i]
            var num = 0f; var den = 0f
            for (t in 0 until 13) {
                val v = y[i + DY[t] * w + DX[t]]
                val wt = SW[t] * table[abs(v - c)]
                num += wt * v; den += wt
            }
            val target = c + (num / den - c) * STRENGTH
            val delta = (target - c).roundToInt()
            if (delta == 0) continue
            val p = px[i]
            out[i] = Px.argb((Px.r(p) + delta).coerceIn(0, 255), (Px.g(p) + delta).coerceIn(0, 255), (Px.b(p) + delta).coerceIn(0, 255))
            changed++
        }
        System.arraycopy(out, 0, px, 0, px.size)
        return changed
    }
}
