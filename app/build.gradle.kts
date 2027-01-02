plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// 签名参数：本地缺省时用默认值图方便；CI 里构建 Release 时缺失直接报错，避免静默用错密码
fun signingEnv(name: String, fallback: String): String {
    System.getenv(name)?.takeIf { it.isNotBlank() }?.let { return it }
    val buildingRelease = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
    if (System.getenv("CI") == "true" && buildingRelease) {
        error("CI 构建 Release 缺少环境变量 $name（请在仓库 Secrets 里配置）")
    }
    return fallback
}

// -PfastRelease=true：跳过 R8 混淆与资源压缩，构建快很多，代价是 APK 变大、无混淆
val fastRelease: Boolean = (project.findProperty("fastRelease") as String?)?.toBoolean() ?: false

val storePass: String = signingEnv("KEYSTORE_PASSWORD", "mtfm123456")
val aliasName: String = System.getenv("KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "mtfm"
val keyPass: String = signingEnv("KEY_PASSWORD", "mtfm123456")

android {
    namespace = "com.ertyu"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "com.ertyu"
        minSdk = 26
        targetSdk = 28

        versionCode = (project.findProperty("appVersionCode") as String?)?.toInt() ?: 1
        versionName = (project.findProperty("appVersionName") as String?) ?: "0.1.0"

        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("mtfm") {
            storeFile = rootProject.file("keystore/mtfm.jks")
            storePassword = storePass
            keyAlias = aliasName
            keyPassword = keyPass
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
        getByName("release") {
            // 默认走 R8 混淆 + 资源压缩；CI 里可用 -PfastRelease=true 跳过（约省 70~80s，APK 变大）
            isMinifyEnabled = !fastRelease
            isShrinkResources = !fastRelease
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("mtfm")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
        disable += setOf("LintError")
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES", "META-INF/LICENSE", "META-INF/LICENSE.txt",
                "META-INF/LICENSE.md", "META-INF/NOTICE", "META-INF/NOTICE.txt",
                "META-INF/NOTICE.md", "META-INF/INDEX.LIST", "META-INF/*.kotlin_module",
                "META-INF/versions/**", "kotlin/**", "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json"
            )
        }
        // 需要把 lib7zz.so / libc++_shared.so 解压到 nativeLibraryDir 才能 exec（Android 10+ 只允许从 lib 目录执行）
        jniLibs { useLegacyPackaging = true }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // AndroidX 基础
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // 压缩与解压
    implementation(libs.commons.compress)
    implementation(libs.xz)
    implementation(libs.zstd.jni)
    implementation(libs.junrar)
    implementation(libs.zip4j)

    // 签名与安装
    implementation(libs.apksig)

    // 网络与服务器
    implementation(libs.ftpserver.core)
    implementation(libs.smbj)
    implementation(libs.jsch)
    implementation(libs.commons.net)

    // 实时扫码 (CameraX)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // 权限管理
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    // 媒体播放 (Media3)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)

    // APK 与 DEX 处理工具
    implementation(libs.arsc.lib)
    implementation(libs.smali)
    implementation(libs.smali.baksmali)
    implementation(libs.smali.dexlib2)

    // EXIF 图片信息提取
    implementation(libs.androidx.exifinterface)

    // 后台定时同步（WorkManager）
    implementation(libs.androidx.work.runtime)

    // 大文本编辑器（sora-editor：按行虚拟渲染，内存远低于整段 Compose 文本控件）
    implementation(libs.sora.editor)

    // 二维码生成与解析
    implementation(libs.zxing.core)
}
