pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "My大工"

// KMP 改造分支：只构建跨平台模块 composeApp。
// 旧 Android 单模块 app/ 保留在仓库里作参考，不参与构建（main 分支仍是原工程）。
include(":composeApp")