plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}
providers.gradleProperty("marketBuildDir").orNull?.let { layout.buildDirectory.set(file(it)) }
android {
    namespace = "info.zhuoyin.marketviewer"
    compileSdk = 36
    defaultConfig {
        applicationId = "info.zhuoyin.marketviewer"
        minSdk = 26
        targetSdk = 35
        versionCode = providers.gradleProperty("ciVersionCode").orNull?.toInt() ?: 10
        versionName = rootProject.file("version.txt").readText().trim()
        testInstrumentationRunner = "info.zhuoyin.marketviewer.MarketTestRunner"
    }
    val projectDebugKey = rootProject.file("../../work/debug.keystore")
    if (projectDebugKey.isFile) {
        signingConfigs.getByName("debug").storeFile = projectDebugKey
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets {
        getByName("test").java.srcDir("../../../tests/android/unit")
        getByName("test").resources.srcDir("../../../tests/android/fixtures")
        getByName("test").resources.srcDir("../../../tests/android/instrumented/assets")
        getByName("androidTest").assets.srcDir("../../../tests/android/instrumented/assets")
        getByName("androidTest").java.srcDir("../../../tests/android/instrumented")
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.window:window:1.3.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.5.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
