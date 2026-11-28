package com.novacamera.s24.core

/**
 * Cobertura das trocas de modo (vídeo do dono, 28/11: a Samsung mostra a última imagem desfocada e o Nova
 * mostrava a tela PRETA por 0,5–0,7 s ao trocar FOTO→VÍDEO e CINEMA→NOTURNO→PRO). A captura síncrona da prévia
 * pode vir nula ou preta; imagem preta não serve de cobertura (seria o mesmo preto), então cai no leitor por
 * PixelCopy. Cena realmente escura também dá "preto" e não precisa de cobertura.
 */
object CoverFrame {
    /** Luminância média abaixo disso conta como preta (0..1). */
    const val BLACK_LUMA = 0.02f
    /** A cobertura só some depois disto, mesmo que a prévia ainda marque "transmitindo" da sessão antiga. */
    const val MIN_SHOW_MS = 350L

    /** [px] é uma amostra reduzida (ARGB). Vazia = preta. */
    fun isBlack(px: IntArray): Boolean {
        if (px.isEmpty()) return true
        var sum = 0L
        for (c in px) sum += ((c shr 16 and 255) * 77 + (c shr 8 and 255) * 150 + (c and 255) * 29) shr 8
        return sum.toFloat() / px.size / 255f < BLACK_LUMA
    }

    /** A cobertura só pode sair com a prévia nova transmitindo: depois de ver a antiga parar, ou passado [MIN_SHOW_MS]. */
    fun mayHide(streaming: Boolean, sawIdle: Boolean, shownForMs: Long) = streaming && (sawIdle || shownForMs >= MIN_SHOW_MS)
}
