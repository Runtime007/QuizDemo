plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.serialization)
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(libs.serialization)
    testImplementation(libs.junit)
}

sourceSets.test { resources.srcDir(rootProject.file("tools/layouts")) }
