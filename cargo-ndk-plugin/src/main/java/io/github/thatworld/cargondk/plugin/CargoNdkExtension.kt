package io.github.thatworld.cargondk.plugin

import org.gradle.api.tasks.Internal
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import javax.inject.Inject

abstract class CargoNdkExtension @Inject constructor() {
    @get:Internal
    abstract val sourceProperty: Property<String>

    @get:Internal
    abstract val manifestPathProperty: Property<String>

    @get:Internal
    abstract val outputProperty: Property<String>

    @get:Internal
    abstract val platformProperty: Property<Int>

    @get:Internal
    abstract val argsProperty: ListProperty<String>

    @get:Internal
    abstract val cleanTargetProperty: Property<Boolean>

    @get:Internal
    abstract val releaseProperty: Property<Boolean>

    @get:Internal
    abstract val abiFiltersProperty: SetProperty<String>

    @get:Internal
    abstract val ndkVersionProperty: Property<String>

    @get:Internal
    abstract val ndkPathProperty: Property<String>

    @get:Internal
    abstract val cargoCommandProperty: ListProperty<String>

    @get:Internal
    abstract val rustupCommandProperty: ListProperty<String>

    @get:Internal
    abstract val bootstrapToolchainProperty: Property<Boolean>

    init {
        sourceProperty.convention(CargoNdkConventions.defaultSource)
        manifestPathProperty.convention(CargoNdkConventions.defaultManifestPath)
        outputProperty.convention(CargoNdkConventions.defaultOutput)
        platformProperty.convention(CargoNdkConventions.defaultPlatform)
        argsProperty.convention(emptyList())
        cleanTargetProperty.convention(false)
        releaseProperty.convention(false)
        abiFiltersProperty.convention(CargoNdkConventions.defaultAbiFilters)
        cargoCommandProperty.convention(CargoNdkConventions.defaultCargoCommand)
        rustupCommandProperty.convention(CargoNdkConventions.defaultRustupCommand)
        bootstrapToolchainProperty.convention(CargoNdkConventions.defaultBootstrapToolchain)
    }

    /**
     * The path to the Rust source code directory.
     * This is relative to the project root directory.
     * The default value is "src/main/rust".
     * You can change it to point to your Rust source code directory.
     */
    var source: String
        get() = sourceProperty.get()
        set(value) {
            sourceProperty.set(value)
        }

    /**
     * Path to Cargo.toml
     * This is the manifest file for the Rust project.
     * It is used to define the project metadata and dependencies.
     * The default value is "Cargo.toml", which means it expects the file to be
     * located in the root of the Rust source code directory.
     * You can change it to point to a different location if needed.
     */
    var manifestPath: String
        get() = manifestPathProperty.get()
        set(value) {
            manifestPathProperty.set(value)
        }

    /**
     * The output directory for the compiled native libraries.
     * This is where the compiled libraries will be placed after the build process.
     * The default value is "intermediates/cargoNdk/{variant}/jniLibs".
     * The plugin contributes this directory to the variant's `jniLibs` sources through the Android Components API.
     * You can change it to point to a different directory if needed.
     * The `{variant}` placeholder will be replaced with the actual build variant name,
     * such as "debug" or "release", during the build process.
     *
     * more please see: https://github.com/bbqsrc/cargo-ndk?tab=readme-ov-file#building-a-library-for-32-bit-and-64-bit-arm-systems
     */
    var output: String
        get() = outputProperty.get()
        set(value) {
            outputProperty.set(value)
        }

    /**
     * Platform (also known as API level) [env: CARGO_NDK_PLATFORM=] [default: 21]
     *
     * more please see: https://github.com/bbqsrc/cargo-ndk/tree/main/example/openssl#building-openssl-for-android
     */
    var platform: Int
        get() = platformProperty.get()
        set(value) {
            platformProperty.set(value)
        }

    /**
     * Environment variables to pass to the cargo ndk command.
     * You can use this to set any additional environment variables needed for the build process.
     * The default value is an empty map, which means no additional environment variables are set.
     *
     * more please see: https://github.com/bbqsrc/cargo-ndk?tab=readme-ov-file#cargo-ndk-specific-environment-variables
     */
    val environment: EnvironmentMap = EnvironmentMap()

