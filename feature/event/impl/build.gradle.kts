plugins {
    alias(libs.plugins.neki.android.feature.impl)
}

android {
    namespace = "com.neki.android.feature.event.impl"
}

dependencies {
    implementation(projects.feature.event.api)
    implementation(projects.feature.map.api)
    implementation(projects.feature.notification.api)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.paging.compose)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
}
