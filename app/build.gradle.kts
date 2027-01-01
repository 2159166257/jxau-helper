plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val robolectricSdk28 by configurations.creating
val robolectricMaxSdk by configurations.creating

val prepareRobolectricOffline by tasks.registering(Sync::class) {
    description = "Pre-resolve Robolectric android-all jars via Gradle so unit tests never fetch them over raw HTTP"
    from({ robolectricSdk28.files })
    from({ robolectricMaxSdk.files })
    into(layout.buildDirectory.dir("robolectric-offline"))
}

tasks.withType<Test>().configureEach {
    dependsOn(prepareRobolectricOffline)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric-offline").get().asFile.absolutePath)
}

android {
    namespace = "com.qingmiao.jxau"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.qingmiao.jxau"
        minSdk = 26
        targetSdk = 36
        versionCode = 43
        versionName = "2.33.0"
        vectorDrawables { useSupportLibrary = true }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val feedbackAccessKey = System.getenv("WEB3FORMS_ACCESS_KEY").orEmpty()
            .replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "WEB3FORMS_ACCESS_KEY", "\"$feedbackAccessKey\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    // Windows 上 lintVital 的迁移缓存会触发 FileSystemException；发布构建跳过 lintVital，改由 CI 的 lintDebug 阻断。
    lint {
        checkReleaseBuilds = false
        abortOnError = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation(files("libs/zxing-core-3.5.3.jar"))
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.glance:glance-appwidget:1.1.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("com.squareup.okhttp3:okhttp-tls:4.12.0")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    // Robolectric 运行沙箱与 targetSdk 资源解析所需的 android-all（i7 = Robolectric 4.14.1 插桩后缀）；拆成独立 configuration 避免 Gradle 版本冲突消解丢掉低版本
    robolectricSdk28("org.robolectric:android-all-instrumented:9-robolectric-4913185-2-i7")
    robolectricMaxSdk("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.1")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.8.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.8.2")
}
