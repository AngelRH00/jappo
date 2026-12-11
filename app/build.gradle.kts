plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.jappo"
    compileSdk = 35
    defaultConfig {
        applicationId = "dev.jappo"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "0.1.9-experimental"
    }
    buildTypes {
        create("leakCheck") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".leakcheck"
            versionNameSuffix = "-leaks"
            matchingFallbacks += listOf("debug")
        }
    }
    // Explicit laboratory build only; absent from normal APKs.
    if (providers.gradleProperty("captureProbe").isPresent) {
        buildTypes.getByName("debug").applicationIdSuffix = ".captureprobe"
        sourceSets.getByName("debug") {
            java.srcDir("src/captureProbe/java")
            manifest.srcFile("src/captureProbe/AndroidManifest.xml")
        }
    }
    providers.gradleProperty("mangaOcrAssets").orNull?.let {
        sourceSets.getByName("main").assets.srcDir(it)
    }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.15" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging {
        resources.merges += "META-INF/CONTRIBUTORS.md"
        resources.excludes +=
            setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

dependencies {
    val ortAar = providers.gradleProperty("mangaOcrRuntimeAar").orNull
    if (ortAar != null) implementation(files(ortAar))
    else implementation("com.microsoft.onnxruntime:onnxruntime-android:1.23.2")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("com.atilika.kuromoji:kuromoji-ipadic:0.9.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    add("leakCheckImplementation", "com.squareup.leakcanary:leakcanary-android:2.14")
}
