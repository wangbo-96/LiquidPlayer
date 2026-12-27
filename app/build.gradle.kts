import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

// 解析目标 ABI：优先读取命令行 -PtargetAbi，其次读取 local.properties 中的 target.abi；
// 未显式指定时默认仅打包 arm64-v8a，避免无意义的多架构原生解码库体积膨胀。
fun resolveTargetAbis(): List<String> {
    val cliAbi = providers.gradleProperty("targetAbi").orNull?.trim().orEmpty()
    val localAbi = run {
        val localFile = rootProject.file("local.properties")
        if (!localFile.exists()) {
            ""
        } else {
            val props = Properties()
            localFile.inputStream().use { props.load(it) }
            props.getProperty("target.abi")?.trim().orEmpty()
        }
    }
    val raw = cliAbi.ifEmpty { localAbi }.ifEmpty { "arm64-v8a" }
    if (raw.equals("all", ignoreCase = true)) {
        return listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
    }
    return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("arm64-v8a") }
}

val enabledAbis = resolveTargetAbis()

android {
    namespace = "com.github.wangbo96.liquidplayer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.github.wangbo96.liquidplayer"
        minSdk = 24
        targetSdk = 35
        versionCode = 10202
        versionName = "1.2.2"

        // GitHub Releases 自更新清单地址（指向最新正式版的 update.json）
        buildConfigField(
            "String",
            "UPDATE_MANIFEST_URL",
            "\"https://github.com/wangbo-96/LiquidPlayer/releases/latest/download/update.json\""
        )

        // 仅保留目标 ABI 的 FFmpeg / libass 等原生动态库
        ndk {
            abiFilters += enabledAbis
        }

        // 导出 Room 数据库 Schema 路径，便于后续版本升级迁移核查
        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
            arg("room.incremental", "true")
        }
    }

    signingConfigs {
        val signingFile = rootProject.file("signing.properties")
        if (signingFile.exists()) {
            create("release") {
                val props = Properties().apply {
                    signingFile.inputStream().use(::load)
                }
                val keystoreName = props.getProperty("keystore.file")
                    ?.takeIf { it.isNotBlank() }
                    ?: "release.keystore"
                storeFile = rootProject.file(keystoreName)
                storePassword = props.getProperty("keystore.password")
                keyAlias = props.getProperty("key.alias")
                keyPassword = props.getProperty("key.password")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        create("fastRelease") {
            // 日常真机调试专用的高性能快装包：保持 Release 级流畅度与同签名，跳过耗时的 R8 压缩与资源裁剪
            initWith(getByName("release"))
            isDebuggable = false
            isMinifyEnabled = false
            isShrinkResources = false
            matchingFallbacks += listOf("release")
        }
        debug {
            versionNameSuffix = ".debug"
        }
    }

    lint {
        // 发版打包时跳过耗时的 lintVital 静态检查，需要时手动运行 gradlew lint
        checkReleaseBuilds = false
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "DebugProbesKt.bin"
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":design"))

    // Kotlin 协程与序列化
    implementation(libs.kotlin.coroutines.core)
    implementation(libs.kotlin.coroutines.android)
    implementation(libs.kotlin.serialization.json)

    // AndroidX 基础与生命周期
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.documentfile)

    // Jetpack Compose 与缩略图
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.kyant.backdrop)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)

    // Media3 播放引擎 + NextLib FFmpeg / libass / MediaInfo 扩展
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)
    implementation(libs.media3.common)
    implementation(libs.media3.datasource)
    implementation(libs.media3.extractor)
    implementation(libs.nextlib.media3ext)
    implementation(libs.nextlib.mediainfo)

    // Room 数据库（KSP）与 DataStore 偏好设置
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    // 私密视频保险箱生物识别（指纹/面容）
    implementation(libs.androidx.biometric)

    debugImplementation(libs.compose.ui.tooling)

    // 本地 JVM 单元测试
    testImplementation(libs.junit)
    testImplementation(libs.kotlin.coroutines.test)
}
