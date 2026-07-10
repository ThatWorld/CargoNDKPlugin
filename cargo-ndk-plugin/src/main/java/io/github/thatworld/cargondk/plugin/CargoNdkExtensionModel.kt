package io.github.thatworld.cargondk.plugin

internal data class CargoNdkExtensionSnapshot(
    val source: String,
    val manifestPath: String,
    val output: String,
    val platform: Int,
    val args: List<String>,
    val cleanTarget: Boolean,
    val release: Boolean,
    val abiFilters: Set<String>,
    val ndkVersion: String?,
    val ndkPath: String?,
    val cargoCommand: List<String>,
    val rustupCommand: List<String>,
    val bootstrapToolchain: Boolean,
    val environment: Map<String, List<String>>,
) {
    fun toCleanConfig(): CargoNdkCleanConfig {
        return CargoNdkCleanConfig(
            rustSource = source,
            cleanTarget = cleanTarget,
            cargoCommand = cargoCommand,
        )
    }

    fun toVariantConfig(variantName: String, defaultNdkVersion: String?): CargoNdkVariantConfig {
        return CargoNdkVariantConfig(
            rustSource = source,
            manifestPath = manifestPath,
            output = output.variantFormat(variantName),
            buildProfile = variantName.toCargoBuildProfile(release),
            platform = platform,
            args = args,
            abiFilters = abiFilters,
            ndkVersion = ndkVersion ?: defaultNdkVersion,
            ndkPath = ndkPath,
            cargoCommand = cargoCommand,
            rustupCommand = rustupCommand,
            bootstrapToolchain = bootstrapToolchain,
            environment = environment,
        )
    }
}

internal data class CargoNdkCleanConfig(
    val rustSource: String,
    val cleanTarget: Boolean,
    val cargoCommand: List<String>,
)

internal data class CargoNdkVariantConfig(
    val rustSource: String,
    val manifestPath: String,
    val output: String,
    val buildProfile: String,
    val platform: Int,
    val args: List<String>,
    val abiFilters: Set<String>,
    val ndkVersion: String?,
    val ndkPath: String?,
    val cargoCommand: List<String>,
    val rustupCommand: List<String>,
    val bootstrapToolchain: Boolean,
    val environment: Map<String, List<String>>,
)
