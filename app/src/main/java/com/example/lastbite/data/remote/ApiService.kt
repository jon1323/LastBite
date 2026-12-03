
package com.example.lastbite.data.remote

import com.example.lastbite.data.model.Product
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // 판매 상품 목록 조회
    @GET("api/products")
    suspend fun getProducts(

        @Query("latitude")
        latitude: Double? = null,

        @Query("longitude")
        longitude: Double? = null,

        @Query("radiusKm")
        radiusKm: Double? = null,

        @Query("category")
        category: String? = null,

        @Query("keyword")
        keyword: String? = null

    ): Response<List<Product>>


    // 상품 상세 정보 조회
    @GET("api/products/{id}")
    suspend fun getProductDetail(

        @Path("id")
        productId: Long

    ): Response<Product>


    // 특정 매장의 상품 목록 조회
    @GET("api/stores/{id}/products")
    suspend fun getStoreProducts(

        @Path("id")
        storeId: Long

    ): Response<List<Product>>
}
