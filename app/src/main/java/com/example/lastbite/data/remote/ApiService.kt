package com.example.lastbite.data.remote

import com.example.lastbite.data.model.LoginRequest
import com.example.lastbite.data.model.LoginResponse
import com.example.lastbite.data.model.MemberResponse
import com.example.lastbite.data.model.Product
import com.example.lastbite.data.model.SignupRequest
import com.example.lastbite.data.model.SignupResponse
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.example.lastbite.data.model.ProductCreateRequest
import com.example.lastbite.data.model.Store
import com.example.lastbite.data.model.StoreRequest
import com.example.lastbite.data.model.AddressResponse
import okhttp3.MultipartBody
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.PUT
import retrofit2.http.DELETE
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @retrofit2.http.PATCH("api/members/me")
    suspend fun updateMyInfo(@Body request: JsonObject): Response<MemberResponse>

    @retrofit2.http.PATCH("api/members/me/password")
    suspend fun changePassword(@Body request: JsonObject): Response<Unit>

    @POST("api/pickups/verify")
    suspend fun verifyPickupQr(@Body request: JsonObject): Response<JsonObject>

    @POST("api/pickups/{reservationId}/complete")
    suspend fun completePickupQr(@Path("reservationId") id: Long, @Body request: JsonObject): Response<JsonObject>

    @POST("api/pickups/{reservationId}/qr")
    suspend fun issuePickupQr(@Path("reservationId") id: Long): Response<JsonObject>

    @POST("api/pickups/{reservationId}/manual-complete")
    suspend fun completePickupManually(@Path("reservationId") id: Long): Response<JsonObject>

    @GET("api/reservations/seller")
    suspend fun getSellerReservations(@Query("status") status: String? = null): Response<List<com.example.lastbite.data.model.Reservation>>

    @GET("api/reservations/seller/{reservationId}")
    suspend fun getSellerReservation(@Path("reservationId") id: Long): Response<com.example.lastbite.data.model.Reservation>

    @GET("api/reservations/me")
    suspend fun getMyReservations(@Query("status") status: String? = null): Response<List<com.example.lastbite.data.model.Reservation>>

    @GET("api/reservations/me/{reservationId}")
    suspend fun getMyReservation(@Path("reservationId") id: Long): Response<com.example.lastbite.data.model.Reservation>

    @retrofit2.http.PATCH("api/reservations/{reservationId}/cancel")
    suspend fun cancelReservation(@Path("reservationId") id: Long): Response<com.example.lastbite.data.model.Reservation>

    @POST("api/reservations")
    suspend fun createReservation(@Body request: com.example.lastbite.data.model.ReservationCreateRequest): Response<com.example.lastbite.data.model.Reservation>

    @GET("api/products/{productId}/images")
    suspend fun getProductImages(@Path("productId") productId: Long): Response<List<com.example.lastbite.data.model.ProductImage>>

    @DELETE("api/products/{productId}/images/{imageId}")
    suspend fun deleteProductImage(@Path("productId") productId: Long, @Path("imageId") imageId: Long): Response<Unit>

    @GET("api/products/me/{productId}")
    suspend fun getMyProduct(@Path("productId") productId: Long): Response<Product>

    @PUT("api/products/{productId}")
    suspend fun updateProduct(@Path("productId") productId: Long, @Body data: com.example.lastbite.data.model.ProductUpdateRequest): Response<Product>

    @GET("api/products/me")
    suspend fun getMyProducts(): Response<List<Product>>

    @DELETE("api/products/{productId}")
    suspend fun hideProduct(@Path("productId") productId: Long): Response<Unit>


    // ==============================
    // 회원 인증 API
    // ==============================

    // 회원가입
    @POST("api/auth/signup")
    suspend fun signup(
        @Body request: SignupRequest
    ): Response<SignupResponse>

    // 로그인
    @POST("api/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<LoginResponse>

    // 로그인 회원 정보 조회
    @GET("api/members/me")
    suspend fun getMyInfo(): Response<MemberResponse>


    // ==============================
    // 카테고리 API
    // ==============================

    @GET("api/categories")
    suspend fun getCategories(): Response<JsonArray>


    // ==============================
    // 상품 조회 API
    // ==============================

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
        keyword: String? = null,

        @Query("sort")
        sort: String? = null

    ): Response<List<Product>>


    // 상품 상세 조회
    @GET("api/products/{productId}")
    suspend fun getProductDetail(

        @Path("productId")
        productId: Long

    ): Response<Product>


    // 매장별 상품 조회
    @GET("api/stores/{storeId}/products")
    suspend fun getStoreProducts(

        @Path("storeId")
        storeId: Long

    ): Response<List<Product>>
    @POST("api/products")
    suspend fun createProduct(@Body request: ProductCreateRequest): Response<Product>

    @Multipart
    @POST("api/products/{productId}/images")
    suspend fun uploadProductImage(@Path("productId") productId: Long, @Part file: MultipartBody.Part): Response<JsonObject>

    @GET("api/stores/me")
    suspend fun getMyStores(): Response<List<Store>>
    @GET("api/stores/{storeId}")
    suspend fun getStore(@Path("storeId") storeId: Long): Response<Store>
    @POST("api/stores")
    suspend fun createStore(@Body request: StoreRequest): Response<Store>
    @PUT("api/stores/{storeId}")
    suspend fun updateStore(@Path("storeId") storeId: Long, @Body request: StoreRequest): Response<Store>
    @DELETE("api/stores/{storeId}")
    suspend fun deactivateStore(@Path("storeId") storeId: Long): Response<Unit>
    @GET("api/stores/addresses")
    suspend fun searchAddresses(@Query("keyword") keyword: String): Response<List<AddressResponse>>
    @GET("api/stores/map")
    suspend fun getMapStores(@Query("minLatitude") minLatitude: Double, @Query("maxLatitude") maxLatitude: Double, @Query("minLongitude") minLongitude: Double, @Query("maxLongitude") maxLongitude: Double): Response<List<Store>>
}
