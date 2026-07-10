package io.github.thatworld.cargondk.plugin.task

import java.io.File

internal data class CargoNdkCommandInput(
    val cargoCommand: List<String>,
    val buildProfile: String,
    val targets: List<CargoNdkTarget>,
    val outputFile: File,
    val platform: Int,
    val manifestFile: File,
    val args: Collection<String>,
)

internal class CargoNdkCommandBuilder {
    fun build(input: CargoNdkCommandInput): List<String> {
        return buildList {
            addAll(input.cargoCommand)
            add("ndk")
            input.targets.forEach { target ->
                add("--target")
                add(target.abi)
            }
            add("--output-dir")
            add(input.outputFile.absolutePath)
            add("--platform")
            add(input.platform.toString())
            add("--manifest-path")
            add(input.manifestFile.absolutePath)
            addAll(input.args)
            add("build")
            if (input.buildProfile == "release") {
                add("--release")
            }
        }
    }
}
