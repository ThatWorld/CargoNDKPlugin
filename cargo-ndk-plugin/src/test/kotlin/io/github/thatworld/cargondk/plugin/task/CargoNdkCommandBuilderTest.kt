package io.github.thatworld.cargondk.plugin.task

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class CargoNdkCommandBuilderTest {
    @Test
    fun `build creates expected debug cargo ndk command`() {
        val command = CargoNdkCommandBuilder().build(
            CargoNdkCommandInput(
                cargoCommand = listOf("cargo"),
                buildProfile = "debug",
                targets = listOf(
                    CargoNdkTarget("arm64-v8a", "aarch64-linux-android"),
                    CargoNdkTarget("x86_64", "x86_64-linux-android"),
                ),
                outputFile = File("build/out"),
                platform = 21,
                manifestFile = File("src/main/rust/Cargo.toml"),
                args = listOf("--link-builtins"),
            )
        )

        assertEquals(
            listOf(
                "cargo",
                "ndk",
                "--target",
                "arm64-v8a",
                "--target",
                "x86_64",
                "--output-dir",
                File("build/out").absolutePath,
                "--platform",
                "21",
                "--manifest-path",
                File("src/main/rust/Cargo.toml").absolutePath,
                "--link-builtins",
                "build",
            ),
            command,
        )
    }

    @Test
    fun `build preserves custom cargo command and appends release flag`() {
        val command = CargoNdkCommandBuilder().build(
            CargoNdkCommandInput(
                cargoCommand = listOf("cmd.exe", "/c", "cargo-wrapper.bat"),
                buildProfile = "release",
                targets = listOf(CargoNdkTarget("x86", "i686-linux-android")),
                outputFile = File("out/jniLibs"),
                platform = 24,
                manifestFile = File("rust/Cargo.toml"),
                args = emptyList(),
            )
        )

        assertEquals(listOf("cmd.exe", "/c", "cargo-wrapper.bat"), command.take(3))
        assertEquals("build", command[command.lastIndex - 1])
        assertEquals("--release", command.last())
    }

    @Test
    fun `build preserves argument order and duplicates`() {
        val command = CargoNdkCommandBuilder().build(
            CargoNdkCommandInput(
                cargoCommand = listOf("cargo"),
                buildProfile = "debug",
                targets = listOf(CargoNdkTarget("arm64-v8a", "aarch64-linux-android")),
                outputFile = File("build/out"),
                platform = 21,
                manifestFile = File("src/main/rust/Cargo.toml"),
                args = listOf("--config", "opt-level=2", "--config", "strip=symbols"),
            )
        )

        assertEquals(
            listOf("--config", "opt-level=2", "--config", "strip=symbols"),
            command.dropWhile { it != "--config" }.take(4),
        )
    }
}
