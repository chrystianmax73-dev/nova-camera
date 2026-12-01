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

    @Test fun naMaoNaTeleOAeMaisLongoQueOLimiteViraQuadroCurto() {
        // Diagnóstico 0.38.4: 5×, mão, limite 12 ms, AE 41,6 ms, ISO 2056.
        val p = NightExposure.plan(2056, 41_621_860L, 32, 3200, 117_413_040L, 12_000_000L, 12)!!
        org.junit.Assert.assertTrue("exposição ${p.exposureNs}", p.exposureNs < 41_621_860L)
        org.junit.Assert.assertTrue("não menos que metade do AE", p.exposureNs >= 41_621_860L / 2)
        org.junit.Assert.assertEquals(12, p.frames)
    }

    @Test fun quadroCurtoQueEscureceDemaisNaoEUsado() {
        // ISO máximo baixo: o quadro curto perderia mais de 40% da luz.
        org.junit.Assert.assertNull(NightExposure.plan(2056, 41_621_860L, 32, 800, 117_413_040L, 12_000_000L, 12))
    }
}
