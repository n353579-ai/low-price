import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.nunppong.alert"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nunppong.alert"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    // 저장소에 고정된 디버그 키스토어: 매 빌드마다 서명이 같아서 APK를 덮어 설치(업데이트)할 수 있다.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    // 스토어 업로드용 키: 저장소에 넣지 않고 키 파일 정보(keystore.properties)를 밖에서 읽는다.
    // 위치: 환경변수 NUNPPONG_KEYSTORE_PROPS 또는 C:/app/nunppong-keys/keystore.properties. 없으면 서명 없이 빌드.
    val keyProps = Properties().apply {
        val p = System.getenv("NUNPPONG_KEYSTORE_PROPS") ?: "C:/app/nunppong-keys/keystore.properties"
        val f = file(p)
        if (f.exists()) f.inputStream().use { load(it) }
    }
    if (keyProps.getProperty("storeFile") != null) {
        signingConfigs.create("upload") {
            storeFile = file(keyProps.getProperty("storeFile"))
            storePassword = keyProps.getProperty("storePassword")
            keyAlias = keyProps.getProperty("keyAlias")
            keyPassword = keyProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("upload")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    // play-services-location 이 딸고 들어오는 fragment 1.1.0 이 오래됐다는 구글 플레이 권고라서 최신으로 고정
    implementation("androidx.fragment:fragment:1.8.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation("junit:junit:4.13.2")
}
