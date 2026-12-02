package com.novacamera.s24.core.imaging

import kotlin.math.abs

/**
 * Trava de cor do Noturno. A foto da mesa (5×, ISO 2056) saía com a madeira rosada (R/G 1,23 e B/G 1,06) enquanto o
 * quadro de referência da mesma captura tinha R/G 1,10 e B/G 0,90 e a Samsung 1,12 e 0,82: o tom do Noturno não muda a
 * cor (medido: 1,10/0,90 antes e 1,11/0,89 depois), então o desvio nasce na fusão ou na limpeza de ruído. Mede a cor
 * (R/G e B/G nos meios-tons) do quadro de referência e do resultado, e corrige só a diferença, limitada. A cor da luz
 * da cena continua a que a câmera escolheu; nada de balanço de branco novo.
 */
object ChromaAnchor {
    class Stats(val rg: Float, val bg: Float) {
        fun encode() = "%.4f,%.4f".format(java.util.Locale.US, rg, bg)
        companion object {
            fun decode(s: String?): Stats? {
                val p = s?.split(',') ?: return null
                if (p.size != 2) return null
                val a = p[0].toFloatOrNull() ?: return null; val b = p[1].toFloatOrNull() ?: return null
                return if (a > 0.2f && b > 0.2f) Stats(a, b) else null
            }
        }
    }

    const val MAX_GAIN = 1.15f
    const val MIN_GAIN = 0.85f
    /** Diferença menor que 3% não é corrigida (ruído de medida). */
    private const val DEADBAND = 0.03f
    private const val Y_LOW = 0.10f
    private const val Y_HIGH = 0.80f
    private const val MIN_SHARE = 0.05f

    /** R/G e B/G pelos totais dos pixels de meio-tom (luma 0,10–0,80); null se houver poucos. */
    fun stats(px: IntArray): Stats? {
        var r = 0.0; var g = 0.0; var b = 0.0; var n = 0
        for (c in px) {
            val pr = Px.r(c); val pg = Px.g(c); val pb = Px.b(c)
            val y = (0.2126f * pr + 0.7152f * pg + 0.0722f * pb) / 255f
            if (y < Y_LOW || y > Y_HIGH) continue
            r += pr; g += pg; b += pb; n++
        }
        if (n < px.size * MIN_SHARE || g <= 0.0) return null
        return Stats((r / g).toFloat(), (b / g).toFloat())
    }

    /** Ganhos (vermelho, azul) que levam [out] à cor de [ref]; 1 dentro da faixa morta. */
    fun gains(ref: Stats, out: Stats): FloatArray {
        fun one(want: Float, have: Float): Float {
            val g = (want / have).coerceIn(MIN_GAIN, MAX_GAIN)
            return if (abs(g - 1f) < DEADBAND) 1f else g
        }
        return floatArrayOf(one(ref.rg, out.rg), one(ref.bg, out.bg))
    }

    /** Aplica os ganhos preservando a luminância; some nas altas luzes (branco não ganha cor). */
    fun applyTile(px: IntArray, gains: FloatArray) {
        val gr = gains[0]; val gb = gains[1]
        if (gr == 1f && gb == 1f) return
        for (i in px.indices) {
            val c = px[i]
            val r = Px.r(c).toFloat(); val g = Px.g(c).toFloat(); val b = Px.b(c).toFloat()
            val y = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            val w = 1f - ((y - 0.70f) / 0.22f).coerceIn(0f, 1f)
            if (w <= 0f) continue
            val nr = r * (1f + (gr - 1f) * w); val nb = b * (1f + (gb - 1f) * w)
            val ny = (0.2126f * nr + 0.7152f * g + 0.0722f * nb)
            val k = if (ny > 1f) (0.2126f * r + 0.7152f * g + 0.0722f * b) / ny else 1f
            px[i] = Px.argb((nr * k + 0.5f).toInt(), (g * k + 0.5f).toInt(), (nb * k + 0.5f).toInt())
        }
    }
}
