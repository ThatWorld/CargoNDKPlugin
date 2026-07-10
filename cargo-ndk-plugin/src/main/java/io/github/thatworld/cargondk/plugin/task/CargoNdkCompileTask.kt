package io.github.thatworld.cargondk.plugin.task

import io.github.thatworld.cargondk.plugin.CargoNdkConventions
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.util.Properties
import javax.inject.Inject

abstract class CargoNdkCompileTask @Inject constructor(private val execOps: ExecOperations) : DefaultTask() {
    @get:Input
    abstract val buildProfile: Property<String>

    @get:Input
    abstract val abiFilters: SetProperty<String>

    @get:Internal
    abstract val rustSourceDirectory: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val rustSources: ConfigurableFileCollection

    @get:InputFile
    abstract val manifestFile: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:Input
    abstract val platform: Property<Int>

    @get:Input
    abstract val cargoCommand: ListProperty<String>

    @get:Input
    abstract val rustupCommand: ListProperty<String>

    @get:Input
    abstract val bootstrapToolchain: Property<Boolean>

    @get:Input
    abstract val environment: MapProperty<String, List<String>>

    @get:Input
    abstract val args: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val ndkVersion: Property<String>

    @get:Input
    @get:Optional
    abstract val ndkPath: Property<String>

    init {
        ndkVersion.convention("")
        ndkPath.convention("")
        cargoCommand.convention(CargoNdkConventions.defaultCargoCommand)
        rustupCommand.convention(CargoNdkConventions.defaultRustupCommand)
        bootstrapToolchain.convention(CargoNdkConventions.defaultBootstrapToolchain)
    }

    @TaskAction
    fun compile() {
        val executionPlan = CargoNdkExecutionPlanner(
            environmentResolver = CargoNdkEnvironmentResolver(sdkRoot = resolveAndroidSdkRoot())
        ).plan(toCompileInput())
        val commandRunner = CargoCommandRunner(execOps)

        if (bootstrapToolchain.get()) {
            RustToolchainBootstrapper(
                commandRunner = commandRunner,
                logger = logger,
                cargoCommand = cargoCommand.get(),
                rustupCommand = rustupCommand.get(),
            ).ensurePrerequisites(executionPlan.targets)
        }

        logger.lifecycle("Running cargo-ndk with command: `${executionPlan.compileCommand.joinToString(" ")}`")

        try {
            commandRunner.stream(
                commandLine = executionPlan.compileCommand,
                workingDir = executionPlan.workingDirectory,
                environment = executionPlan.environmentVariables,
            )
        } catch (e: Exception) {
            throw RuntimeException("cargo-ndk failed to run. See command output above.", e)
        }
    }

    private fun toCompileInput(): CargoNdkCompileInput {
        return CargoNdkCompileInput(
            buildProfile = buildProfile.get(),
            abiFilters = abiFilters.get(),
            rustSourceDirectory = rustSourceDirectory.get().asFile,
            manifestFile = manifestFile.get().asFile,
            outputDirectory = outputDirectory.get().asFile,
            platform = platform.get(),
            cargoCommand = cargoCommand.get(),
            rustupCommand = rustupCommand.get(),
            environment = environment.get(),
            args = args.get(),
            ndkVersion = ndkVersion.orNull,
            ndkPath = ndkPath.orNull,
        )
    }

    private fun resolveAndroidSdkRoot(): String? {
        System.getenv("ANDROID_SDK_ROOT")
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        System.getenv("ANDROID_HOME")
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }

        val localProperties = project.rootProject.file("local.properties")
        if (!localProperties.isFile) {
            return null
        }

        return localProperties.inputStream().use { input ->
            Properties().apply { load(input) }
                .getProperty("sdk.dir")
                ?.takeIf { it.isNotBlank() }
        }
    }
}
