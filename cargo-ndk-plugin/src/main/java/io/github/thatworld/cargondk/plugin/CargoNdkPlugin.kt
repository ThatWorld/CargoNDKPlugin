package io.github.thatworld.cargondk.plugin

import com.android.build.api.dsl.CommonExtension
import com.android.build.api.variant.AndroidComponentsExtension
import io.github.thatworld.cargondk.plugin.task.CargoNdkCompileTask
import org.gradle.api.Plugin
import org.gradle.api.Project

internal fun String.variantFormat(variant: String): String {
    return this
        .replace("{variant}", variant)
        .replace("{Variant}", variant.replaceFirstChar { it.uppercase() })
}

internal fun String.toCargoBuildProfile(forceRelease: Boolean): String {
    return if (forceRelease || endsWith("release", ignoreCase = true)) {
        "release"
    } else {
        "debug"
    }
}

class CargoNdkPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val appModuleExtension = extensions.getByType(CommonExtension::class.java)
            val cargoNdkExtension = extensions.create(CargoNdkConventions.extensionName, CargoNdkExtension::class.java)
            val layoutResolver = CargoNdkProjectLayoutResolver(this)
            val extensionSnapshot = providers.provider { cargoNdkExtension.snapshot() }
            val taskRegistrar = CargoNdkTaskRegistrar(
                project = this,
                layoutResolver = layoutResolver,
                extensionSnapshot = extensionSnapshot,
            )

            val cleanTask = taskRegistrar.registerCleanTask()
            tasks.matching { it.name == "clean" }.configureEach { task ->
                task.dependsOn(cleanTask)
            }

            val componentsExtension = extensions.getByType(AndroidComponentsExtension::class.java)
            componentsExtension.onVariants { variant ->
                val compileTask = taskRegistrar.registerVariantTask(
                    variantName = variant.name,
                    defaultNdkVersion = appModuleExtension.ndkVersion,
                )
                variant.sources.jniLibs?.addGeneratedSourceDirectory(
                    compileTask,
                    CargoNdkCompileTask::outputDirectory,
                )
            }
        }
    }
}
