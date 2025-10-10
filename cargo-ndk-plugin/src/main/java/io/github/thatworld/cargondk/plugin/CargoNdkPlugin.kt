package io.github.thatworld.cargondk.plugin

import com.akuleshov7.ktoml.Toml
import com.akuleshov7.ktoml.TomlInputConfig
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.variant.AndroidComponentsExtension
import io.github.thatworld.cargondk.plugin.bean.CargoToml
import io.github.thatworld.cargondk.plugin.task.CargoNdkCleanTask
import io.github.thatworld.cargondk.plugin.task.CargoNdkCompileTask
import kotlinx.serialization.decodeFromString
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import java.io.File

fun String.variantFormat(variant: String): String {
    return this
        .replace("{variant}", variant)
        .replace("{Variant}", variant.replaceFirstChar { it.uppercase() })
}

class CargoNdkPlugin : Plugin<Project> {
    val extensionName = "cargoNdk"

    override fun apply(target: Project) {
        with(target) {
            val appModuleExtension = extensions.getByType(CommonExtension::class.java)
            extensions.create(extensionName, CargoNdkExtension::class.java)

            // register tasks for each variant
            val componentsExtension = extensions.getByType(AndroidComponentsExtension::class.java)
            componentsExtension.onVariants { variant ->
                val cargoNdkExtension = extensions.getByType(CargoNdkExtension::class.java)
                val abiFilters = cargoNdkExtension.abiFilters
                val ndkVersion = cargoNdkExtension.ndkVersion ?: appModuleExtension.ndkVersion
                val ndkPath = cargoNdkExtension.ndkPath ?: ""
                val rustSource = cargoNdkExtension.source
                val manifestPath = cargoNdkExtension.manifestPath
                val environment = cargoNdkExtension.environment
                val output = cargoNdkExtension.output
                val platform = cargoNdkExtension.platform
                val args = cargoNdkExtension.args
                val release = cargoNdkExtension.release
                val cargoToml = parseCargoToml(rustSource, manifestPath)

                val variantUpName = variant.name.replaceFirstChar { it.uppercase() }
                tasks.register(
                    "cargoNdk${variantUpName}Compile",
                    CargoNdkCompileTask::class.java
                ) { task ->
                    task.group = "Cargo Ndk"
                    task.description = "Compiles the Rust project using cargo-ndk."
                    task.variantName = if (release) "release" else variant.name
                    task.abiFilters = abiFilters
                    task.ndkVersion = ndkVersion
                    task.ndkPath = ndkPath
                    task.rustSourceFile = getRustSourceFile(rustSource)
                    task.manifestFile = getManifestFile(rustSource, manifestPath)
                    task.outputFile = getOutputFile(output.variantFormat(variant.name))
                    task.platform = platform
                    task.environment = environment
                    task.args = args
                    task.cargoToml = cargoToml
                }
            }

            // after evaluate, we can access the tasks and variants
            afterEvaluate {
                // register clean task
                val cargoNdkExtension = extensions.getByType(CargoNdkExtension::class.java)
                val rustSource = cargoNdkExtension.source
                val cleanTarget = cargoNdkExtension.cleanTarget
                tasks.register("cargoNdkClean", CargoNdkCleanTask::class.java) { task ->
                    task.group = "Cargo Ndk"
                    task.description = "Cleans the output directory and optionally the Cargo build artifacts."
                    task.rustSourceFile = getRustSourceFile(rustSource)
                    task.cleanTarget = cleanTarget
                }


                // debug
                tasks.named("mergeDebugNativeLibs") { task ->
                    task.finalizedBy("cargoNdkDebugCompile")
                }
                tasks.findByName("stripDebugDebugSymbols")
                    ?.dependsOn("cargoNdkDebugCompile")
                tasks.findByName("copyDebugJniLibsProjectOnly")
                    ?.dependsOn("cargoNdkDebugCompile")

                // release
                tasks.named("mergeReleaseNativeLibs") { task ->
                    task.finalizedBy("cargoNdkReleaseCompile")
                }
                tasks.findByName("stripReleaseDebugSymbols")
                    ?.dependsOn("cargoNdkReleaseCompile")
                tasks.findByName("copyReleaseJniLibsProjectOnly")
                    ?.dependsOn("cargoNdkReleaseCompile")

                // clean
                tasks.findByName("clean")
                    ?.dependsOn("cargoNdkClean")
            }
        }
    }

    /**
     * Get the Rust source file from the project.
     * If the path is relative, it will be resolved against the project directory.
     */
    fun Project.getRustSourceFile(rustSource: String): File {
        val rustSourceFile = File(rustSource)
        return if (rustSourceFile.isAbsolute) {
            rustSourceFile
        } else {
            project.layout.projectDirectory.dir(rustSource).asFile
        }
    }

    /**
     * Get the manifest file (Cargo.toml) from the project.
     * If the path is relative, it will be resolved against the Rust source directory.
     */
    fun Project.getManifestFile(rustSource: String, manifestPath: String): File {
        val manifestFile = File(manifestPath)
        return if (manifestFile.isAbsolute) {
            manifestFile
        } else {
            project.layout.projectDirectory.dir(rustSource).file(manifestPath).asFile
        }
    }

    /**
     * Get the output file from the project.
     * If the path is relative, it will be resolved against the project directory.
     */
    fun Project.getOutputFile(output: String): File {
        val outputFile = File(output)
        return if (outputFile.isAbsolute) {
            outputFile
        } else {
            project.layout.buildDirectory.dir(output).get().asFile
        }
    }

    /**
     * Check if the Cargo.toml file exists in the specified Rust source directory.
     * If not, throw a GradleException with an appropriate message.
     */
    fun Project.parseCargoToml(rustSource: String, manifestPath: String): CargoToml {
        // ensure the Cargo.toml file exists
        val cargoToml = getManifestFile(rustSource, manifestPath)
        if (!cargoToml.exists() && !cargoToml.isFile)
            throw GradleException(
                "`Cargo.toml` not found in ${cargoToml.absolutePath}, " +
                        "Please ensure that the \n\tcargoNdk {\n\t\tsource = \"<you-path>\" \n\t}\ndirectory is correctly set up in `build.gradle`."
            )

        // parse the Cargo.toml file
        return try {
            Toml(
                inputConfig = TomlInputConfig(
                    ignoreUnknownNames = true,
                )
            ).decodeFromString<CargoToml>(
                getManifestFile(rustSource, manifestPath)
                    .readText()
            )
        } catch (t: Throwable) {
            throw Exception(
                "`Cargo.toml` in ${cargoToml.absolutePath} " +
                        "must contain `name=<module-name> in [package]` and `crate-type = [\"cdylib\"]` in [lib] section.",
            )
        }
    }
}