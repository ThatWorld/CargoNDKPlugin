package io.github.thatworld.cargondk.plugin

import com.akuleshov7.ktoml.Toml
import com.akuleshov7.ktoml.TomlInputConfig
import io.github.thatworld.cargondk.plugin.bean.CargoToml
import kotlinx.serialization.decodeFromString
import org.gradle.api.GradleException
import java.io.File

internal class CargoTomlParser {
    fun parse(manifestFile: File): CargoToml {
        if (!manifestFile.exists() || !manifestFile.isFile) {
            throw GradleException(
                "`Cargo.toml` not found in ${manifestFile.absolutePath}, " +
                    "please ensure `cargoNdk.source` and `cargoNdk.manifestPath` are configured correctly."
            )
        }

        val cargoToml = try {
            Toml(
                inputConfig = TomlInputConfig(
                    ignoreUnknownNames = true,
                )
            ).decodeFromString<CargoToml>(manifestFile.readText())
        } catch (t: Throwable) {
            throw GradleException(
                "`Cargo.toml` in ${manifestFile.absolutePath} could not be parsed. " +
                    "Ensure `[package].name` and `[lib].crate-type` are present.",
                t,
            )
        }

        if (cargoToml.`package`.name.isBlank() || "cdylib" !in cargoToml.lib.crateType) {
            throw GradleException(
                "`Cargo.toml` in ${manifestFile.absolutePath} must define `[package].name` " +
                    "and include `cdylib` in `[lib].crate-type`."
            )
        }

        return cargoToml
    }
}
