import java.text.SimpleDateFormat
import java.util.Date
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

/* ============================================================
 * 版本号：versionCode = YYMMDD × 100 + 当天序号
 *   versionName 读 version.properties（唯一来源）
 *   需要固定：-PversionCode=26120801；当天第二版：-PbuildSeq=2
 * ============================================================ */
val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val versionNameProp = versionProps.getProperty("versionName", "6.0")
val dateCode = SimpleDateFormat("yyMMdd").format(Date()).toInt()
val seqCode = (project.findProperty("buildSeq") ?: "1").toString().toInt()
val autoVersionCode = (project.findProperty("versionCode") ?: (dateCode * 100 + seqCode).toString()).toString().toInt()

android {
    namespace = "com.aliboder.classwidget"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aliboder.classwidget"
        minSdk = 31
        targetSdk = 34
        versionCode = autoVersionCode
        versionName = versionNameProp
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        abortOnError = false
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        // 压缩发布包内的 DEX，保持调试构建的打包方式。
        variant.packaging.dex.useLegacyPackaging.set(true)
    }
}

dependencies {
    implementation(libs.androidx.recyclerview)
    testImplementation(libs.junit)
    // JVM 单测里 android 自带的 org.json 是桩，这里给真实实现
    testImplementation(libs.orgjson)
}
