package io.github.thatworld.cargondk.plugin.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CargoNdkCleanExecutionPlannerTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `plan skips execution when clean target is disabled`() {
        val rustSourceDirectory = temporaryFolder.newFolder("rust-disabled")

        val plan = CargoNdkCleanExecutionPlanner().plan(
            CargoNdkCleanInput(
                cleanTarget = false,
                cargoCommand = listOf("cargo"),
                rustSourceDirectory = rustSourceDirectory,
            )
        )

        assertFalse(plan.shouldRun)
        assertEquals(listOf("cargo", "clean"), plan.commandLine)
        assertEquals(rustSourceDirectory, plan.workingDirectory)
    }

    @Test
    fun `plan keeps custom cargo command and working directory`() {
        val rustSourceDirectory = temporaryFolder.newFolder("rust-enabled")

        val plan = CargoNdkCleanExecutionPlanner().plan(
            CargoNdkCleanInput(
                cleanTarget = true,
                cargoCommand = listOf("cmd", "/c", "cargo-wrapper.bat"),
                rustSourceDirectory = rustSourceDirectory,
            )
        )

        assertTrue(plan.shouldRun)
        assertEquals(
            listOf("cmd", "/c", "cargo-wrapper.bat", "clean"),
            plan.commandLine,
        )
        assertEquals(rustSourceDirectory, plan.workingDirectory)
    }

    @Test
    fun `plan skips execution when rust source directory is missing`() {
        val rustSourceDirectory = temporaryFolder.root.resolve("missing-rust")

        val plan = CargoNdkCleanExecutionPlanner().plan(
            CargoNdkCleanInput(
                cleanTarget = true,
                cargoCommand = listOf("cargo"),
                rustSourceDirectory = rustSourceDirectory,
            )
        )

        assertFalse(plan.shouldRun)
        assertEquals(listOf("cargo", "clean"), plan.commandLine)
        assertEquals(rustSourceDirectory, plan.workingDirectory)
    }
}
