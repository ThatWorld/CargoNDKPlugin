package io.github.thatworld.cargondk.plugin.task

import io.github.thatworld.cargondk.plugin.CargoTomlParser
import io.github.thatworld.cargondk.plugin.EnvironmentMap
import java.io.File

internal data class CargoNdkCompileInput(
    val buildProfile: String,
    val abiFilters: Set<String>,
    val rustSourceDirectory: File,
    val manifestFile: File,
    val outputDirectory: File,
    val platform: Int,
    val cargoCommand: List<String>,
    val rustupCommand: List<String>,
    val environment: Map<String, List<String>>,
    val args: List<String>,
    val ndkVersion: String?,
    val ndkPath: String?,
)

internal data class CargoNdkExecutionPlan(
    val targets: List<CargoNdkTarget>,
    val compileCommand: List<String>,
    val environmentVariables: Map<String, String>,
    val workingDirectory: File,
)

internal class CargoNdkExecutionPlanner(
    private val cargoTomlParser: CargoTomlParser = CargoTomlParser(),
    private val commandBuilder: CargoNdkCommandBuilder = CargoNdkCommandBuilder(),
    private val environmentResolver: CargoNdkEnvironmentResolver = CargoNdkEnvironmentResolver(),
) {
    fun plan(input: CargoNdkCompileInput): CargoNdkExecutionPlan {
        cargoTomlParser.parse(input.manifestFile)

        val targets = CargoNdkTargets.select(input.abiFilters)
        val compileCommand = commandBuilder.build(
            CargoNdkCommandInput(
                cargoCommand = input.cargoCommand,
                buildProfile = input.buildProfile,
                targets = targets,
                outputFile = input.outputDirectory,
                platform = input.platform,
                manifestFile = input.manifestFile,
                args = input.args,
            )
        )
        val environmentVariables = environmentResolver.resolve(
            baseEnvironment = EnvironmentMap(input.environment),
            ndkPath = input.ndkPath,
            ndkVersion = input.ndkVersion,
        )

        return CargoNdkExecutionPlan(
            targets = targets,
            compileCommand = compileCommand,
            environmentVariables = environmentVariables,
            workingDirectory = input.rustSourceDirectory,
        )
    }
}
