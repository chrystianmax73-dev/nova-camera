package com.novacamera.s24.core

import org.junit.Assert.assertEquals
import org.junit.Test

class NightExposureLongFramesTest {
    @Test fun naMaoOQuadroLongoNaoVale() {
        assertEquals(NightExposure.BLUR_BUDGET_PX, NightExposure.budgetFor(true, 0.03f), 0f)
        assertEquals(NightExposure.BLUR_BUDGET_PX, NightExposure.budgetFor(true, null), 0f)
    }

    @Test fun apoiadoOQuadroLongoVale() {
        assertEquals(NightExposure.LONG_BUDGET_PX, NightExposure.budgetFor(true, 0.005f), 0f)
    }

    @Test fun apoiadoSemAOpcaoUsaOOrcamentoDeApoio() {
        assertEquals(NightExposure.STEADY_BUDGET_PX, NightExposure.budgetFor(false, 0.005f), 0f)
    }

    @Test fun naMaoNaTeleComAeMaisLongoQueOLimiteMantemOAe() {
        // Diagnóstico 0.38.4: 5×, mão, limite 12 ms, AE 41,6 ms. Sem plano manual (AE e AWB do aparelho); o quadro curto da 0.38.12
        // deixou a foto escura, granulada e roxa.
        org.junit.Assert.assertNull(NightExposure.plan(2056, 41_621_860L, 32, 3200, 117_413_040L, 12_000_000L, 12))
    }
}
