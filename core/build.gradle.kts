// Pure Kotlin game rules. Do not add libGDX or Android dependencies here.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
}

// The game ships the design's own content file, so there is only one copy of every number.
tasks.processResources {
    from("../docs/content.json")
}

// Tests read the same content files that ship in the game.
sourceSets.test {
    resources.srcDir("../android/src/main/assets/content")
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    testImplementation(kotlin("test"))
}

tasks.test {
    // FarmPicturesTest reads the picture lists.
    inputs.dir("../android/src/main/assets/farm")
    useJUnitPlatform()
}
