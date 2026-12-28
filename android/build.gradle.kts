// Android launcher, saves and reminders.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

val nativeAbis = listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
val gdxNativesDir = layout.buildDirectory.dir("generated/gdxNatives")

// Each libGDX natives jar holds a file with the same name (libgdx.so),
// so every CPU type gets its own configuration and its own folder.
val nativeConfigurations = nativeAbis.associateWith { abi ->
    configurations.create("natives-$abi") {
        isCanBeConsumed = false
        isTransitive = false
    }
}

val extractGdxNatives by tasks.registering(Sync::class) {
    into(gdxNativesDir)
    nativeConfigurations.forEach { (abi, configuration) ->
        from(configuration.elements.map { jars -> jars.map { zipTree(it) } }) {
            include("*.so")
            into(abi)
        }
    }
}

android {
    namespace = "io.github.daabdullah.meadowfarm.android"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.daabdullah.meadowfarm"
        minSdk = 24
        targetSdk = 36
        // GitHub's run number makes every new APK count as an update.
        versionCode = providers.environmentVariable("GITHUB_RUN_NUMBER").map { it.toInt() }.getOrElse(1)
        versionName = "0.1.$versionCode"

        ndk {
            abiFilters += nativeAbis
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets.named("main") {
        jniLibs.srcDir(gdxNativesDir.get().asFile)
    }
}

kotlin {
    jvmToolchain(17)
}

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }.configureEach {
    dependsOn(extractGdxNatives)
}

dependencies {
    implementation(project(":game"))
    implementation(libs.gdx.backend.android)
    nativeAbis.forEach { abi ->
        add("natives-$abi", "com.badlogicgames.gdx:gdx-platform:${libs.versions.gdx.get()}:natives-$abi")
    }
}
