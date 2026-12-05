
package com.example.lastbite.data.repository

import com.example.lastbite.data.model.Product
import com.example.lastbite.data.remote.RetrofitClient
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

class ProductRepository {

    // 상품 목록 조회
    suspend fun getProducts(

        latitude: Double? = null,

        longitude: Double? = null,

        radiusKm: Double? = null,

        category: String? = null,

        keyword: String? = null

    ): Result<List<Product>> {

        return request {

            RetrofitClient.apiService.getProducts(

                latitude = latitude,

                longitude = longitude,

                radiusKm = radiusKm,

                category = category,

                keyword = keyword
            )
        }
    }

    // 상품 상세 조회
    suspend fun getProductDetail(
        productId: Long
    ): Result<Product> {

        return request {

            RetrofitClient.apiService
                .getProductDetail(productId)
        }
    }

    // 매장별 상품 조회
    suspend fun getStoreProducts(
        storeId: Long
    ): Result<List<Product>> {

        return request {

            RetrofitClient.apiService
                .getStoreProducts(storeId)
        }
    }

    // 공통 API 응답 및 오류 처리
    private suspend fun <T : Any> request(

        apiCall: suspend () -> Response<T>

    ): Result<T> {

        if (!RetrofitClient.isConfigured) {

            return Result.failure(
                IllegalStateException(
                    "서버 주소가 설정되지 않았습니다."
                )
            )
        }

        return try {

            val response = apiCall()

            if (response.isSuccessful) {

                val body = response.body()

                if (body != null) {

                    Result.success(body)

                } else {

                    Result.failure(
                        IllegalStateException(
                            "서버 응답 데이터가 없습니다."
                        )
                    )
                }

            } else {

                Result.failure(
                    IllegalStateException(
                        "서버 요청 실패 (${response.code()})"
                    )
                )
            }

        } catch (e: CancellationException) {

            // 화면 종료 등에 따른 작업 취소 유지
            throw e

        } catch (e: IOException) {

            Result.failure(
                IOException(
                    "서버에 연결할 수 없습니다. " +
                            "네트워크 상태를 확인해 주세요.",
                    e
                )
            )

        } catch (e: Exception) {

            Result.failure(e)
        }
    }
}
