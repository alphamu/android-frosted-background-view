plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.maven.publish)
}

description = "A Compose modifier that frosts what is behind."

android {
    namespace = "com.alimuzaffar.lib.widgets.frostedbackground.compose"
}

dependencies {
    // api: its types show up in the signatures of the modifiers.
    api(libs.compose.ui)
    implementation(project(":frostedbackground-core"))

    testImplementation(libs.compose.foundation)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
