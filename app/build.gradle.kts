plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "net.ycoo.forum"
    compileSdk = 35

    lint {
        // lintVitalRelease 在 AGP 8.7 + K2 下会因 lint 自身 bug（KaFir pointer already disposed）崩溃，
        // 与业务代码无关；release 用 debug 签名且未混淆，这里关闭 release 的 lint 门禁。
        checkReleaseBuilds = false
        abortOnError = false
    }

    defaultConfig {
        applicationId = "net.ycoo.forum"
        minSdk = 26
        targetSdk = 35
        versionCode = 44
        versionName = "0.44.0"
    }

    // 正式签名：CI / 本地通过环境变量提供 keystore；缺省时退回 debug 签名（仅本地调试用）。
    // 正式签名：必须由环境变量提供 release keystore；不再回退 debug 签名。
    val ksFile = System.getenv("KEYSTORE_FILE")
    val ksPass = System.getenv("KEYSTORE_PASSWORD")
    val ksAlias = System.getenv("KEY_ALIAS")
    val ksKeyPass = System.getenv("KEY_PASSWORD")
    val hasReleaseSigning = ksFile != null && ksPass != null && ksAlias != null &&
        ksKeyPass != null && file(ksFile).exists()
    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(ksFile)
                storePassword = ksPass
                keyAlias = ksAlias
                keyPassword = ksKeyPass
            }
        }
    }
    // 只在真正构建 release 时才要求签名，debug / 单测不需要 keystore。
    gradle.taskGraph.whenReady {
        val buildingRelease = allTasks.any {
            it.name.startsWith("packageRelease") || it.name.startsWith("assembleRelease") || it.name.startsWith("bundleRelease")
        }
        if (buildingRelease && !hasReleaseSigning) {
            throw GradleException(
                "缺少 release 签名：请设置 KEYSTORE_FILE / KEYSTORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD，" +
                    "并确保 KEYSTORE_FILE 指向存在的 .jks 文件。"
            )
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.jsoup)
    implementation(libs.coil.compose)
    implementation("io.coil-kt:coil-svg:2.7.0")
    implementation(libs.androidx.webkit)
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
}
