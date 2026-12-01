package com.example.lastbite.data.model

data class Product(
    val id: Long,
    val storeId: Long,
    val storeName: String,
    val name: String,
    val description: String,
    val category: String,
    val originalPrice: Int,
    val discountPrice: Int,
    val stock: Int,
    val deadline: String,
    val imageUrl: String?
) {
    val discountRate: Int
        get() = if (originalPrice > 0) {
            ((originalPrice - discountPrice) * 100) / originalPrice
        } else {
            0
        }
}