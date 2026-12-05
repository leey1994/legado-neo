plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "io.legado.neo"
    compileSdk = 34

    defaultConfig {
        applicationId = "io.legado.neo"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "0.2.0-alpha03"
        resourceConfigurations += listOf("zh", "zh-rCN", "en")
        vectorDrawables.useSupportLibrary = true
    }

    /** 自签：keystore 以 base64 放仓库，CI 解码后用 -PneoStoreFile 传入。 */
    signingConfigs {
        create("release") {
            val storePath = providers.gradleProperty("neoStoreFile").orNull
            if (storePath != null && file(storePath).exists()) {
                storeFile = file(storePath)
                storePassword = providers.gradleProperty("neoStorePassword").orNull
                keyAlias = providers.gradleProperty("neoKeyAlias").orNull
                keyPassword = providers.gradleProperty("neoKeyPassword").orNull
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    sourceSets {
        // 设计系统资源直接引用仓库根目录下的 android/design-system/res
        getByName("main").res.srcDirs("src/main/res", "../android/design-system/res")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources.excludes += setOf(
            "META-INF/*.kotlin_module",
            "META-INF/DEPENDENCIES",
            "META-INF/LICENSE",
            "META-INF/LICENSE.txt",
            "META-INF/NOTICE",
            "META-INF/NOTICE.txt",
            "META-INF/MANIFEST.MF"
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.splashscreen)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.coroutines.android)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.okhttp)
    implementation(libs.jsoup)
    implementation(libs.gson)
    implementation(libs.coil)
    // 书源规则里的 @js: / {{ }} 需要 JS 引擎；Rhino 纯 Java、可解释执行
    implementation("org.mozilla:rhino:1.7.14")

    testImplementation(libs.junit4)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.okhttp)
    testImplementation(libs.jsoup)
    testImplementation(libs.gson)
    testImplementation("org.mozilla:rhino:1.7.14")
}
