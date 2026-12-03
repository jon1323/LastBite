
package com.example.lastbite.data.model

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

    val imageUrl: String?

) {

    // 실제 상품 가격을 기반으로 할인율 계산
    val discountRate: Int
        get() {

            if (originalPrice <= 0) {
                return 0
            }

            return (
                    (originalPrice - discountPrice).toDouble()
                            / originalPrice * 100
                    ).toInt().coerceIn(0, 100)
        }
}
