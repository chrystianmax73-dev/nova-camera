package com.novacamera.s24.core

/**
 * Noturno detalhado (teste, 0.37.0). Medido na foto da mesa (5×, 29/11): o ruído do Noturno já é baixo (alta
 * frequência da parede 0,003 contra 0,015 da Samsung em 1500 px), o que falta é textura, e o suspeito é a redução de
 * ruído do próprio ISP da Samsung em cada JPEG da rajada, que a fusão não recupera. Com a opção ligada, o Noturno
 * na tele pede ao ISP [NOISE_REDUCTION_MODE_MINIMAL] nos quadros da rajada (quando a câmera oferece) e junta
 * [EXTRA_FRAMES] quadros a mais (a fusão e a IA limpam o ruído que o ISP deixou de tirar). Desligado: igual à 0.36.9.
 */
object NightDetail {
    const val EXTRA_FRAMES = 4

    /**
     * Ruído por quadro medido na 0.37.1 (foto da mesa, 5×): 0,0034 com a NR normal do ISP e ~0,0050 com a mínima (+45%),
     * mesmo com 12 quadros contra 8 (a fusão reduz só ~22% mais). O sigma estimado pela fusão ficou praticamente igual nas
     * duas capturas (2,2 e 3,0 níveis), então não acompanhou o ruído extra e sobrou grão. Multiplica o sigma da fusão.
     */
    const val SIGMA_SCALE = 1.4f

    fun sigmaScale(enabled: Boolean, equivalentZoom: Float): Float =
        if (enabled && equivalentZoom >= NightLensPolicy.MIN_ZOOM) SIGMA_SCALE else 1f

    fun frames(base: Int, enabled: Boolean, equivalentZoom: Float): Int =
        if (enabled && base > 1 && equivalentZoom >= NightLensPolicy.MIN_ZOOM) base + EXTRA_FRAMES else base

    /** NOISE_REDUCTION_MODE_MINIMAL (3) se a câmera anuncia; senão null (nada muda). */
    fun reductionMode(enabled: Boolean, available: List<Int>?): Int? = if (enabled && available?.contains(MINIMAL) == true) MINIMAL else null

    const val MINIMAL = 3
}
