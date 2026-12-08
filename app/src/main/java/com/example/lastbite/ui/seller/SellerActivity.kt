package com.example.lastbite.ui.seller

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.lastbite.R
import com.example.lastbite.data.model.Product
import com.example.lastbite.data.repository.ProductRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class SellerActivity : AppCompatActivity() {
    private val repository = ProductRepository()
    private var products = emptyList<Product>()
    private var filter = "ALL"
    private var busy = false
    private val labels = linkedMapOf("ALL" to "전체", "ON_SALE" to "판매 중", "SOLD_OUT" to "품절", "EXPIRED" to "마감", "HIDDEN" to "판매 중단")
    private val green = Color.parseColor("#356B45")
    private val gray = Color.parseColor("#757575")
    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seller)
        findViewById<Button>(R.id.btnSellerBack).setOnClickListener { if (!busy) finish() }
        findViewById<Button>(R.id.btnSellerRefresh).setOnClickListener { load() }
        findViewById<Button>(R.id.btnSellerAdd).setOnClickListener { if (!busy) startActivity(Intent(this, ProductRegisterActivity::class.java)) }
        renderFilters()
    }
    override fun onResume() { super.onResume(); load() }
    private fun setBusy(value: Boolean) {
        busy = value
        findViewById<View>(R.id.sellerProgress).visibility = if (value) View.VISIBLE else View.GONE
        findViewById<Button>(R.id.btnSellerRefresh).isEnabled = !value
        findViewById<Button>(R.id.btnSellerAdd).isEnabled = !value
    }
    private fun load() {
        if (busy) return
        setBusy(true)
        lifecycleScope.launch {
            try {
                repository.getMyProducts().fold({ products = it; render() }, {
                    products = emptyList(); render(); message(it.message ?: "상품 조회 실패")
                })
            } finally { setBusy(false) }
        }
    }
    private fun message(value: String) {
        findViewById<TextView>(R.id.tvSellerMessage).apply { text = value; visibility = if (value.isEmpty()) View.GONE else View.VISIBLE }
    }
    private fun renderFilters() {
        val row = findViewById<LinearLayout>(R.id.sellerFilters)
        row.removeAllViews()
        labels.forEach { (key, label) ->
            row.addView(Button(this).apply {
                text = label; isAllCaps = false
                backgroundTintList = ColorStateList.valueOf(if (filter == key) green else Color.WHITE)
                setTextColor(if (filter == key) Color.WHITE else gray)
                layoutParams = LinearLayout.LayoutParams(-2, dp(48)).apply { marginEnd = dp(6) }
                setOnClickListener { if (!busy) { filter = key; renderFilters(); render() } }
            })
        }
    }
    private fun label(value: String, size: Float = 14f, color: Int = gray, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(3), 0, dp(3))
    }
    private fun render() {
        findViewById<TextView>(R.id.tvSellerSummary).text = "전체 ${products.size}개 · 판매 중 ${products.count { it.status == "ON_SALE" }}개"
        val list = findViewById<LinearLayout>(R.id.sellerProducts)
        list.removeAllViews()
        val visible = products.filter { filter == "ALL" || it.status == filter }
        message(if (visible.isEmpty()) "해당 상품이 없습니다." else "")
        visible.forEach { product ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(16),dp(16),dp(16),dp(16))
                background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(12).toFloat() }
                layoutParams = LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(12) }
            }
            card.addView(label(labels[product.status] ?: "상태 확인 필요", 13f, if (product.status == "ON_SALE") green else gray, true))
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            val image = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Color.parseColor("#E4EFE5")); contentDescription = "상품 사진" }
            row.addView(image, LinearLayout.LayoutParams(dp(88),dp(88)).apply { marginEnd = dp(12) })
            Glide.with(this).load(product.imageUrl ?: product.imageUrls?.firstOrNull()).placeholder(android.R.drawable.ic_menu_gallery).error(android.R.drawable.ic_menu_gallery).into(image)
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            info.addView(label(product.storeName, 12f))
            info.addView(label(product.name, 17f, Color.parseColor("#222222"), true))
            info.addView(label("${product.discountRate}%  ${String.format(Locale.KOREA,"%,d",product.discountPrice)}원", 16f, green, true))
            info.addView(label("정상가 ${String.format(Locale.KOREA,"%,d",product.originalPrice)}원"))
            row.addView(info, LinearLayout.LayoutParams(0,-2,1f)); card.addView(row)
            card.addView(label("남은 재고 ${product.stock}개 · ${product.category}"))
            card.addView(label("마감 ${formatDeadline(product.deadline)}"))
            if (product.status == "ON_SALE" || product.status == "SOLD_OUT") {
                val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                actions.addView(Button(this).apply {
                    text = "상품 수정"; setTextColor(green); backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E4EFE5"))
                    setOnClickListener { if (!busy) startActivity(Intent(this@SellerActivity, ProductRegisterActivity::class.java).putExtra("editProductId", product.id)) }
                }, LinearLayout.LayoutParams(0,-2,1f).apply { marginEnd = dp(8) })
                actions.addView(Button(this).apply {
                    text = "판매 중단"; setTextColor(Color.parseColor("#B94A3C")); backgroundTintList = ColorStateList.valueOf(Color.parseColor("#F4F5F6"))
                    setOnClickListener { if (!busy) confirmHide(product) }
                }, LinearLayout.LayoutParams(0,-2,1f))
                card.addView(actions)
            }
            list.addView(card)
        }
    }
    private fun formatDeadline(value: String): String = try {
        val normalized = value.replace(Regex("\\.\\d+(?=Z$|[+-]\\d{2}:\\d{2}$)"), "")
        val date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply { isLenient = false }.parse(normalized)
        SimpleDateFormat("MM월 dd일 HH:mm", Locale.KOREA).apply { timeZone = TimeZone.getTimeZone("Asia/Seoul") }.format(requireNotNull(date))
    } catch (e: Exception) { value }
    private fun confirmHide(product: Product) {
        AlertDialog.Builder(this).setTitle("판매 중단").setMessage("${product.name} 상품의 판매를 중단할까요? 소비자 목록에서 제외되며 현재 앱에서는 다시 판매할 수 없습니다.")
            .setNegativeButton("취소", null).setPositiveButton("판매 중단") { _, _ ->
                if (!busy) {
                    setBusy(true)
                    lifecycleScope.launch {
                        try {
                            repository.hideProduct(product.id).fold({
                                Toast.makeText(this@SellerActivity,"판매를 중단했습니다.",Toast.LENGTH_SHORT).show()
                            }, { AlertDialog.Builder(this@SellerActivity).setMessage(it.message ?: "판매 중단 실패").setPositiveButton("확인",null).show() })
                        } finally { setBusy(false) }
                        load()
                    }
                }
            }.show()
    }
}
