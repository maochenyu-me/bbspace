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
        // CI 构建时由 build-fork 工作流从 secrets.UPDATE_CHECK_TOKEN 读出并通过 -PGITHUB_TOKEN 传入
        // 本地 debug 无 Token 时为空串，AppUpdateChecker 自动退回裸请求
        val githubToken = (project.findProperty("GITHUB_TOKEN") as String?)
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: System.getenv("GITHUB_TOKEN")?.trim()?.takeIf(String::isNotBlank)
            ?: ""
        // 二改修复：buildConfigField 第三参数是要写进 Java 字符串字面量的「原始内容」，
        // 必须把 \ " 及换行等字符转义为合法 Java 转义序列，否则生成非法转义导致编译失败
        // （此前误用 \"\$githubToken\"，反斜杠与 secret 掩码混入值里触发 illegal escape character）
        val javaEscapedToken = githubToken
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\r", "\\r")
            .replace("\n", "\\n")
        buildConfigField("String", "GITHUB_TOKEN", "\"$javaEscapedToken\"")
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
