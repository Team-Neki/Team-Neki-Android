plugins {
    alias(libs.plugins.neki.android.feature.impl)
}

android {
    namespace = "com.neki.android.feature.event.impl"
}

dependencies {
    implementation(projects.feature.event.api)
}
