package com.novacamera.s24.core.imaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiQualityTest {
    @Test fun automaticoPulaFotoMedidaComoLimpa() {
        assertEquals(0f, AiQuality.strengthFor(0.3f), 0f)
    }

    @Test fun pedidoManualRodaMesmoComFotoMedidaComoLimpa() {
        assertEquals(AiQuality.MANUAL_MIN_STRENGTH, AiQuality.strengthFor(0.3f, manual = true), 0f)
        assertEquals(0.9f, AiQuality.strengthFor(8f, manual = true), 0f) // ruído alto: a força maior vale
    }

    @Test fun pedidoManualAceitaSemQuedaDoEstimadorMasNaoSeApagarBordas() {
        val before = AiQuality.Stats(noise = 1.0f, edges = 100f)
        assertFalse(AiQuality.accept(before, AiQuality.Stats(1.0f, 100f)))
        assertTrue(AiQuality.accept(before, AiQuality.Stats(1.0f, 100f), requireNoiseDrop = false))
        assertFalse(AiQuality.accept(before, AiQuality.Stats(0.5f, 80f), requireNoiseDrop = false)) // apagou detalhe
    }
}
