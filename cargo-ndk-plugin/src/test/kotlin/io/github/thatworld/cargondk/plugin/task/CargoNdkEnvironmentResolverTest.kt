package io.github.thatworld.cargondk.plugin.task

import io.github.thatworld.cargondk.plugin.EnvironmentMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class CargoNdkEnvironmentResolverTest {
    @Test
    fun `explicit ndk path overrides android home derived path`() {
        val environment = EnvironmentMap().apply {
            this["RUSTFLAGS"] = listOf("--cfg", "android_test")
        }

        val resolved = CargoNdkEnvironmentResolver(sdkRoot = "/sdk").resolve(
            baseEnvironment = environment,
            ndkPath = "D:/Android/ndk",
            ndkVersion = "26.3.11579264",
        )

        assertEquals("D:/Android/ndk", resolved["ANDROID_NDK_HOME"])
        assertEquals("--cfg android_test", resolved["RUSTFLAGS"])
    }

    @Test
    fun `ndk version derives android ndk home from android home`() {
        val resolved = CargoNdkEnvironmentResolver(sdkRoot = "/opt/android-sdk").resolve(
            baseEnvironment = EnvironmentMap(),
            ndkPath = null,
            ndkVersion = "26.3.11579264",
        )

        assertEquals(
            "/opt/android-sdk${File.separator}ndk${File.separator}26.3.11579264",
            resolved["ANDROID_NDK_HOME"],
        )
    }

    @Test
    fun `blank ndk path does not override environment when no version is resolved`() {
        val environment = EnvironmentMap().apply {
            this["CARGO_NDK_SYSROOT_PATH"] = listOf("/tmp/sysroot")
        }

        val resolved = CargoNdkEnvironmentResolver(sdkRoot = null).resolve(
            baseEnvironment = environment,
            ndkPath = "   ",
            ndkVersion = null,
        )

        assertEquals("/tmp/sysroot", resolved["CARGO_NDK_SYSROOT_PATH"])
        assertFalse(resolved.containsKey("ANDROID_NDK_HOME"))
    }
}
