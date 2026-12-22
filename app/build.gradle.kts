plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 工程路径含中文时，Gradle 测试进程的类路径清单无法解析非 ASCII 路径（表现为 ClassNotFoundException）。
// 在中文路径下跑单元测试时，用 -PasciiBuildDir=C:/some/ascii/path 把构建产物放到英文目录。
val asciiBuildDir = providers.gradleProperty("asciiBuildDir").orNull
if (asciiBuildDir != null) {
    layout.buildDirectory.set(File(asciiBuildDir))
}

android {
    namespace = "com.example.callguard"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.callguard"
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    }

    composeOptions {
        // 与 Kotlin 1.9.22 匹配的 Compose 编译器版本
        kotlinCompilerExtensionVersion = "1.5.8"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("com.googlecode.libphonenumber:libphonenumber:9.0.46")

    testImplementation("junit:junit:4.13.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
