package io.github.thatworld.cargondk.plugin.task

import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.File

internal data class CommandResult(
    val stdout: String,
    val stderr: String,
)

internal class CargoCommandRunner(
    private val execOps: ExecOperations,
) {
    fun capture(
        commandLine: List<String>,
        workingDir: File? = null,
        environment: Map<String, String> = emptyMap(),
    ): CommandResult {
        val stdout = ByteArrayOutputStream()
        val stderr = ByteArrayOutputStream()

        execOps.exec { exec ->
            exec.commandLine = commandLine
            exec.workingDir = workingDir
            exec.environment.putAll(environment)
            exec.standardOutput = stdout
            exec.errorOutput = stderr
        }

        return CommandResult(
            stdout = stdout.toString().trim(),
            stderr = stderr.toString().trim(),
        )
    }

    fun stream(
        commandLine: List<String>,
        workingDir: File? = null,
        environment: Map<String, String> = emptyMap(),
    ) {
        execOps.exec { exec ->
            exec.commandLine = commandLine
            exec.workingDir = workingDir
            exec.environment.putAll(environment)
            exec.standardOutput = System.out
            exec.errorOutput = System.err
        }
    }
}
