package com.example.lastbite.data.model

data class ReservationCreateRequest(val productId: Long, val quantity: Int)

data class Reservation(
    val reservationId: Long,
    val reservationNumber: String,
    val memberId: Long,
    val memberName: String,
    val productId: Long,
    val productName: String,
    val storeId: Long,
    val storeName: String,
    val storeAddress: String,
    val storeDetailAddress: String?,
    val storePhone: String,
    val quantity: Int,
    val unitPrice: Int,
    val totalPrice: Int,
    val status: String,
    val pickupStatus: String?,
    val imageUrl: String?,
    val deadline: String,
    val pickupStartAt: String,
    val pickupEndAt: String,
    val reservedAt: String,
    val cancelledAt: String?,
    val pickedUpAt: String?,
    val updatedAt: String
)
