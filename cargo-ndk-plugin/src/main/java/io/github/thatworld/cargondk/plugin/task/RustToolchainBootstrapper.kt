package io.github.thatworld.cargondk.plugin.task

import org.gradle.api.logging.Logger

internal class RustToolchainBootstrapper(
    private val commandRunner: CargoCommandRunner,
    private val logger: Logger,
    private val cargoCommand: List<String>,
    private val rustupCommand: List<String>,
) {
    fun ensurePrerequisites(targets: List<CargoNdkTarget>) {
        ensureCargoInstalled()
        ensureCargoNdkInstalled()
        ensureRustTargetsInstalled(targets)
    }

    private fun ensureCargoInstalled() {
        try {
            commandRunner.capture(cargoCommand + "--version")
        } catch (e: Exception) {
            throw RuntimeException(
                "cargo not found, did you install rust? https://www.rust-lang.org/tools/install",
                e,
            )
        }
    }

    private fun ensureCargoNdkInstalled() {
        try {
            commandRunner.capture(cargoCommand + listOf("ndk", "--version"))
        } catch (e: Exception) {
            logger.lifecycle("Installing cargo-ndk...")
            commandRunner.stream(cargoCommand + listOf("install", "cargo-ndk"))
        }
    }

    private fun ensureRustTargetsInstalled(targets: List<CargoNdkTarget>) {
        val installedTargets = try {
            commandRunner.capture(rustupCommand + listOf("target", "list", "--installed"))
                .stdout
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        } catch (e: Exception) {
            throw RuntimeException(
                "rustup not found, did you install rust? https://www.rust-lang.org/tools/install",
                e,
            )
        }

        val missingTargets = targets
            .map { it.rustTriple }
            .filterNot { it in installedTargets }

        if (missingTargets.isEmpty()) {
            return
        }

        logger.lifecycle(
            "Installing missing Rust targets: ${missingTargets.joinToString(", ")}"
        )
        commandRunner.stream(rustupCommand + listOf("target", "add") + missingTargets)
    }
}
