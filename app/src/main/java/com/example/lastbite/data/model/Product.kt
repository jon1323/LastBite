package com.example.lastbite.data.model

import kotlin.math.roundToInt

data class Product(
    val id: Long,
    val storeId: Long,
    val storeName: String,
    val name: String,
    val category: String,
    val description: String,
    val originalPrice: Int,
    val discountPrice: Int,
    val stock: Int,
    val deadline: String,
    val imageUrl: String?,

    // 추가 상품 정보
    val categoryId: Long? = null,
    val pickupStartAt: String? = null,
    val pickupEndAt: String? = null,
    val status: String? = null,
    val imageUrls: List<String>? = null,
    val distanceKm: Double? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null

) {

    // 상품 할인율 계산
    val discountRate: Int
        get() {
            if (originalPrice <= 0) {
                return 0
            }

            return (
                    (originalPrice - discountPrice).toDouble()
                            / originalPrice * 100
                    ).roundToInt().coerceIn(0, 100)
        }
}

data class ProductCreateRequest(val storeId: Long, val categoryId: Long, val name: String, val description: String?, val originalPrice: Int, val discountPrice: Int, val stock: Int, val deadline: String)

data class ProductUpdateRequest(val categoryId: Long, val name: String, val description: String?, val originalPrice: Int, val discountPrice: Int, val stock: Int, val deadline: String)


data class ProductImage(val imageId: Long, val productId: Long, val imageUrl: String, val sortOrder: Int, val createdAt: String)
