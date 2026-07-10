package io.github.thatworld.cargondk.plugin

import io.github.thatworld.cargondk.plugin.task.CargoNdkCleanTask
import io.github.thatworld.cargondk.plugin.task.CargoNdkCompileTask
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider

internal class CargoNdkTaskRegistrar(
    private val project: Project,
    private val layoutResolver: CargoNdkProjectLayoutResolver,
    private val extensionSnapshot: Provider<CargoNdkExtensionSnapshot>,
) {
    fun registerCleanTask(): TaskProvider<CargoNdkCleanTask> {
        val cleanConfig = extensionSnapshot.map { it.toCleanConfig() }
        val rustSourceDirectory = cleanConfig.map { config ->
            layoutResolver.resolveRustSource(config.rustSource)
        }

        return project.tasks.register(CargoNdkConventions.cleanTaskName, CargoNdkCleanTask::class.java) { task ->
            task.group = CargoNdkConventions.taskGroup
            task.description = CargoNdkConventions.cleanTaskDescription
            task.rustSourceDirectory.set(project.layout.dir(rustSourceDirectory))
            task.cleanTarget.set(cleanConfig.map { it.cleanTarget })
            task.cargoCommand.set(cleanConfig.map { it.cargoCommand })
        }
    }

    fun registerVariantTask(
        variantName: String,
        defaultNdkVersion: String?,
    ): TaskProvider<CargoNdkCompileTask> {
        val variantConfig = extensionSnapshot.map { snapshot ->
            snapshot.toVariantConfig(variantName, defaultNdkVersion)
        }
        val projectLayout = variantConfig.map { config ->
            layoutResolver.resolve(
                rustSource = config.rustSource,
                manifestPath = config.manifestPath,
                output = config.output,
            )
        }
        val variantLayout = VariantTaskLayout(
            rustSourceDirectory = project.layout.dir(projectLayout.map { it.rustSourceFile }),
            manifestFile = project.layout.file(projectLayout.map { it.manifestFile }),
            outputDirectory = project.layout.dir(projectLayout.map { it.outputFile }),
        )

        return project.tasks.register(
            variantName.toCargoCompileTaskName(),
            CargoNdkCompileTask::class.java,
        ) { task ->
            task.group = CargoNdkConventions.taskGroup
            task.description = CargoNdkConventions.compileTaskDescription
            task.buildProfile.set(variantConfig.map { it.buildProfile })
            task.abiFilters.set(variantConfig.map { it.abiFilters })
            task.ndkVersion.set(variantConfig.map { it.ndkVersion.orEmpty() })
            task.ndkPath.set(variantConfig.map { it.ndkPath.orEmpty() })
            task.rustSourceDirectory.set(variantLayout.rustSourceDirectory)
            task.rustSources.from(
                project.provider {
                    project.fileTree(variantLayout.rustSourceDirectory.get().asFile)
                        .matching { patternFilterable ->
                            patternFilterable.exclude("target/**", ".cargo/**")
                        }
                }
            )
            task.manifestFile.set(variantLayout.manifestFile)
            task.outputDirectory.set(variantLayout.outputDirectory)
            task.platform.set(variantConfig.map { it.platform })
            task.cargoCommand.set(variantConfig.map { it.cargoCommand })
            task.rustupCommand.set(variantConfig.map { it.rustupCommand })
            task.bootstrapToolchain.set(variantConfig.map { it.bootstrapToolchain })
            task.environment.set(variantConfig.map { it.environment })
            task.args.set(variantConfig.map { it.args })
        }
    }
}

private data class VariantTaskLayout(
    val rustSourceDirectory: Provider<Directory>,
    val manifestFile: Provider<org.gradle.api.file.RegularFile>,
    val outputDirectory: Provider<Directory>,
)

internal fun String.toCargoCompileTaskName(): String {
    val variantUpName = replaceFirstChar { it.uppercase() }
    return "cargoNdk${variantUpName}Compile"
}
