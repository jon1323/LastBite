package com.example.lastbite.data.remote

import android.content.Context
import com.example.lastbite.BuildConfig
import com.example.lastbite.data.local.SessionManager
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    @Volatile
    private var sessionManager: SessionManager? = null

    // SessionManager 초기화
    fun initialize(context: Context) {

        sessionManager = SessionManager(
            context.applicationContext
        )
    }

    // 서버 주소 설정 여부
    val isConfigured: Boolean
        get() = BuildConfig.BASE_URL.isNotBlank()

    // HTTP 클라이언트
    private val okHttpClient: OkHttpClient by lazy {

        OkHttpClient.Builder()

            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)

            // 인증 토큰 자동 추가
            .addInterceptor { chain ->

                val originalRequest = chain.request()

                val path = originalRequest.url.encodedPath

                val isAuthRequest =
                    path == "/api/auth/login" ||
                            path == "/api/auth/signup"

                val token = if (isAuthRequest) {
                    null
                } else {
                    sessionManager?.getAccessToken()
                }

                val request = if (!token.isNullOrBlank()) {

                    originalRequest.newBuilder()
                        .header(
                            "Authorization",
                            "Bearer $token"
                        )
                        .build()

                } else {

                    originalRequest
                }

                chain.proceed(request)
            }

            // 인증 정보가 다른 주소로 전달되지 않도록 설정
            .followRedirects(false)
            .followSslRedirects(false)

            .build()
    }

    // Retrofit 객체
    private val retrofit: Retrofit by lazy {

        val baseUrl = BuildConfig.BASE_URL.trim()

        check(baseUrl.isNotBlank()) {
            "서버 주소가 설정되지 않았습니다."
        }

        require(baseUrl.startsWith("https://")) {
            "HTTPS 서버 주소를 사용해야 합니다."
        }

        Retrofit.Builder()

            .baseUrl(
                baseUrl.trimEnd('/') + "/"
            )

            .client(okHttpClient)

            .addConverterFactory(
                GsonConverterFactory.create()
            )

            .build()
    }

    // API 인터페이스
    val apiService: ApiService by lazy {

        retrofit.create(ApiService::class.java)
    }
}