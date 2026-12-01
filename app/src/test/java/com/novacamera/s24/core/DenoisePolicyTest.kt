package com.novacamera.s24.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DenoisePolicyTest {
    @Test fun semBloqueioNaoHaMotivo() {
        assertEquals("", DenoisePolicy.blockReason(DeviceHeat(0, 33f, charging = false, powerSave = false, batteryPercent = 60)))
        assertEquals("", DenoisePolicy.blockReason(null))
    }

    @Test fun calorModeradoEOMotivo() {
        val r = DenoisePolicy.blockReason(DeviceHeat(2, 41f, charging = false, powerSave = false, batteryPercent = 19))
        assertTrue(r, r.startsWith("aparelho quente"))
    }

    @Test fun bateriaBaixaForaDoCarregador() {
        val r = DenoisePolicy.blockReason(DeviceHeat(0, 30f, charging = false, powerSave = false, batteryPercent = 10))
        assertTrue(r, r.contains("10%"))
        assertEquals("", DenoisePolicy.blockReason(DeviceHeat(0, 30f, charging = true, powerSave = false, batteryPercent = 10)))
    }
}
