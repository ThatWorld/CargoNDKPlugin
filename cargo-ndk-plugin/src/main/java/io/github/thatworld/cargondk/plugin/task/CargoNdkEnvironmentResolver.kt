package io.github.thatworld.cargondk.plugin.task

import io.github.thatworld.cargondk.plugin.EnvironmentMap
import java.io.File

internal class CargoNdkEnvironmentResolver(
    private val sdkRoot: String? = System.getenv("ANDROID_SDK_ROOT")?.takeIf { it.isNotBlank() }
        ?: System.getenv("ANDROID_HOME")?.takeIf { it.isNotBlank() },
) {
    fun resolve(
        baseEnvironment: EnvironmentMap,
        ndkPath: String?,
        ndkVersion: String?,
    ): Map<String, String> {
        val mergedEnvironment = EnvironmentMap(baseEnvironment)
        val explicitNdkPath = ndkPath?.trim().orEmpty()
        if (explicitNdkPath.isNotEmpty()) {
            mergedEnvironment["ANDROID_NDK_HOME"] = listOf(explicitNdkPath)
            return mergedEnvironment.joinValues()
        }

        val resolvedNdkVersion = ndkVersion?.takeIf { it.isNotBlank() }
        if (sdkRoot != null && resolvedNdkVersion != null) {
            mergedEnvironment["ANDROID_NDK_HOME"] = listOf(
                "$sdkRoot${File.separator}ndk${File.separator}$resolvedNdkVersion"
            )
        }

        return mergedEnvironment.joinValues()
    }
}
