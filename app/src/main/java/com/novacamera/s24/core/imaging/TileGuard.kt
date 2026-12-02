package com.novacamera.s24.core.imaging

import kotlin.math.abs

/**
 * Confere o bloco devolvido pela rede de IA antes de usá-lo. Foto do dono (01/12, Noturno 5× com a IA forçada): blocos
 * pretos e mosaico verde em áreas escuras. Brilho médio muito diferente do original, ou muitos pixels zerados onde havia
 * imagem, = saída inválida; o bloco fica como estava.
 */
object TileGuard {
    private fun lum(p: Int) = (Px.r(p) * 77 + Px.g(p) * 150 + Px.b(p) * 29) shr 8

    /** [src] e [den] têm [size]×[size]; a região útil começa em ([ox], [oy]) e mede [tw]×[th]. */
    fun invalid(src: IntArray, den: IntArray, size: Int, ox: Int, oy: Int, tw: Int, th: Int): Boolean {
        var sSum = 0L; var dSum = 0L; var cnt = 0; var zeros = 0
        for (y in 0 until th step 2) for (x in 0 until tw step 2) {
            val i = (oy + y) * size + (ox + x)
            val ls = lum(src[i]); val ld = lum(den[i])
            sSum += ls; dSum += ld; cnt++
            if (ld < 4 && ls >= 12) zeros++
        }
        if (cnt == 0) return false
        val ms = sSum.toFloat() / cnt; val md = dSum.toFloat() / cnt
        return abs(md - ms) > maxOf(8f, 0.25f * ms) || zeros > cnt * 0.2f
    }
}
