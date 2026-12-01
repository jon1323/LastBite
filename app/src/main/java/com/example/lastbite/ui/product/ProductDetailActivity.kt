
package com.example.lastbite.ui.product

import android.graphics.Paint
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.example.lastbite.R
import java.text.NumberFormat
import java.util.Locale

class ProductDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_product_detail)

        // 뒤로 가기
        val btnBack = findViewById<TextView>(R.id.btnBack)

        btnBack.setOnClickListener {
            finish()
        }

        // 화면 요소 연결
        val ivDetailImage =
            findViewById<ImageView>(R.id.ivDetailImage)

        val tvDetailCategory =
            findViewById<TextView>(R.id.tvDetailCategory)

        val tvDetailStoreName =
            findViewById<TextView>(R.id.tvDetailStoreName)

        val tvDetailProductName =
            findViewById<TextView>(R.id.tvDetailProductName)

        val tvDetailDiscountRate =
            findViewById<TextView>(R.id.tvDetailDiscountRate)

        val tvDetailDiscountPrice =
            findViewById<TextView>(R.id.tvDetailDiscountPrice)

        val tvDetailOriginalPrice =
            findViewById<TextView>(R.id.tvDetailOriginalPrice)

        val tvDetailDescription =
            findViewById<TextView>(R.id.tvDetailDescription)

        val tvDetailDeadline =
            findViewById<TextView>(R.id.tvDetailDeadline)

        val tvDetailStock =
            findViewById<TextView>(R.id.tvDetailStock)

        // 전달받은 상품 데이터
        val productName =
            intent.getStringExtra("productName") ?: "상품 정보 없음"

        val storeName =
            intent.getStringExtra("storeName") ?: "매장 정보 없음"

        val category =
            intent.getStringExtra("category") ?: "기타"

        val description =
            intent.getStringExtra("description") ?: "상품 설명이 없습니다."

        val deadline =
            intent.getStringExtra("deadline") ?: "정보 없음"

        val imageUrl =
            intent.getStringExtra("imageUrl")

        val originalPrice =
            intent.getIntExtra("originalPrice", 0)

        val discountPrice =
            intent.getIntExtra("discountPrice", 0)

        val stock =
            intent.getIntExtra("stock", 0)

        // 상품명 및 매장 정보 표시
        tvDetailProductName.text = productName
        tvDetailStoreName.text = storeName
        tvDetailCategory.text = category
        tvDetailDescription.text = description

        // 가격 표시
        val numberFormat =
            NumberFormat.getNumberInstance(Locale.KOREA)

        tvDetailDiscountPrice.text =
            "${numberFormat.format(discountPrice)}원"

        tvDetailOriginalPrice.text =
            "${numberFormat.format(originalPrice)}원"

        // 정상 가격 취소선
        tvDetailOriginalPrice.paintFlags =
            tvDetailOriginalPrice.paintFlags or
                    Paint.STRIKE_THRU_TEXT_FLAG

        // 할인율 계산
        val discountRate =
            if (originalPrice > 0) {
                ((originalPrice - discountPrice).toDouble() /
                        originalPrice * 100).toInt()
            } else {
                0
            }

        tvDetailDiscountRate.text =
            "${discountRate}%"

        // 판매 정보
        tvDetailDeadline.text =
            "판매 마감 시간 $deadline"

        tvDetailStock.text =
            "남은 수량 ${stock}개"

        // 상품 이미지
        Glide.with(this)
            .load(imageUrl)
            .placeholder(R.drawable.ic_product_placeholder)
            .error(R.drawable.ic_product_placeholder)
            .centerCrop()
            .into(ivDetailImage)
    }
}
