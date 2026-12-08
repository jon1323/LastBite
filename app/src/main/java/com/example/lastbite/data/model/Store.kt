package com.example.lastbite.data.model

data class Store(
    val storeId: Long,
    val name: String,
    val description: String?,
    val address: String,
    val detailAddress: String?,
    val latitude: Double,
    val longitude: Double,
    val phone: String,
    val status: String,
    val createdAt: String,
    val updatedAt: String,
    val availableProductCount: Long? = null,
    val availableStock: Long? = null
)

data class StoreRequest(
    val name: String,
    val description: String?,
    val address: String,
    val detailAddress: String?,
    val phone: String
)

data class AddressResponse(
    val roadAddress: String,
    val jibunAddress: String?,
    val zipCode: String?,
    val buildingName: String?,
    val admCd: String,
    val rnMgtSn: String,
    val bdMgtSn: String,
    val udrtYn: String,
    val buldMnnm: String,
    val buldSlno: String
)