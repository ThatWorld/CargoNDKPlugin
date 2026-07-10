package io.github.thatworld.cargondk.plugin.task

import java.io.File

internal data class CargoNdkCleanInput(
    val cleanTarget: Boolean,
    val cargoCommand: List<String>,
    val rustSourceDirectory: File,
)

internal data class CargoNdkCleanExecutionPlan(
    val shouldRun: Boolean,
    val commandLine: List<String>,
    val workingDirectory: File,
)

internal class CargoNdkCleanExecutionPlanner {
    fun plan(input: CargoNdkCleanInput): CargoNdkCleanExecutionPlan {
        return CargoNdkCleanExecutionPlan(
            shouldRun = input.cleanTarget && input.rustSourceDirectory.isDirectory,
            commandLine = input.cargoCommand + "clean",
            workingDirectory = input.rustSourceDirectory,
        )
    }
}
