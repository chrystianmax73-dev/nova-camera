package com.novacamera.s24.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NightDetailTest {
    @Test fun maisQuadrosSoNaTeleComAOpcaoLigada() {
        assertEquals(12, NightDetail.frames(8, true, 5.06f))
        assertEquals(8, NightDetail.frames(8, false, 5.06f))
        assertEquals(5, NightDetail.frames(5, true, 1f))       // principal: igual à 0.36.9
        assertEquals(1, NightDetail.frames(1, true, 5f))       // sem fusão (calor/luz): não força rajada
    }

    @Test fun reducaoMinimaSoSeACameraOferece() {
        assertEquals(3, NightDetail.reductionMode(true, listOf(0, 1, 2, 3, 4)))
        assertNull(NightDetail.reductionMode(true, listOf(0, 1, 2)))
        assertNull(NightDetail.reductionMode(false, listOf(0, 1, 2, 3, 4)))
        assertNull(NightDetail.reductionMode(true, null))
    }
}
