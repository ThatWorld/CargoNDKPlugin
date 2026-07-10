package io.github.thatworld.cargondk.plugin.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CargoNdkExecutionPlannerTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `plan builds compile command environment and targets`() {
        val rustProjectDir = temporaryFolder.newFolder("rust-project")
        val manifestFile = rustProjectDir.resolve("Cargo.toml").apply {
            writeText(
                """
                    [package]
                    name = "fixture"
                    version = "0.1.0"

                    [lib]
                    crate-type = ["cdylib"]
                """.trimIndent()
            )
        }
        rustProjectDir.resolve("src").mkdirs()

        val plan = CargoNdkExecutionPlanner(
            environmentResolver = CargoNdkEnvironmentResolver(sdkRoot = "/android-sdk"),
        ).plan(
            CargoNdkCompileInput(
                buildProfile = "release",
                abiFilters = setOf("arm64-v8a", "x86_64"),
                rustSourceDirectory = rustProjectDir,
                manifestFile = manifestFile,
                outputDirectory = temporaryFolder.newFolder("jniLibs"),
                platform = 24,
                cargoCommand = listOf("cmd", "/c", "cargo-wrapper.bat"),
                rustupCommand = listOf("cmd", "/c", "rustup-wrapper.bat"),
                environment = mapOf("RUSTFLAGS" to listOf("--cfg", "android_build")),
                args = listOf("--link-builtins"),
                ndkVersion = null,
                ndkPath = "D:/Android/ndk",
            )
        )

        assertEquals(listOf("arm64-v8a", "x86_64"), plan.targets.map { it.abi })
        assertEquals(listOf("cmd", "/c", "cargo-wrapper.bat"), plan.compileCommand.take(3))
        assertTrue(plan.compileCommand.containsAll(listOf("ndk", "--platform", "24", "--link-builtins", "build", "--release")))
        assertEquals("D:/Android/ndk", plan.environmentVariables["ANDROID_NDK_HOME"])
        assertEquals("--cfg android_build", plan.environmentVariables["RUSTFLAGS"])
        assertEquals(rustProjectDir, plan.workingDirectory)
    }

    @Test
    fun `plan derives android ndk home from android home and ndk version`() {
        val rustProjectDir = temporaryFolder.newFolder("rust-versioned")
        val manifestFile = rustProjectDir.resolve("Cargo.toml").apply {
            writeText(
                """
                    [package]
                    name = "fixture"
                    version = "0.1.0"

                    [lib]
                    crate-type = ["cdylib"]
                """.trimIndent()
            )
        }

        val plan = CargoNdkExecutionPlanner(
            environmentResolver = CargoNdkEnvironmentResolver(sdkRoot = "/android-sdk"),
        ).plan(
            CargoNdkCompileInput(
                buildProfile = "debug",
                abiFilters = setOf("x86"),
                rustSourceDirectory = rustProjectDir,
                manifestFile = manifestFile,
                outputDirectory = temporaryFolder.newFolder("versioned-out"),
                platform = 21,
                cargoCommand = listOf("cargo"),
                rustupCommand = listOf("rustup"),
                environment = emptyMap(),
                args = emptyList(),
                ndkVersion = "26.3.11579264",
                ndkPath = null,
            )
        )

        assertEquals(
            "/android-sdk${java.io.File.separator}ndk${java.io.File.separator}26.3.11579264",
            plan.environmentVariables["ANDROID_NDK_HOME"],
        )
        assertEquals(listOf("x86"), plan.targets.map { it.abi })
    }
}
