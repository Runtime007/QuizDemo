plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.serialization) apply false
}

tasks.register("verifyDemo") {
    group = "verification"
    description = "Run all local tests, check Android lint and build the debug APK"
    dependsOn(":sdui:test", ":network:test", ":data:test", ":domain:test", ":feature:test",
        ":ui:testDebugUnitTest", ":app:testDebugUnitTest", ":app:lintDebug",
        ":ui:lintDebug", ":app:assembleDebug", ":app:assembleDebugAndroidTest")
}
