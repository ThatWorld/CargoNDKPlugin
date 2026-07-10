package io.github.thatworld.cargondk.plugin

internal object CargoNdkConventions {
    const val extensionName = "cargoNdk"
    const val taskGroup = "Cargo Ndk"
    const val cleanTaskName = "cargoNdkClean"
    const val cleanTaskDescription = "Optionally runs `cargo clean` in the configured Rust project."
    const val compileTaskDescription = "Compiles the Rust project using cargo-ndk."
    const val defaultBootstrapToolchain = true

    const val defaultSource = "src/main/rust"
    const val defaultManifestPath = "Cargo.toml"
    const val defaultOutput = "intermediates/cargoNdk/{variant}/jniLibs"
    const val defaultPlatform = 21

    val defaultAbiFilters = setOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
    val defaultCargoCommand = listOf("cargo")
    val defaultRustupCommand = listOf("rustup")
}
