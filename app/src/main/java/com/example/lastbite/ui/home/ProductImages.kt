package com.example.lastbite.ui.home
import com.example.lastbite.R
internal object ProductImages {
    fun source(id: Long, url: String? = null): Any = url?.takeIf { it.isNotBlank() } ?: when(id) {
        1L -> R.drawable.eh_real_food_1
        2L -> R.drawable.eh_real_food_2
        3L -> R.drawable.eh_real_food_3
        4L -> R.drawable.eh_real_food_4
        5L -> R.drawable.eh_real_food_5
        6L -> R.drawable.eh_real_food_6
        7L -> R.drawable.eh_real_food_7
        8L -> R.drawable.eh_real_food_8
        9L -> R.drawable.eh_real_food_9
        10L -> R.drawable.eh_real_food_10
        11L -> R.drawable.eh_real_food_11
        12L -> R.drawable.eh_real_food_12
        13L -> R.drawable.eh_real_food_13
        14L -> R.drawable.eh_real_food_14
        15L -> R.drawable.eh_real_food_15
        16L -> R.drawable.eh_real_food_16
        17L -> R.drawable.eh_real_food_17
        18L -> R.drawable.eh_real_food_18
        19L -> R.drawable.eh_real_food_19
        20L -> R.drawable.eh_real_food_20
        else -> R.drawable.ic_product_placeholder
    }
}
