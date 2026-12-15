// KMP 改造分支根构建脚本：Android + iOS 双 target（Compose Multiplatform）。
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.20" apply false
    id("org.jetbrains.compose") version "1.12.2" apply false
}