package io.github.thatworld.cargondk.plugin

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Properties

class CargoNdkPluginFunctionalTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `assembleDebug dry run includes cargo compile before merge jni libs`() {
        val projectDir = createFixtureProject()

        val output = runGradle(projectDir, ":app:assembleDebug", "--dry-run").output

        assertTrue(output.contains(":app:cargoNdkDebugCompile SKIPPED"))
        assertTrue(output.contains(":app:mergeDebugJniLibFolders SKIPPED"))
        assertTrue(
            output.indexOf(":app:cargoNdkDebugCompile SKIPPED") <
                output.indexOf(":app:mergeDebugJniLibFolders SKIPPED")
        )
    }

    @Test
    fun `default output directory and build profiles are derived from variant`() {
        val projectDir = createFixtureProject()

        val debugInfo = readCargoTaskInfo(projectDir, "cargoNdkDebugCompile")
        val releaseInfo = readCargoTaskInfo(projectDir, "cargoNdkReleaseCompile")

        assertTrue(debugInfo.output.endsWith("/app/build/intermediates/cargoNdk/debug/jniLibs"))
        assertEquals("debug", debugInfo.profile)
        assertTrue(releaseInfo.output.endsWith("/app/build/intermediates/cargoNdk/release/jniLibs"))
        assertEquals("release", releaseInfo.profile)
    }

    @Test
    fun `custom output override is reflected in compile task`() {
        val projectDir = createFixtureProject(
            cargoNdkBlock = """
                cargoNdk {
                    output = "custom/{variant}/libs"
                }
            """.trimIndent()
        )

        val debugInfo = readCargoTaskInfo(projectDir, "cargoNdkDebugCompile")

        assertTrue(debugInfo.output.endsWith("/app/build/custom/debug/libs"))
    }

    @Test
    fun `flavored release variant resolves release build profile`() {
        val projectDir = createFixtureProject(
            androidConfigBlock = """
                android {
                    namespace = "test.app"
                    compileSdk = 36

                    defaultConfig {
                        applicationId = "test.app"
                        minSdk = 24
                        targetSdk = 36
                    }

                    flavorDimensions += "env"
                    productFlavors {
                        create("staging") {
                            dimension = "env"
                        }
                    }
                }
            """.trimIndent()
        )

        val output = runGradle(projectDir, ":app:tasks", "--all").output
        val releaseInfo = readCargoTaskInfo(projectDir, "cargoNdkStagingReleaseCompile")

        assertTrue(output.contains("cargoNdkStagingReleaseCompile"))
        assertEquals("release", releaseInfo.profile)
    }

    @Test
    fun `clean dry run includes cargo clean task`() {
        val projectDir = createFixtureProject()

        val output = runGradle(projectDir, ":app:clean", "--dry-run").output

        assertTrue(output.contains(":app:cargoNdkClean SKIPPED"))
    }

    @Test
    fun `missing Cargo toml fails with clear message`() {
        val projectDir = createFixtureProject(withCargoToml = false)
        val failure = runGradleAndFail(projectDir, ":app:cargoNdkDebugCompile")

        assertTrue(failure.output.contains("Cargo.toml"))
    }

    @Test
    fun `unsupported abi filter fails before invoking toolchain`() {
        val projectDir = createFixtureProject(
            cargoNdkBlock = """
                cargoNdk {
                    abiFilters = setOf("mips")
                }
            """.trimIndent()
        )
        val toolchain = createFakeToolchain(projectDir)

        val failure = runGradleAndFail(
            projectDir,
            ":app:cargoNdkDebugCompile",
            environment = toolchain.environment,
        )

        assertTrue(failure.output.contains("Unsupported ABI filters: mips"))
        assertEquals("", toolchain.commandLog.readText().trim())
    }

    @Test
    fun `compile task invokes cargo ndk with merged environment`() {
        val projectDir = temporaryFolder.newFolder()
        val toolchain = createFakeToolchain(projectDir)
        writeFixtureProject(
            projectDir = projectDir,
            cargoNdkBlock = """
                cargoNdk {
                    cargoCommand = ${toolchain.cargoCommand.asKotlinListLiteral()}
                    rustupCommand = ${toolchain.rustupCommand.asKotlinListLiteral()}
                    ndkPath = "D:/custom/ndk"
                    abiFilters = setOf("arm64-v8a", "x86_64")
                    args = listOf("--config", "build.rustflags=['-C','debuginfo=1']", "--link-builtins")
                    environment["RUSTFLAGS"] += listOf("--cfg", "test_build")
                }
            """.trimIndent()
        )

        runGradle(projectDir, ":app:cargoNdkDebugCompile")

        val commandLog = toolchain.commandLog.readLines().filter { it.isNotBlank() }
        val envLog = toolchain.environmentLog.readText()

        assertTrue(commandLog.contains("cargo --version"))
        assertTrue(commandLog.contains("cargo ndk --version"))
        assertTrue(commandLog.contains("rustup target list --installed"))
        assertTrue(
            commandLog.any {
                it.contains("cargo ndk --target arm64-v8a --target x86_64 --output-dir") &&
                    it.contains("--platform 21") &&
                    it.contains("--manifest-path") &&
                    it.contains("--config build.rustflags=['-C','debuginfo=1'] --link-builtins build")
            }
        )
        assertTrue(envLog.contains("ANDROID_NDK_HOME=D:/custom/ndk"))
        assertTrue(envLog.contains("RUSTFLAGS=--cfg test_build"))
    }

    @Test
    fun `compile task skips toolchain bootstrap when disabled`() {
        val projectDir = temporaryFolder.newFolder()
        val toolchain = createFakeToolchain(projectDir)
        writeFixtureProject(
            projectDir = projectDir,
            cargoNdkBlock = """
                cargoNdk {
                    cargoCommand = ${toolchain.cargoCommand.asKotlinListLiteral()}
                    rustupCommand = ${toolchain.rustupCommand.asKotlinListLiteral()}
                    bootstrapToolchain = false
                    abiFilters = setOf("arm64-v8a")
                }
            """.trimIndent()
        )

        runGradle(projectDir, ":app:cargoNdkDebugCompile")

        val commandLog = toolchain.commandLog.readLines().filter { it.isNotBlank() }

        assertTrue(commandLog.any { it.startsWith("cargo ndk --target arm64-v8a") })
        assertTrue(commandLog.none { it == "cargo --version" })
        assertTrue(commandLog.none { it == "cargo ndk --version" })
        assertTrue(commandLog.none { it == "rustup target list --installed" })
    }

    @Test
    fun `compile task is up to date on second run when cargo writes target outputs`() {
        val projectDir = temporaryFolder.newFolder()
        val toolchain = createFakeToolchain(projectDir, writesBuildOutputs = true)
        writeFixtureProject(
            projectDir = projectDir,
            cargoNdkBlock = """
                cargoNdk {
                    cargoCommand = ${toolchain.cargoCommand.asKotlinListLiteral()}
                    bootstrapToolchain = false
                    ndkPath = "D:/custom/ndk"
                    abiFilters = setOf("arm64-v8a")
                }
            """.trimIndent()
        )

        val first = runGradle(projectDir, ":app:cargoNdkDebugCompile").output
        val second = runGradle(projectDir, ":app:cargoNdkDebugCompile").output

        assertTrue(first.contains(":app:cargoNdkDebugCompile"))
        assertTrue(second.contains(":app:cargoNdkDebugCompile UP-TO-DATE"))
    }

    @Test
    fun `compile task resolves ndk version from local properties when android env vars are absent`() {
        val projectDir = temporaryFolder.newFolder()
        val toolchain = createFakeToolchain(projectDir)
        writeFixtureProject(
            projectDir = projectDir,
            cargoNdkBlock = """
                cargoNdk {
                    cargoCommand = ${toolchain.cargoCommand.asKotlinListLiteral()}
                    rustupCommand = ${toolchain.rustupCommand.asKotlinListLiteral()}
                    ndkVersion = "26.3.11579264"
                    abiFilters = setOf("arm64-v8a")
                }
            """.trimIndent()
        )

        runGradle(
            projectDir,
            ":app:cargoNdkDebugCompile",
            environment = toolchain.environment.withoutAndroidSdkEnvironment(),
        )

        val envLog = toolchain.environmentLog.readText().replace('\\', '/')
        assertTrue(envLog.contains("ANDROID_NDK_HOME="))
        assertTrue(envLog.contains("/ndk/26.3.11579264"))
    }

    @Test
    fun `clean task runs cargo clean when enabled`() {
        val projectDir = temporaryFolder.newFolder()
        val toolchain = createFakeToolchain(projectDir)
        writeFixtureProject(
            projectDir = projectDir,
            cargoNdkBlock = """
                cargoNdk {
                    cargoCommand = ${toolchain.cargoCommand.asKotlinListLiteral()}
                    cleanTarget = true
                }
            """.trimIndent()
        )

        runGradle(projectDir, ":app:cargoNdkClean")

        assertTrue(toolchain.commandLog.readText().contains("cargo clean"))
    }

    @Test
    fun `clean task skips missing rust source directory`() {
        val projectDir = createFixtureProject(
            cargoNdkBlock = """
                cargoNdk {
                    cleanTarget = true
                }
            """.trimIndent(),
            withRustProject = false,
        )

        val output = runGradle(projectDir, ":app:cargoNdkClean").output

        assertTrue(output.contains("Skipping cargo clean because Rust source directory does not exist"))
    }

    private fun createFixtureProject(
        cargoNdkBlock: String = "",
        androidConfigBlock: String = defaultAndroidConfig,
        withCargoToml: Boolean = true,
        withRustProject: Boolean = true,
    ): File {
        val projectDir = temporaryFolder.newFolder()
        writeFixtureProject(
            projectDir = projectDir,
            cargoNdkBlock = cargoNdkBlock,
            androidConfigBlock = androidConfigBlock,
            withCargoToml = withCargoToml,
            withRustProject = withRustProject,
        )
        return projectDir
    }

    private fun writeFixtureProject(
        projectDir: File,
        cargoNdkBlock: String = "",
        androidConfigBlock: String = defaultAndroidConfig,
        withCargoToml: Boolean = true,
        withRustProject: Boolean = true,
    ) {
        writeFile(
            projectDir.resolve("settings.gradle.kts"),
            """
                pluginManagement {
                    repositories {
                        google()
                        mavenCentral()
                        gradlePluginPortal()
                    }
                }

                dependencyResolutionManagement {
                    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                    repositories {
                        google()
                        mavenCentral()
                    }
                }

                rootProject.name = "test-project"
                include(":app")
            """.trimIndent()
        )

        writeFile(
            projectDir.resolve("gradle.properties"),
            """
                org.gradle.jvmargs=-Xmx2g
                org.gradle.daemon=false
            """.trimIndent()
        )
        writeLocalProperties(projectDir.resolve("local.properties"))

        val appDir = projectDir.resolve("app").apply { mkdirs() }
        writeFile(
            appDir.resolve("build.gradle.kts"),
            """
                import io.github.thatworld.cargondk.plugin.task.CargoNdkCompileTask

                plugins {
                    id("com.android.application") version "$agpVersion"
                    id("io.github.thatworld.cargondk")
                }

                $cargoNdkBlock

                $androidConfigBlock

                tasks.register("printCargoTaskInfo") {
                    doLast {
                        val cargoTaskName = project.findProperty("cargoTaskName")!!.toString()
                        val cargoTask = tasks.named(cargoTaskName, CargoNdkCompileTask::class.java).get()
                        println("CARGO_TASK_NAME=${'$'}{cargoTaskName}")
                        println("CARGO_OUTPUT=${'$'}{cargoTask.outputDirectory.get().asFile.invariantSeparatorsPath}")
                        println("CARGO_PROFILE=${'$'}{cargoTask.buildProfile.get()}")
                    }
                }
            """.trimIndent()
        )

        writeFile(
            appDir.resolve("src/main/AndroidManifest.xml"),
            """
                <manifest package="test.app" />
            """.trimIndent()
        )
        if (withRustProject && withCargoToml) {
            writeFile(
                appDir.resolve("src/main/rust/Cargo.toml"),
                """
                    [package]
                    name = "fixture"
                    version = "0.1.0"

                    [lib]
                    crate-type = ["cdylib"]
                """.trimIndent()
            )
        }
        if (withRustProject) {
            writeFile(
                appDir.resolve("src/main/rust/src/lib.rs"),
                """
                    #[no_mangle]
                    pub extern "C" fn fixture() -> i32 {
                        42
                    }
                """.trimIndent()
            )
        }
    }

    private fun createFakeToolchain(projectDir: File, writesBuildOutputs: Boolean = false): FakeToolchain {
        val fakeBinDir = projectDir.resolve("fake-bin").apply { mkdirs() }
        val commandLog = projectDir.resolve("tool-commands.log")
        val environmentLog = projectDir.resolve("tool-env.log")
        commandLog.writeText("")
        environmentLog.writeText("")

        val cargoScript = if (isWindows()) fakeBinDir.resolve("cargo.bat") else fakeBinDir.resolve("cargo")
        val rustupScript = if (isWindows()) fakeBinDir.resolve("rustup.bat") else fakeBinDir.resolve("rustup")

        writeFile(
            cargoScript,
            fakeCargoScript(commandLog, environmentLog, writesBuildOutputs)
        )
        writeFile(
            rustupScript,
            fakeRustupScript(commandLog)
        )
        if (!isWindows()) {
            cargoScript.setExecutable(true)
            rustupScript.setExecutable(true)
        }

        val path = fakeBinDir.absolutePath + File.pathSeparator + (System.getenv("PATH") ?: "")
        val environment = System.getenv().toMutableMap().apply {
            put("PATH", path)
            put("Path", path)
        }

        return FakeToolchain(
            cargoCommand = if (isWindows()) {
                listOf(windowsCommandShell(), "/c", cargoScript.absolutePath)
            } else {
                listOf(cargoScript.absolutePath)
            },
            rustupCommand = if (isWindows()) {
                listOf(windowsCommandShell(), "/c", rustupScript.absolutePath)
            } else {
                listOf(rustupScript.absolutePath)
            },
            commandLog = commandLog,
            environmentLog = environmentLog,
            environment = environment,
        )
    }

    private fun readCargoTaskInfo(projectDir: File, taskName: String): CargoTaskInfo {
        val output = runGradle(
            projectDir,
            ":app:printCargoTaskInfo",
            "-PcargoTaskName=$taskName",
        ).output

        return CargoTaskInfo(
            output = output.lineValue("CARGO_OUTPUT"),
            profile = output.lineValue("CARGO_PROFILE"),
        )
    }

    private fun runGradle(
        projectDir: File,
        vararg arguments: String,
        environment: Map<String, String>? = null,
    ): BuildResult =
        GradleRunner.create()
            .withProjectDir(projectDir)
            .withArguments("--stacktrace", *arguments)
            .withPluginClasspath()
            .apply {
                if (environment != null) {
                    withEnvironment(environment)
                }
            }
            .forwardOutput()
            .build()

    private fun runGradleAndFail(
        projectDir: File,
        vararg arguments: String,
        environment: Map<String, String>? = null,
    ): BuildResult =
        GradleRunner.create()
            .withProjectDir(projectDir)
            .withArguments("--stacktrace", *arguments)
            .withPluginClasspath()
            .apply {
                if (environment != null) {
                    withEnvironment(environment)
                }
            }
            .forwardOutput()
            .buildAndFail()

    private fun writeLocalProperties(file: File, sdkDir: String = androidSdkRoot()) {
        val properties = Properties()
        properties["sdk.dir"] = sdkDir.replace("\\", "\\\\")
        file.parentFile.mkdirs()
        file.outputStream().use { properties.store(it, null) }
    }

    private fun writeFile(file: File, content: String) {
        file.parentFile.mkdirs()
        file.writeText(content)
    }

    private fun fakeCargoScript(
        commandLog: File,
        environmentLog: File,
        writesBuildOutputs: Boolean,
    ): String {
        return if (isWindows()) {
            """
                @echo off
                setlocal EnableDelayedExpansion
                echo cargo %*>>"${commandLog.absolutePath}"
                if "%1"=="--version" (
                    echo cargo 1.77.0
                    exit /b 0
                )
                if "%1"=="install" (
                    if "%2"=="cargo-ndk" (
                        echo installed cargo-ndk
                        exit /b 0
                    )
                )
                if "%1"=="ndk" (
                    if "%2"=="--version" (
                        echo cargo-ndk 3.5.4
                        exit /b 0
                    )
                    ${if (writesBuildOutputs) windowsOutputSimulationBlock() else ""}
                    echo ANDROID_NDK_HOME=!ANDROID_NDK_HOME!>>"${environmentLog.absolutePath}"
                    echo RUSTFLAGS=!RUSTFLAGS!>>"${environmentLog.absolutePath}"
                    echo BUILD_PROFILE_ARGS=%*>>"${environmentLog.absolutePath}"
                    exit /b 0
                )
                if "%1"=="clean" (
                    exit /b 0
                )
                exit /b 0
            """.trimIndent()
        } else {
            """
                #!/usr/bin/env sh
                printf 'cargo %s\n' "$*" >> "${commandLog.absolutePath}"
                if [ "$1" = "--version" ]; then
                    echo cargo 1.77.0
                    exit 0
                fi
                if [ "$1" = "install" ] && [ "$2" = "cargo-ndk" ]; then
                    echo installed cargo-ndk
                    exit 0
                fi
                if [ "$1" = "ndk" ]; then
                    if [ "$2" = "--version" ]; then
                        echo cargo-ndk 3.5.4
                        exit 0
                    fi
                    ${if (writesBuildOutputs) shOutputSimulationBlock() else ""}
                    printf 'ANDROID_NDK_HOME=%s\n' "${'$'}ANDROID_NDK_HOME" >> "${environmentLog.absolutePath}"
                    printf 'RUSTFLAGS=%s\n' "${'$'}RUSTFLAGS" >> "${environmentLog.absolutePath}"
                    printf 'BUILD_PROFILE_ARGS=%s\n' "$*" >> "${environmentLog.absolutePath}"
                    exit 0
                fi
                if [ "$1" = "clean" ]; then
                    exit 0
                fi
                exit 0
            """.trimIndent()
        }
    }

    private fun fakeRustupScript(commandLog: File): String {
        return if (isWindows()) {
            """
                @echo off
                echo rustup %*>>"${commandLog.absolutePath}"
                if "%1"=="target" if "%2"=="list" if "%3"=="--installed" (
                    echo aarch64-linux-android
                    echo armv7-linux-androideabi
                    echo x86_64-linux-android
                    echo i686-linux-android
                    exit /b 0
                )
                if "%1"=="target" if "%2"=="add" (
                    exit /b 0
                )
                exit /b 0
            """.trimIndent()
        } else {
            """
                #!/usr/bin/env sh
                printf 'rustup %s\n' "$*" >> "${commandLog.absolutePath}"
                if [ "$1" = "target" ] && [ "$2" = "list" ] && [ "$3" = "--installed" ]; then
                    echo aarch64-linux-android
                    echo armv7-linux-androideabi
                    echo x86_64-linux-android
                    echo i686-linux-android
                    exit 0
                fi
                if [ "$1" = "target" ] && [ "$2" = "add" ]; then
                    exit 0
                fi
                exit 0
            """.trimIndent()
        }
    }

    private fun List<String>.asKotlinListLiteral(): String {
        return joinToString(prefix = "listOf(", postfix = ")") { value ->
            "\"${value.replace("\\", "\\\\")}\""
        }
    }

    private fun Map<String, String>.withoutAndroidSdkEnvironment(): Map<String, String> {
        return toMutableMap().apply {
            put("ANDROID_HOME", "")
            put("ANDROID_SDK_ROOT", "")
        }
    }

    private fun isWindows(): Boolean {
        return File.separatorChar == '\\'
    }

    private fun windowsCommandShell(): String {
        return System.getenv("ComSpec") ?: "C:\\Windows\\System32\\cmd.exe"
    }

    private fun androidSdkRoot(): String {
        return System.getenv("ANDROID_SDK_ROOT")
            ?: System.getenv("ANDROID_HOME")
            ?: error("ANDROID_HOME or ANDROID_SDK_ROOT is required for functional tests.")
    }

    private fun windowsOutputSimulationBlock(): String {
        return """
            set OUTPUT_DIR=
            set PREV_ARG=
            for %%A in (%*) do (
                if "!PREV_ARG!"=="--output-dir" set OUTPUT_DIR=%%~A
                set PREV_ARG=%%~A
            )
            if not "!OUTPUT_DIR!"=="" (
                mkdir "!OUTPUT_DIR!\arm64-v8a" 2>nul
                echo so>"!OUTPUT_DIR!\arm64-v8a\libfixture.so"
            )
            mkdir "%CD%\target" 2>nul
            echo target>"%CD%\target\fixture.txt"
        """.trimIndent()
    }

    private fun shOutputSimulationBlock(): String {
        return """
                    output_dir=""
                    prev_arg=""
                    for arg in "${'$'}@"; do
                        if [ "${'$'}prev_arg" = "--output-dir" ]; then
                            output_dir="${'$'}arg"
                        fi
                        prev_arg="${'$'}arg"
                    done
                    if [ -n "${'$'}output_dir" ]; then
                        mkdir -p "${'$'}output_dir/arm64-v8a"
                        printf 'so' > "${'$'}output_dir/arm64-v8a/libfixture.so"
                    fi
                    mkdir -p "${'$'}PWD/target"
                    printf 'target' > "${'$'}PWD/target/fixture.txt"
        """.trimIndent()
    }

    private fun String.lineValue(prefix: String): String {
        return lineSequence()
            .first { it.startsWith("$prefix=") }
            .substringAfter('=')
            .trim()
    }

    private data class CargoTaskInfo(
        val output: String,
        val profile: String,
    )

    private data class FakeToolchain(
        val cargoCommand: List<String>,
        val rustupCommand: List<String>,
        val commandLog: File,
        val environmentLog: File,
        val environment: Map<String, String>,
    )

    companion object {
        private const val agpVersion = "9.2.1"

        private val defaultAndroidConfig =
            """
                android {
                    namespace = "test.app"
                    compileSdk = 36

                    defaultConfig {
                        applicationId = "test.app"
                        minSdk = 24
                        targetSdk = 36
                    }
                }
            """.trimIndent()
    }
}
