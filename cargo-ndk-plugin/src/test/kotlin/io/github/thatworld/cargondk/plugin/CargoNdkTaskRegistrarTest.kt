package io.github.thatworld.cargondk.plugin

import org.junit.Assert.assertEquals
import org.junit.Test

class CargoNdkTaskRegistrarTest {
    @Test
    fun `conventions expose stable task metadata`() {
        assertEquals("cargoNdk", CargoNdkConventions.extensionName)
        assertEquals("cargoNdkClean", CargoNdkConventions.cleanTaskName)
        assertEquals("Cargo Ndk", CargoNdkConventions.taskGroup)
    }

    @Test
    fun `compile task name uses variant name with upper camel suffix`() {
        assertEquals("cargoNdkDebugCompile", "debug".toCargoCompileTaskName())
        assertEquals("cargoNdkStagingReleaseCompile", "stagingRelease".toCargoCompileTaskName())
    }
}
