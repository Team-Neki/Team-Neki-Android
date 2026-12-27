plugins {
    alias(libs.plugins.neki.android.feature.impl)
}

android {
    namespace = "com.neki.android.feature.archive.impl"
}

dependencies {
    implementation(projects.feature.notification.api)
    implementation(projects.feature.archive.api)
    implementation(projects.feature.photoUpload.api)
    implementation(projects.feature.selectAlbum.api)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.paging.compose)
    implementation(libs.kakao.share)
    implementation(libs.zoomable)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
