package io.github.thatworld.cargondk.plugin.task

import io.github.thatworld.cargondk.plugin.CargoNdkConventions
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

abstract class CargoNdkCleanTask @Inject constructor(private val execOps: ExecOperations) : DefaultTask() {
    @get:Input
    abstract val cleanTarget: Property<Boolean>

    @get:Input
    abstract val cargoCommand: ListProperty<String>

    @get:Internal
    abstract val rustSourceDirectory: DirectoryProperty

    init {
        cleanTarget.convention(false)
        cargoCommand.convention(CargoNdkConventions.defaultCargoCommand)
    }

    @TaskAction
    fun clean() {
        val executionPlan = CargoNdkCleanExecutionPlanner().plan(
            CargoNdkCleanInput(
                cleanTarget = cleanTarget.get(),
                cargoCommand = cargoCommand.get(),
                rustSourceDirectory = rustSourceDirectory.get().asFile,
            )
        )
        if (!executionPlan.shouldRun) {
            if (cleanTarget.get() && !executionPlan.workingDirectory.isDirectory) {
                logger.lifecycle(
                    "Skipping cargo clean because Rust source directory does not exist: `${executionPlan.workingDirectory}`"
                )
            }
            return
        }

        CargoCommandRunner(execOps).stream(
            commandLine = executionPlan.commandLine,
            workingDir = executionPlan.workingDirectory,
        )
    }
}
