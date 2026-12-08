package com.example.lastbite.data.repository

import com.example.lastbite.data.model.Product
import com.example.lastbite.data.remote.RetrofitClient
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.example.lastbite.data.model.ProductCreateRequest
import okhttp3.MultipartBody
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

class ProductRepository {
    suspend fun getImages(id: Long): Result<List<com.example.lastbite.data.model.ProductImage>> = request { RetrofitClient.apiService.getProductImages(id) }

    suspend fun deleteImage(id: Long, imageId: Long): Result<Unit> {
        return try {
            val response = RetrofitClient.apiService.deleteProductImage(id, imageId)
            if (response.isSuccessful) Result.success(Unit)
            else Result.failure(IllegalStateException(errorMessage(response)))
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    suspend fun getMyProduct(id: Long): Result<Product> = request { RetrofitClient.apiService.getMyProduct(id) }
    suspend fun updateProduct(id: Long, data: com.example.lastbite.data.model.ProductUpdateRequest): Result<Product> = request { RetrofitClient.apiService.updateProduct(id, data) }

    suspend fun getMyProducts(): Result<List<Product>> = request { RetrofitClient.apiService.getMyProducts() }

    suspend fun hideProduct(productId: Long): Result<Unit> {
        return try {
            val response = RetrofitClient.apiService.hideProduct(productId)
            if (response.isSuccessful) Result.success(Unit)
            else Result.failure(IllegalStateException(errorMessage(response)))
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    private fun errorMessage(response: Response<*>): String {
        val detail = try {
            com.google.gson.JsonParser.parseString(response.errorBody()?.string().orEmpty()).asJsonObject.get("message")?.asString
        } catch (e: Exception) { null }
        return detail?.takeIf { it.isNotBlank() } ?: "서버 요청 실패 (${response.code()})"
    }


    // 카테고리 목록 조회
    suspend fun getCategories(): Result<JsonArray> {

        return request {
            RetrofitClient.apiService.getCategories()
        }
    }

    // 상품 목록 조회
    suspend fun getProducts(
        latitude: Double? = null,
        longitude: Double? = null,
        radiusKm: Double? = null,
        category: String? = null,
        keyword: String? = null,
        sort: String? = null

    ): Result<List<Product>> {

        return request {

            RetrofitClient.apiService.getProducts(
                latitude = latitude,
                longitude = longitude,
                radiusKm = radiusKm,
                category = category,
                keyword = keyword,
                sort = sort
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

    suspend fun createProduct(data: ProductCreateRequest): Result<Product> = request { RetrofitClient.apiService.createProduct(data) }

    suspend fun uploadImage(productId: Long, file: MultipartBody.Part): Result<JsonObject> = request { RetrofitClient.apiService.uploadProductImage(productId, file) }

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

                val message = when (response.code()) {

                    400 -> "잘못된 요청입니다."

                    401 -> "로그인이 필요합니다."

                    403 -> "접근 권한이 없습니다."

                    404 -> "요청한 정보를 찾을 수 없습니다."

                    429 -> "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."

                    500, 502, 503, 504 ->
                        "서버에 문제가 발생했습니다."

                    else ->
                        "서버 요청 실패 (${response.code()})"
                }

                Result.failure(
                    IllegalStateException(errorMessage(response))
                )
            }

        } catch (e: CancellationException) {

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