    /**
     * The arguments to pass to the `cargo ndk` command.
     * You can use this to specify additional options for the build process.
     * For example, you can specify the target architecture or other cargo options.
     * The default value is an empty list, which means no additional arguments are passed.
     * Argument order is preserved and duplicate arguments are allowed.
     *
     *      --link-builtins         Links Clang builtins library [env: CARGO_NDK_LINK_BUILTINS=]
     *      --link-libcxx-shared    Links libc++_shared library [env: CARGO_NDK_LINK_LIBCXX_SHARED=]
     *
     * more please see: https://github.com/bbqsrc/cargo-ndk/blob/main/README.md#troubleshooting
     */
    var args: List<String>
        get() = argsProperty.get()
        set(value) {
            argsProperty.set(value)
        }

    /**
     * If `true`, the rust/target directory is cleaned when the `clean task` is run.
     * default is `false`.
     */
    var cleanTarget: Boolean
        get() = cleanTargetProperty.get()
        set(value) {
            cleanTargetProperty.set(value)
        }

    /**
     * If `true`, build the release version of the Rust code.
     * If `false`, build the debug version.
     * The default value is `false`, This will mean following the studio's operating mode.
     * You can change it to `true` to build the release version.
     *
     * Generally speaking, release execution speed is faster, which makes it easier for you to test performance, but debug versions retain more debugging information, which is more helpful during debugging。
     */
    var release: Boolean
        get() = releaseProperty.get()
        set(value) {
            releaseProperty.set(value)
        }

    /**
     * The target ABIs to build for.
     * This is a set of ABI strings that specify the architectures to build for.
     * The default value includes the most common ABIs: "arm64-v8a", "armeabi-v7a", "x86_64", and "x86".
     * You can modify this set to include only the ABIs you need for your application.
     *
     * more please see: https://developer.android.com/ndk/guides/abis
     */
    var abiFilters: Set<String>
        get() = abiFiltersProperty.get()
        set(value) {
            abiFiltersProperty.set(value)
        }

    /**
     * The version of the NDK to use for building the Rust code.
     * The environment variable `ANDROID_HOME` must be set in order to search for NDKs in the path `$ANDROID_HOME/ndk/$ndkVersion`.
     *
     * Priority is lower than `ndkPath`.
     */
    var ndkVersion: String?
        get() = ndkVersionProperty.orNull
        set(value) {
            ndkVersionProperty.set(value)
        }

    /**
     * The path to the NDK to use for building the Rust code.
     * If not set, the plugin will try to find the NDK in the path specified by the `ANDROID_NDK_HOME` environment variable.
     * If `ANDROID_NDK_HOME` is not set, It will do nothing.
     *
     * Priority is higher than `ndkVersion`.
     */
    var ndkPath: String?
        get() = ndkPathProperty.orNull
        set(value) {
            ndkPathProperty.set(value)
        }

    /**
     * The command used to invoke Cargo.
     * Defaults to `["cargo"]`.
     * You can override it to point at a wrapper script or an absolute executable path.
     */
    var cargoCommand: List<String>
        get() = cargoCommandProperty.get()
        set(value) {
            cargoCommandProperty.set(value)
        }

    /**
     * The command used to invoke Rustup.
     * Defaults to `["rustup"]`.
     * You can override it to point at a wrapper script or an absolute executable path.
     */
    var rustupCommand: List<String>
        get() = rustupCommandProperty.get()
        set(value) {
            rustupCommandProperty.set(value)
        }

    /**
     * If `true`, the plugin performs toolchain bootstrap before invoking `cargo ndk`.
     * This may install `cargo-ndk` and missing Rust Android targets.
     * If `false`, the plugin skips bootstrap and directly runs the configured Cargo command.
     */
    var bootstrapToolchain: Boolean
        get() = bootstrapToolchainProperty.get()
        set(value) {
            bootstrapToolchainProperty.set(value)
        }

    internal fun snapshot(): CargoNdkExtensionSnapshot {
        return CargoNdkExtensionSnapshot(
            source = sourceProperty.get(),
            manifestPath = manifestPathProperty.get(),
            output = outputProperty.get(),
            platform = platformProperty.get(),
            args = argsProperty.get(),
            cleanTarget = cleanTargetProperty.get(),
            release = releaseProperty.get(),
            abiFilters = abiFiltersProperty.get(),
            ndkVersion = ndkVersionProperty.orNull,
            ndkPath = ndkPathProperty.orNull,
            cargoCommand = cargoCommandProperty.get(),
            rustupCommand = rustupCommandProperty.get(),
            bootstrapToolchain = bootstrapToolchainProperty.get(),
            environment = environment.mapValues { (_, values) -> values.toList() },
        )
    }
}
