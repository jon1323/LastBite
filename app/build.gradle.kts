import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// local.properties 설정 불러오기
val localProperties = Properties().apply {
    val propertiesFile = rootProject.file("local.properties")

    if (propertiesFile.exists()) {
        propertiesFile.inputStream().use {
            load(it)
        }
    }
}

// Spring Boot API 서버 주소
val lastBiteApiUrl =
    localProperties.getProperty("LASTBITE_API_URL", "").trim()

// 카카오맵 JavaScript 키
val kakaoJavascriptKey =
    localProperties.getProperty(
        "KAKAO_JAVASCRIPT_KEY", ""
    ).trim()

android {

    namespace = "com.example.lastbite"
    compileSdk = 36

    defaultConfig {

        applicationId = "com.example.lastbite"

        minSdk = 24
        targetSdk = 36

        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"

        // 카카오맵 앱 키 설정
        buildConfigField(
            "String",
            "KAKAO_JAVASCRIPT_KEY",
            "\"$kakaoJavascriptKey\""
        )

        // API 서버 주소 설정
        buildConfigField(
            "String",
            "BASE_URL",
            "\"$lastBiteApiUrl\""
        )
    }

    // BuildConfig 사용 활성화
    buildFeatures {
        buildConfig = true
    }

    buildTypes {

        release {

            isMinifyEnabled = false

            proguardFiles(
                getDefaultProguardFile(
                    "proguard-android-optimize.txt"
                ),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {

        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }
}

dependencies {

    // ========================================
    // Android 기본 라이브러리
    // ========================================

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)

    // ========================================
    // REST API 및 서버 통신
    // ========================================

    implementation("com.squareup.retrofit2:retrofit:2.11.0")

    implementation("com.squareup.retrofit2:converter-gson:2.11.0")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // ========================================
    // 비동기 처리 및 생명주기 관리
    // ========================================

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")

    // ========================================
    // 상품 목록 및 이미지 출력
    // ========================================

    implementation("androidx.recyclerview:recyclerview:1.3.2")

    implementation("com.github.bumptech.glide:glide:4.16.0")

    // ========================================
    // GPS 기반 위치 조회
    // ========================================

    implementation("com.google.android.gms:play-services-location:21.3.0")


    // ========================================
    // 테스트 라이브러리
    // ========================================

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)

    androidTestImplementation(libs.androidx.espresso.core)

    implementation("com.google.zxing:core:3.5.3")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
