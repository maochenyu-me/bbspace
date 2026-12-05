// 检测是否在 CI 环境（CI 直接用官方源，本地用镜像加速）
val isCi = System.getenv("CI") == "true" || System.getenv("GITHUB_ACTIONS") == "true"

pluginManagement {
    includeBuild("build-logic")
    repositories {
        // 阿里云镜像优先（仅本地，国内访问 Gradle 官方源 TLS 握手常失败）
        if (!isCi) {
            maven("https://maven.aliyun.com/repository/gradle-plugin") {
                name = "AliyunGradlePlugin"
            }
        }
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

//includeBuild("../DanmakuFlameMaster") {
//    dependencySubstitution {
//        substitute(module("com.github.naaammme:DanmakuFlameMaster"))
//            .using(project(":DanmakuFlameMaster"))
//    }
//}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // 阿里云镜像优先（仅本地）
        if (!isCi) {
            maven("https://maven.aliyun.com/repository/google") {
                name = "AliyunGoogle"
                content { includeGroupByRegex("com\\.android.*"); includeGroupByRegex("com\\.google.*"); includeGroupByRegex("androidx.*") }
            }
            maven("https://maven.aliyun.com/repository/central") {
                name = "AliyunCentral"
            }
            maven("https://maven.aliyun.com/repository/public") {
                name = "AliyunPublic"
            }
        }
        google()
        mavenCentral()
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.naaammme")
            }
        }
    }
}

rootProject.name = "bbspace"
include(":app")

// Infra 层
include(":infra:protobuf")
include(":infra:crypto")
include(":infra:network-http")
include(":infra:network-web")
include(":infra:network-grpc")
include(":infra:coldstart")
include(":infra:player")

// Core 层
include(":core:model")
include(":core:common")
include(":core:auth")
include(":core:article")
include(":core:comment")
include(":core:danmaku")
include(":core:download")
include(":core:dynamic")
include(":core:feed")
include(":core:favorite")
include(":core:history")
include(":core:im")
include(":core:listen")
include(":core:live")
include(":core:published")
include(":core:search")
include(":core:settings")
include(":core:space")
include(":core:video")
include(":core:designsystem")
include(":core:navigation")

// Feature 层
include(":feature:home")
include(":feature:video")
include(":feature:comment")
include(":feature:dynamic")
include(":feature:search")
include(":feature:space")
include(":feature:user")
include(":feature:auth")
include(":feature:settings")
include(":feature:bbspace")
include(":feature:live")
include(":feature:history")
include(":feature:favorite")
include(":feature:download")
include(":feature:webview")
include(":feature:listen")
include(":feature:im")

