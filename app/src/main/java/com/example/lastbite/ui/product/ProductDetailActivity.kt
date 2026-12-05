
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

        val id = intent.getLongExtra("productId", -1L)
        val reserve = findViewById<android.widget.Button>(R.id.btnEhReserve)
        fun refresh() {
            val left = com.example.lastbite.ui.reservation.DemoReservationStore.remaining(this, id, stock)
            val closed = com.example.lastbite.ui.reservation.DemoReservationStore.closed(deadline)
            tvDetailStock.text = "남은 수량 ${left}개"
            reserve.isEnabled = left > 0 && !closed && id > 0 && discountPrice > 0
            reserve.text = if (closed) "판매 마감" else if (left == 0) "품절" else "예약하기"
        }
        refresh()
        reserve.setOnClickListener {
            val left = com.example.lastbite.ui.reservation.DemoReservationStore.remaining(this, id, stock)
            if (left <= 0) { refresh(); return@setOnClickListener }
            val panel = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding((24 * resources.displayMetrics.density).toInt(), 16, (24 * resources.displayMetrics.density).toInt(), 16) }
            val picker = android.widget.NumberPicker(this).apply { minValue = 1; maxValue = left; value = 1; descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS }
            val total = TextView(this).apply { text = "예약 금액: ${numberFormat.format(discountPrice)}원"; textSize = 18f; setTextColor(android.graphics.Color.rgb(53,107,69)); gravity = android.view.Gravity.CENTER }
            picker.setOnValueChangedListener { _, _, value -> total.text = "예약 금액: ${numberFormat.format(discountPrice.toLong() * value)}원" }
            panel.addView(picker); panel.addView(total)
            androidx.appcompat.app.AlertDialog.Builder(this).setTitle("예약 수량 선택").setView(panel)
                .setNegativeButton("취소", null).setPositiveButton("예약 확정") { _, _ ->
                    val error = com.example.lastbite.ui.reservation.DemoReservationStore.reserve(this, id, productName, storeName, discountPrice, stock, deadline, picker.value)
                    refresh()
                    android.widget.Toast.makeText(this, error ?: "예약이 완료되었습니다.", android.widget.Toast.LENGTH_SHORT).show()
                    if (error == null) {
                        startActivity(android.content.Intent(this, com.example.lastbite.ui.reservation.ReservationActivity::class.java))
                        finish()
                    }
                }.show()
        }

        // 상품 이미지
        Glide.with(this)
            .load(com.example.lastbite.ui.home.ProductImages.source(id, imageUrl))
            .placeholder(R.drawable.ic_product_placeholder)
            .error(R.drawable.ic_product_placeholder)
            .centerCrop()
            .into(ivDetailImage)
    }
}
