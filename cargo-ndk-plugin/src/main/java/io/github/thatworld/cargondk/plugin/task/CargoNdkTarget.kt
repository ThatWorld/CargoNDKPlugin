package io.github.thatworld.cargondk.plugin.task

import org.gradle.api.GradleException

internal data class CargoNdkTarget(
    val abi: String,
    val rustTriple: String,
)

internal object CargoNdkTargets {
    private val supportedTargets = listOf(
        CargoNdkTarget("arm64-v8a", "aarch64-linux-android"),
        CargoNdkTarget("armeabi-v7a", "armv7-linux-androideabi"),
        CargoNdkTarget("x86_64", "x86_64-linux-android"),
        CargoNdkTarget("x86", "i686-linux-android"),
    )

    fun select(abiFilters: Set<String>): List<CargoNdkTarget> {
        if (abiFilters.isEmpty()) {
            return supportedTargets
        }

        val selectedTargets = supportedTargets.filter { it.abi in abiFilters }
        val unsupportedAbis = abiFilters - selectedTargets.map { it.abi }.toSet()
        if (unsupportedAbis.isNotEmpty()) {
            throw GradleException(
                "Unsupported ABI filters: ${unsupportedAbis.joinToString(", ")}. " +
                    "Supported values are: ${supportedTargets.joinToString(", ") { it.abi }}."
            )
        }

        return selectedTargets
    }
}
