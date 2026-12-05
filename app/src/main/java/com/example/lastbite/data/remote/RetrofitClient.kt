
package com.example.lastbite.data.remote

import com.example.lastbite.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    // 서버 주소 설정 여부
    val isConfigured: Boolean
        get() = BuildConfig.BASE_URL.isNotBlank()

    // HTTP 클라이언트
    private val okHttpClient: OkHttpClient by lazy {

        OkHttpClient.Builder()

            .connectTimeout(15, TimeUnit.SECONDS)

            .readTimeout(30, TimeUnit.SECONDS)

            .writeTimeout(30, TimeUnit.SECONDS)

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
