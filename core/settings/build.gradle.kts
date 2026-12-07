plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.naaammme.bbspace.core.settings"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 二改新增：GitHub Token 注入点（用于检查更新认证，规避未认证 60 次/小时限流）
        // 优先级：gradle property GITHUB_TOKEN > 环境变量 GITHUB_TOKEN > 空串
        // CI 构建时由 build-fork 工作流从 secrets.GITHUB_TOKEN 读出并通过 -PGITHUB_TOKEN 传入
        // 本地 debug 无 Token 时为空串，AppUpdateChecker 自动退回裸请求
        val githubToken = (project.findProperty("GITHUB_TOKEN") as String?)
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: System.getenv("GITHUB_TOKEN")?.trim()?.takeIf(String::isNotBlank)
            ?: ""
        // 注意 \$ 转义：让 $githubToken 保留到 Kotlin 字符串模板阶段，避免被 Gradle 先插值
        buildConfigField("String", "GITHUB_TOKEN", "\"\\$githubToken\"")
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:model"))

    implementation(project(":core:common"))
    // 二改新增：备份功能需要读取账号登录态（AuthStore）
    implementation(project(":core:auth"))

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.datastore.preferences)
    implementation(libs.okhttp)
    implementation(libs.androidx.core.ktx)
}
