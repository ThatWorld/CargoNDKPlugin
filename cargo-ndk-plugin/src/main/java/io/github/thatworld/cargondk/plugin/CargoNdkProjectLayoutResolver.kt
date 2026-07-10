package io.github.thatworld.cargondk.plugin

import org.gradle.api.Project
import java.io.File

internal data class CargoNdkProjectLayout(
    val rustSourceFile: File,
    val manifestFile: File,
    val outputFile: File,
)

internal class CargoNdkProjectLayoutResolver(
    private val project: Project,
) {
    fun resolve(rustSource: String, manifestPath: String, output: String): CargoNdkProjectLayout {
        val rustSourceFile = resolveRustSource(rustSource)
        return CargoNdkProjectLayout(
            rustSourceFile = rustSourceFile,
            manifestFile = resolveManifest(rustSourceFile, manifestPath),
            outputFile = resolveOutput(output),
        )
    }

    fun resolveRustSource(rustSource: String): File {
        return resolveFile(rustSource) {
            project.layout.projectDirectory.dir(rustSource).asFile
        }
    }

    private fun resolveManifest(rustSourceFile: File, manifestPath: String): File {
        return resolveFile(manifestPath) {
            File(rustSourceFile, manifestPath)
        }
    }

    private fun resolveOutput(output: String): File {
        return resolveFile(output) {
            project.layout.buildDirectory.dir(output).get().asFile
        }
    }

    private inline fun resolveFile(path: String, relativeResolver: () -> File): File {
        val file = File(path)
        return if (file.isAbsolute) {
            file
        } else {
            relativeResolver()
        }
    }
}
