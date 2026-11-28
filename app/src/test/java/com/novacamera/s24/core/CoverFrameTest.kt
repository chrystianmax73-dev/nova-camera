package com.novacamera.s24.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverFrameTest {
    private fun gray(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    @Test fun pretoNaoServeDeCobertura() {
        assertTrue(CoverFrame.isBlack(IntArray(64) { gray(0) }))
        assertTrue(CoverFrame.isBlack(IntArray(64) { gray(3) }))
        assertTrue(CoverFrame.isBlack(IntArray(0)))
    }

    @Test fun paredeServe() {
        assertFalse(CoverFrame.isBlack(IntArray(64) { gray(150) }))
        assertFalse(CoverFrame.isBlack(IntArray(64) { gray(20) })) // ambiente escuro, mas há imagem
    }

    @Test fun naoSomeAntesDaPreviaNova() {
        assertFalse(CoverFrame.mayHide(streaming = true, sawIdle = false, shownForMs = 100))   // "transmitindo" velho
        assertTrue(CoverFrame.mayHide(streaming = true, sawIdle = true, shownForMs = 100))     // parou e voltou
        assertTrue(CoverFrame.mayHide(streaming = true, sawIdle = false, shownForMs = 400))    // sem parada: libera
        assertFalse(CoverFrame.mayHide(streaming = false, sawIdle = true, shownForMs = 900))
    }
}
