package com.novacamera.s24.core.imaging

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileGuardTest {
    private fun fill(size: Int, r: Int, g: Int, b: Int) = IntArray(size * size) { Px.argb(r, g, b) }

    @Test fun saidaParecidaComOOriginalEValida() {
        val src = fill(64, 90, 80, 70); val den = fill(64, 92, 82, 72)
        assertFalse(TileGuard.invalid(src, den, 64, 0, 0, 64, 64))
    }

    @Test fun blocoPretoOndeHaviaImagemEInvalido() {
        val src = fill(64, 90, 80, 70); val den = fill(64, 0, 0, 0)
        assertTrue(TileGuard.invalid(src, den, 64, 0, 0, 64, 64))
    }

    @Test fun mosaicoComBrilhoMuitoDiferenteEInvalido() {
        val src = fill(64, 6, 5, 6); val den = fill(64, 20, 90, 30)
        assertTrue(TileGuard.invalid(src, den, 64, 0, 0, 64, 64))
    }

    @Test fun areaEscuraLimpaQueContinuaEscuraEValida() {
        val src = fill(64, 5, 5, 6); val den = fill(64, 4, 4, 5)
        assertFalse(TileGuard.invalid(src, den, 64, 0, 0, 64, 64))
    }
}
