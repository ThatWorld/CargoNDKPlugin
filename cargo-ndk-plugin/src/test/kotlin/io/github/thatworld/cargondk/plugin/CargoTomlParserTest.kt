package io.github.thatworld.cargondk.plugin

import org.gradle.api.GradleException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CargoTomlParserTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `parse fails when manifest file is missing`() {
        val manifestFile = temporaryFolder.root.resolve("Cargo.toml")

        val error = runCatching {
            CargoTomlParser().parse(manifestFile)
        }.exceptionOrNull() as GradleException

        assertTrue(error.message!!.contains("`Cargo.toml` not found"))
        assertTrue(error.message!!.contains(manifestFile.absolutePath))
    }

    @Test
    fun `parse fails when manifest content is invalid`() {
        val manifestFile = temporaryFolder.newFile("Cargo.toml").apply {
            writeText("not valid toml =")
        }

        val error = runCatching {
            CargoTomlParser().parse(manifestFile)
        }.exceptionOrNull() as GradleException

        assertTrue(error.message!!.contains("could not be parsed"))
        assertEquals(true, error.cause != null)
    }

    @Test
    fun `parse fails when cdylib crate type is missing`() {
        val manifestFile = temporaryFolder.newFile("Cargo.toml").apply {
            writeText(
                """
                    [package]
                    name = "fixture"

                    [lib]
                    crate-type = ["rlib"]
                """.trimIndent()
            )
        }

        val error = runCatching {
            CargoTomlParser().parse(manifestFile)
        }.exceptionOrNull() as GradleException

        assertTrue(error.message!!.contains("must define `[package].name`"))
        assertTrue(error.message!!.contains("include `cdylib`"))
    }

    @Test
    fun `parse returns cargo toml when manifest is valid`() {
        val manifestFile = temporaryFolder.newFile("Cargo.toml").apply {
            writeText(
                """
                    [package]
                    name = "fixture"

                    [lib]
                    crate-type = ["staticlib", "cdylib"]
                """.trimIndent()
            )
        }

        val cargoToml = CargoTomlParser().parse(manifestFile)

        assertEquals("fixture", cargoToml.`package`.name)
        assertEquals(listOf("staticlib", "cdylib"), cargoToml.lib.crateType)
    }
}
