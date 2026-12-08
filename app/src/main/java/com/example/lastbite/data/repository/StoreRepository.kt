package com.example.lastbite.data.repository

import android.content.Context
import com.example.lastbite.data.model.AddressResponse
import com.example.lastbite.data.model.Store
import com.example.lastbite.data.model.StoreRequest
import com.example.lastbite.data.remote.RetrofitClient
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

class StoreRepository(context: Context) {

    init {
        RetrofitClient.initialize(context.applicationContext)
    }

    private val apiService
        get() = RetrofitClient.apiService

    // 내 매장 목록 조회
    suspend fun getMyStores(): Result<List<Store>> =
        request {
            apiService.getMyStores()
        }

    // 매장 상세 조회
    suspend fun getStore(
        storeId: Long
    ): Result<Store> =
        request {
            apiService.getStore(storeId)
        }

    // 매장 등록
    suspend fun createStore(
        storeRequest: StoreRequest
    ): Result<Store> =
        request {
            apiService.createStore(storeRequest)
        }

    // 매장 수정
    suspend fun updateStore(
        storeId: Long,
        storeRequest: StoreRequest
    ): Result<Store> =
        request {
            apiService.updateStore(storeId, storeRequest)
        }

    // 매장 비활성화
    suspend fun deactivateStore(
        storeId: Long
    ): Result<Unit> = withContext(Dispatchers.IO) {

        try {
            val response = apiService.deactivateStore(storeId)

            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(createApiException(response))
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: IOException) {
            Result.failure(
                Exception("서버에 연결할 수 없습니다.", e)
            )

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 도로명 주소 검색
    suspend fun searchAddresses(
        keyword: String
    ): Result<List<AddressResponse>> {

        if (keyword.isBlank()) {
            return Result.failure(
                IllegalArgumentException("검색어를 입력해 주세요.")
            )
        }

        return request {
            apiService.searchAddresses(keyword.trim())
        }
    }

    // 현재 지도 영역 내 매장 조회
    suspend fun getMapStores(
        minLatitude: Double,
        maxLatitude: Double,
        minLongitude: Double,
        maxLongitude: Double
    ): Result<List<Store>> =
        request {
            apiService.getMapStores(
                minLatitude = minLatitude,
                maxLatitude = maxLatitude,
                minLongitude = minLongitude,
                maxLongitude = maxLongitude
            )
        }

    // 공통 API 요청 처리
    private suspend fun <T> request(
        apiCall: suspend () -> Response<T>
    ): Result<T> = withContext(Dispatchers.IO) {

        try {
            val response = apiCall()

            if (response.isSuccessful) {
                val body = response.body()

                if (body != null) {
                    Result.success(body)
                } else {
                    Result.failure(
                        Exception("서버 응답 데이터가 없습니다.")
                    )
                }

            } else {
                Result.failure(createApiException(response))
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: IOException) {
            Result.failure(
                Exception("서버에 연결할 수 없습니다.", e)
            )

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // API 오류 메시지 처리
    private fun createApiException(
        response: Response<*>
    ): StoreApiException {

        val message = runCatching {
            response.errorBody()
                ?.string()
                ?.let {
                    JsonParser.parseString(it)
                        .asJsonObject
                        .get("message")
                        ?.asString
                }
        }.getOrNull()

        val defaultMessage = when (response.code()) {
            400 -> "잘못된 요청입니다."
            401 -> "로그인이 필요합니다."
            403 -> "접근 권한이 없습니다."
            404 -> "요청한 정보를 찾을 수 없습니다."
            409 -> "현재 상태에서는 처리할 수 없습니다."
            429 -> "잠시 후 다시 시도해 주세요."
            else -> "서버 요청에 실패했습니다."
        }

        return StoreApiException(
            statusCode = response.code(),
            message = message
                ?.takeIf { it.isNotBlank() }
                ?: defaultMessage
        )
    }
}

class StoreApiException(
    val statusCode: Int,
    message: String
) : Exception(message)