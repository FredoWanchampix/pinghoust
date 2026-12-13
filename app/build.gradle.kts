plugins {
    alias(libs.plugins.agp.app)
}

android {
    namespace = "com.pinghoust"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pinghoust"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.0.0.1"
    }

    // Подпись CI-ключом, чтобы APK из сборки можно было установить.
    signingConfigs {
        create("ci") {
            storeFile = file("ci-release.jks")
            storePassword = "pinghoust"
            keyAlias = "pinghoust"
            keyPassword = "pinghoust"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("ci")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    packaging {
        resources {
            merges += "META-INF/xposed/*"
            excludes += "**"
        }
    }
}

dependencies {
    compileOnly(libs.libxposed.api)
    implementation(libs.libxposed.service)
    implementation(libs.material)
    implementation(libs.recyclerview)
    implementation(libs.annotation)
    implementation(libs.appcompat)
}
