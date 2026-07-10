package io.github.thatworld.cargondk.plugin

import org.junit.Assert.assertEquals
import org.junit.Test

class CargoNdkExtensionModelTest {
    @Test
    fun `clean config keeps only clean task inputs`() {
        val snapshot = snapshot()

        val cleanConfig = snapshot.toCleanConfig()

        assertEquals("src/main/rust", cleanConfig.rustSource)
        assertEquals(true, cleanConfig.cleanTarget)
        assertEquals(listOf("cmd", "/c", "cargo-wrapper.bat"), cleanConfig.cargoCommand)
    }

    @Test
    fun `variant config derives output profile and ndk version`() {
        val snapshot = snapshot(
            output = "generated/{variant}/libs",
            ndkVersion = null,
            release = false,
        )

        val variantConfig = snapshot.toVariantConfig(
            variantName = "stagingRelease",
            defaultNdkVersion = "26.3.11579264",
        )

        assertEquals("generated/stagingRelease/libs", variantConfig.output)
        assertEquals("release", variantConfig.buildProfile)
        assertEquals("26.3.11579264", variantConfig.ndkVersion)
        assertEquals(snapshot.environment, variantConfig.environment)
    }

    @Test
    fun `variant config respects explicit release and ndk path`() {
        val snapshot = snapshot(
            release = true,
            ndkVersion = "25.2.9519653",
            ndkPath = "D:/Android/ndk",
        )

        val variantConfig = snapshot.toVariantConfig(
            variantName = "debug",
            defaultNdkVersion = "26.3.11579264",
        )

        assertEquals("release", variantConfig.buildProfile)
        assertEquals("25.2.9519653", variantConfig.ndkVersion)
        assertEquals("D:/Android/ndk", variantConfig.ndkPath)
    }

    private fun snapshot(
        output: String = "intermediates/cargoNdk/{variant}/jniLibs",
        release: Boolean = false,
        ndkVersion: String? = "25.2.9519653",
        ndkPath: String? = null,
    ): CargoNdkExtensionSnapshot {
        return CargoNdkExtensionSnapshot(
            source = "src/main/rust",
            manifestPath = "Cargo.toml",
            output = output,
            platform = 21,
            args = listOf("--link-builtins"),
            cleanTarget = true,
            release = release,
            abiFilters = setOf("arm64-v8a", "x86_64"),
            ndkVersion = ndkVersion,
            ndkPath = ndkPath,
            cargoCommand = listOf("cmd", "/c", "cargo-wrapper.bat"),
            rustupCommand = listOf("cmd", "/c", "rustup-wrapper.bat"),
            bootstrapToolchain = true,
            environment = mapOf("RUSTFLAGS" to listOf("--cfg", "android_build")),
        )
    }
}
