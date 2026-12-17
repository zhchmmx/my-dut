import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.compose")
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    // 只需要 Android + iOS 两类 target。
    // Compose Multiplatform 1.12 起不再发布 iosX64（Intel 模拟器）产物，
    // 保留它会直接解析失败。真机 + Apple Silicon 模拟器足够。
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { target ->
        target.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)

            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
            // 0.7 起 Clock 收回 Kotlin 标准库（kotlin.time.Clock），Compose 1.12 会传递到 0.7.1
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
            implementation("io.ktor:ktor-client-core:3.1.3")
            implementation("com.russhwolf:multiplatform-settings:1.3.0")
            implementation("com.russhwolf:multiplatform-settings-no-arg:1.3.0")
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
            implementation("sh.calvin.reorderable:reorderable:3.1.0")
            // 液态玻璃主题（PrismalAGSL，MIT）
            implementation("com.github.styropyr0.PrismalAGSL:Prismal:v1.0.8")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
        }
        androidMain.dependencies {
            implementation("io.ktor:ktor-client-okhttp:3.1.3")
            implementation("androidx.activity:activity-compose:1.9.0")
            implementation("androidx.core:core-ktx:1.13.1")
            implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
            implementation("com.google.android.material:material:1.12.0")
            // 只用它生成虚拟卡二维码，扫码已经换成 CameraX + ML Kit
            implementation("com.google.zxing:core:3.4.1")
            implementation("androidx.camera:camera-core:1.4.2")
            implementation("androidx.camera:camera-camera2:1.4.2")
            implementation("androidx.camera:camera-lifecycle:1.4.2")
            implementation("androidx.camera:camera-view:1.4.2")
            implementation("com.google.mlkit:barcode-scanning:17.3.0")
        }
        iosMain.dependencies {
            implementation("io.ktor:ktor-client-darwin:3.1.3")
        }
        val androidUnitTest by getting {
            dependencies {
                implementation("org.robolectric:robolectric:4.14.1")
                implementation("androidx.test:core:1.6.1")
                implementation("androidx.compose.ui:ui-test-junit4:1.12.2")
                implementation("androidx.activity:activity-compose:1.9.0")
                implementation("androidx.startup:startup-runtime:1.1.1")
            }
        }
    }
}

android {
    namespace = "com.zhchmmx.idutmaterial"
    compileSdk = 37

    defaultConfig {
        // 与正式版同包名，预览版覆盖安装后仍能继续升级到正式版。
        applicationId = "com.zhchmmx.idutmaterial"
        minSdk = 26
        targetSdk = 34
        // 工具链升级后的测试版；只有版本号和构建配置变化，业务代码零改动。
        versionCode = 10920
        versionName = "1.9.20-prismal-test"
    }

    signingConfigs {
        create("release") {
            storeFile = file("../keystore/idut-release.jks")
            storePassword = "idutmaterial"
            keyAlias = "idut"
            keyPassword = "idutmaterial"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            // 预览版也必须用正式签名，否则无法覆盖 1.8.x 正式版安装。
            signingConfig = signingConfigs.getByName("release")
        }
    }

    sourceSets["main"].manifest.srcFile("src/androidMain/AndroidManifest.xml")
    sourceSets["main"].res.srcDirs("src/androidMain/res")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.maxHeapSize = "1g"
            }
        }
    }
}
dependencies {
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.8.2")
}
