plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

description = "A layout that frosts whatever is behind it."

android {
    namespace = "com.alimuzaffar.lib.widgets.frostedbackground"
}

dependencies {
    implementation(project(":frostedbackground-core"))
}
