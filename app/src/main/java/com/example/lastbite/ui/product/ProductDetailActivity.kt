package com.example.lastbite.ui.product

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.lastbite.R
import com.example.lastbite.data.model.Product
import com.example.lastbite.data.model.MemberRole
import com.example.lastbite.data.model.MemberStatus
import com.example.lastbite.data.repository.ProductRepository
import com.example.lastbite.data.repository.StoreRepository
import com.example.lastbite.data.repository.AuthRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import android.view.MotionEvent
import android.graphics.Paint

import com.example.lastbite.data.model.Reservation
import com.example.lastbite.data.repository.ReservationRepository
import com.example.lastbite.data.repository.ReservationRequestException

class ProductDetailActivity : AppCompatActivity() {
    private val repository = ProductRepository()
    private lateinit var stores: StoreRepository
    private lateinit var auth: AuthRepository
    private var product: Product? = null
    private var storePoint: Pair<Double, Double>? = null
    private var reservationDialog: android.app.Dialog? = null
    private val reservations = ReservationRepository()
    private var submitting = false
    private var uncertain = false
    private var completed: Reservation? = null
    private var quantity = 1
    private var photos = emptyList<String>()
    private var photoIndex = 0
    private var consumer = false
    private var job: Job? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { refreshQuantity(); handler.postDelayed(this, 1000) }
    }
    private fun text(id: Int) = findViewById<TextView>(id)
    private fun button(id: Int) = findViewById<Button>(id)
    private fun money(value: Long) = NumberFormat.getIntegerInstance(Locale.KOREA).format(value) + "원"
    private fun time(value: String?) = runCatching {
        OffsetDateTime.parse(value.orEmpty()).atZoneSameInstant(ZoneId.of("Asia/Seoul"))
            .format(DateTimeFormatter.ofPattern("M월 d일 HH:mm", Locale.KOREA))
    }.getOrDefault("확인 불가")
    private fun available(p: Product) = p.status == "ON_SALE" && p.stock > 0 && runCatching {
        OffsetDateTime.parse(p.deadline).toInstant().isAfter(java.time.Instant.now())
    }.getOrDefault(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_product_detail)
        stores = StoreRepository(applicationContext)
        auth = AuthRepository(applicationContext)
        text(R.id.btnDetailMap).setOnClickListener {
            val p = product ?: return@setOnClickListener
            val point = storePoint
            if (submitting) return@setOnClickListener
            if (point == null) {
                Toast.makeText(this, "매장 위치를 확인할 수 없습니다. 다시 조회해 주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            startActivity(android.content.Intent(this, com.example.lastbite.ui.nearby.NearbyActivity::class.java).apply {
                putExtra("focusStoreId", p.storeId)
                putExtra("focusLatitude", point.first)
                putExtra("focusLongitude", point.second)
            })
        }
        button(R.id.btnDetailBack).setOnClickListener { if (!submitting) finish() }
        button(R.id.btnDetailRetry).setOnClickListener { load() }
        button(R.id.btnDetailMinus).setOnClickListener { if (quantity > 1) quantity--; refreshQuantity() }
        button(R.id.btnDetailPlus).setOnClickListener { if (quantity < (product?.stock ?: 0)) quantity++; refreshQuantity() }
        var startX = 0f
        var startY = 0f
        findViewById<ImageView>(R.id.ivDetailPhoto).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.parseColor("#F4F5F6"))
                cornerRadius = 12 * resources.displayMetrics.density
            }
            clipToOutline = true
        }
        findViewById<ImageView>(R.id.ivDetailPhoto).setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { startX = event.x; startY = event.y; true }
                MotionEvent.ACTION_MOVE -> {
                    if (kotlin.math.abs(event.x - startX) > kotlin.math.abs(event.y - startY) && kotlin.math.abs(event.x - startX) > 12 * resources.displayMetrics.density) v.parent.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_CANCEL -> { v.parent.requestDisallowInterceptTouchEvent(false); true }
                MotionEvent.ACTION_UP -> {
                    v.parent.requestDisallowInterceptTouchEvent(false)
                    val delta = event.x - startX
                    if (kotlin.math.abs(delta) > 45 * resources.displayMetrics.density && kotlin.math.abs(delta) > kotlin.math.abs(event.y - startY)) movePhoto(if (delta < 0) 1 else -1)
                    else v.performClick()
                    true
                }
                else -> true
            }
        }
        button(R.id.btnDetailReserve).setOnClickListener {
            showReservationDialog()
        }
    }
    override fun onResume() { super.onResume(); if (!submitting && completed == null && !uncertain) load(); completed?.let { if (reservationDialog == null) showSuccess(it) }; handler.post(tick) }
    @Deprecated("Deprecated in Android")
    override fun onBackPressed() { if (!submitting) super.onBackPressed() }
    override fun onDestroy() { reservationDialog?.dismiss(); handler.removeCallbacks(tick); super.onDestroy() }
    override fun onPause() { reservationDialog?.dismiss(); handler.removeCallbacks(tick); job?.cancel(); super.onPause() }
    private fun load() {
        job?.cancel(); product = null; consumer = false; storePoint = null
        findViewById<View>(R.id.detailBody).visibility = View.GONE
        findViewById<View>(R.id.detailBottom).visibility = View.GONE
        button(R.id.btnDetailRetry).visibility = View.GONE
        text(R.id.tvDetailMessage).visibility = View.VISIBLE
        text(R.id.tvDetailMessage).text = "상품 정보를 불러오는 중..."
        val id = intent.getLongExtra("productId", -1L)
        if (id <= 0) { fail("상품 정보가 없습니다."); return }
        job = lifecycleScope.launch {
            val result = repository.getProductDetail(id)
            val p = result.getOrElse { fail(it.message ?: "상품 조회 실패"); return@launch }
            product = p; quantity = 1
            render(p)
            stores.getStore(p.storeId).onSuccess { s ->
                val lat = s.latitude.toDouble()
                val lng = s.longitude.toDouble()
                if (lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0) storePoint = lat to lng
                text(R.id.tvDetailAddress).text = listOfNotNull(s.address, s.detailAddress).filter { it.isNotBlank() }.joinToString(" ")
            }.onFailure { text(R.id.tvDetailAddress).text = "매장 주소를 불러오지 못했습니다." }
            auth.restoreSession().onSuccess { member -> consumer = member.role == MemberRole.CONSUMER && member.status == MemberStatus.ACTIVE }
            refreshQuantity()
        }
    }
    private fun fail(message: String) {
        text(R.id.tvDetailMessage).text = message
        button(R.id.btnDetailRetry).visibility = View.VISIBLE
    }
    private fun render(p: Product) {
        text(R.id.tvDetailMessage).visibility = View.GONE
        findViewById<View>(R.id.detailBody).visibility = View.VISIBLE
        findViewById<View>(R.id.detailBottom).visibility = View.VISIBLE
        text(R.id.tvDetailCategory).text = "${p.storeName} · ${p.category}"
        text(R.id.tvDetailName).text = p.name
        text(R.id.tvDetailOriginal).apply { text = money(p.originalPrice.toLong()); paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG }
        val rate = "${p.discountRate}%"
        text(R.id.tvDetailPrice).text = android.text.SpannableString("$rate   ${money(p.discountPrice.toLong())}").apply {
            setSpan(android.text.style.ForegroundColorSpan(android.graphics.Color.parseColor("#C96B49")), 0, rate.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        text(R.id.tvDetailStock).text = "${p.stock}개"
        text(R.id.tvDetailDeadline).text = time(p.pickupEndAt ?: p.deadline)
        text(R.id.tvDetailDescription).text = p.description.orEmpty().ifBlank { "등록된 상품 설명이 없습니다." }
        text(R.id.tvDetailStore).text = p.storeName
        text(R.id.tvDetailAddress).text = "매장 주소 확인 중..."
        photos = p.imageUrls.orEmpty().filter { it.isNotBlank() }.ifEmpty { listOfNotNull(p.imageUrl).filter { it.isNotBlank() } }
        photoIndex = 0; showPhoto(); refreshQuantity()
    }
    private fun movePhoto(delta: Int) { if (photos.isNotEmpty()) { photoIndex = (photoIndex + delta).coerceIn(0, photos.lastIndex); showPhoto() } }
    private fun showPhoto() {
        val image = findViewById<ImageView>(R.id.ivDetailPhoto)
        Glide.with(this).clear(image)
        if (photos.isNotEmpty()) Glide.with(this).load(photos[photoIndex]).fitCenter().placeholder(android.R.drawable.ic_menu_gallery).error(android.R.drawable.ic_menu_gallery).into(image)
        else image.setImageResource(android.R.drawable.ic_menu_gallery)
        text(R.id.tvDetailPhotoCount).apply {
            text = if (photos.isEmpty()) "등록된 사진 없음" else photos.indices.joinToString("  ") { if (it == photoIndex) "●" else "○" }
            contentDescription = if (photos.isEmpty()) "등록된 사진 없음" else "전체 ${photos.size}장 중 ${photoIndex + 1}번째 사진"
        }
    }
    private fun showReservationDialog() {
        val p = product ?: return
        if (submitting || uncertain || completed != null || !consumer || !available(p) || quantity !in 1..p.stock) return
        val selected = quantity
        val dialog = android.app.Dialog(this)
        val green = android.graphics.Color.parseColor("#356B45")
        val gray = android.graphics.Color.parseColor("#757575")
        val dark = android.graphics.Color.parseColor("#222222")
        fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
        fun bg(color: Int, radius: Int) = android.graphics.drawable.GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radius).toFloat()
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(20))
            background = bg(android.graphics.Color.WHITE, 20)
        }
        fun label(value: String, size: Float, color: Int = dark, bold: Boolean = false) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        fun add(v: View, top: Int = 0) {
            root.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
        }
        fun line() = add(View(this).apply {
            minimumHeight = dp(1); setBackgroundColor(android.graphics.Color.parseColor("#E8E8E8"))
        }, 16)
        fun info(key: String, value: String, total: Boolean = false) {
            val row = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
            row.addView(label(key, 14f, gray), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label(value, if (total) 22f else 14f, if (total) green else dark, true).apply {
                gravity = android.view.Gravity.END
            }, LinearLayout.LayoutParams(-2, -2))
            add(row, 14)
        }
        add(label("상품 예약 확인", 21f, dark, true))
        add(label("아래 상품을 예약하시겠습니까?", 14f, gray), 8)
        line()
        add(label(p.name, 18f, dark, true), 16)
        add(label(p.storeName, 13f, gray), 5)
        info("예약 수량", "${selected}개")
        info("픽업 마감", time(p.pickupEndAt ?: p.deadline))
        line()
        info("총 예약 금액", money(p.discountPrice.toLong() * selected), true)
        add(label("픽업 마감 시간까지 매장을 방문해 주세요.", 13f, gray).apply {
            background = bg(android.graphics.Color.parseColor("#F4F5F6"), 10)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }, 16)
        val buttons = LinearLayout(this)
        fun action(value: String, primary: Boolean, click: () -> Unit) = TextView(this).apply {
            text = value; textSize = 15f; gravity = android.view.Gravity.CENTER
            setTextColor(if (primary) android.graphics.Color.WHITE else dark)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            background = bg(if (primary) green else android.graphics.Color.parseColor("#F4F5F6"), 12)
            isClickable = true; isFocusable = true; setOnClickListener { click() }
        }
        buttons.addView(action("취소", false) { dialog.dismiss() }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) })
        buttons.addView(action("예약 확정", true) {
            dialog.dismiss()
            if (!consumer || !available(p)) { refreshQuantity(); Toast.makeText(this, "예약 가능한 상품이 아닙니다.", Toast.LENGTH_SHORT).show() }
            else submitReservation(p, selected)
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        add(buttons, 20)
        val scroll = ScrollView(this).apply { addView(root); background = bg(android.graphics.Color.WHITE, 20); clipToOutline = true }
        dialog.setContentView(scroll)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels - dp(40)).coerceAtMost(dp(420)), -2)
        dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.window?.setDimAmount(0.45f)
        reservationDialog = dialog
        dialog.setOnDismissListener { if (reservationDialog === dialog) reservationDialog = null }
    }

    private fun submitReservation(p: Product, selected: Int) {
        if (submitting || uncertain || completed != null || !consumer || !available(p) || selected !in 1..p.stock) return
        submitting = true
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED
        refreshQuantity()
        lifecycleScope.launch {
            val result = reservations.createReservation(p.id, selected)
            submitting = false
            result.onSuccess { r ->
                completed = r
                // 실제 재고를 다시 조회한다. 품절 시 상세 API는 404일 수 있다.
                val fresh = repository.getProductDetail(p.id).getOrNull()
                if (fresh != null) { product = fresh; quantity = 1; render(fresh) }
                else text(R.id.tvDetailStock).text = "홈에서 최신 재고 확인"
                refreshQuantity()
                if (!isFinishing && !isDestroyed && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) showSuccess(r)
            }.onFailure { e ->
                uncertain = (e as? ReservationRequestException)?.uncertain != false
                refreshQuantity()
                if (!isFinishing && !isDestroyed) {
                    if (uncertain) androidx.appcompat.app.AlertDialog.Builder(this@ProductDetailActivity)
                        .setTitle("예약 결과 확인 필요")
                        .setMessage("예약이 이미 저장되었을 수 있습니다. 다시 예약하지 말고 예약 내역을 확인해 주세요.")
                        .setPositiveButton("확인") { _, _ -> finish() }.show()
                    else { Toast.makeText(this@ProductDetailActivity, e.message ?: "예약 실패", Toast.LENGTH_LONG).show(); load() }
                }
            }
            // 성공/불확실 상태는 화면을 닫을 때까지 유지한다.
            if (!uncertain && completed == null) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun showSuccess(r: Reservation) {
        if (isFinishing || isDestroyed || reservationDialog != null) return
        val dialog = android.app.Dialog(this)
        fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
        fun color(hex: String) = android.graphics.Color.parseColor(hex)
        fun bg(hex: String, radius: Int) = android.graphics.drawable.GradientDrawable().apply { setColor(color(hex)); cornerRadius = dp(radius).toFloat() }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24),dp(24),dp(24),dp(20)); background = bg("#FFFFFF",20) }
        fun label(value: String, size: Float, hex: String = "#222222", bold: Boolean = false) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color(hex)); if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        fun add(v: View, top: Int = 0) { root.addView(v, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(top) }) }
        fun line() { add(View(this).apply { minimumHeight = dp(1); setBackgroundColor(color("#E8E8E8")) },16) }
        fun info(key: String, value: String) {
            val row = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
            row.addView(label(key,14f,"#757575"),LinearLayout.LayoutParams(0,-2,1f))
            row.addView(label(value,14f,"#222222",true)); add(row,12)
        }
        root.addView(label("✓",32f,"#356B45",true).apply { gravity = android.view.Gravity.CENTER; background = bg("#E4EFE5",32) },LinearLayout.LayoutParams(dp(64),dp(64)).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL })
        add(label("예약이 완료되었습니다!",21f,"#222222",true).apply { gravity = android.view.Gravity.CENTER },12)
        add(label("마감 시간까지 상품을 픽업해 주세요.",13f,"#757575").apply { gravity = android.view.Gravity.CENTER },6)
        line(); add(label(r.productName,18f,"#222222",true),16); add(label(r.storeName,13f,"#757575"),4)
        info("예약번호",r.reservationNumber); info("예약 수량","${r.quantity}개"); info("예약 금액",money(r.totalPrice.toLong()))
        val notice = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg("#DCEFF7",12); setPadding(dp(14),dp(14),dp(14),dp(14)) }
        notice.addView(label("픽업 마감 시간",14f,"#356B45",true)); notice.addView(label(time(r.pickupEndAt),19f,"#222222",true)); notice.addView(label("마감 시간 전에 매장을 방문해 주세요.",13f,"#555555")); add(notice,16)
        fun action(value: String, primary: Boolean, click: () -> Unit) = TextView(this).apply { text = value; textSize = 15f; gravity = android.view.Gravity.CENTER; setTextColor(color(if(primary) "#FFFFFF" else "#222222")); setTypeface(typeface,android.graphics.Typeface.BOLD); background = bg(if(primary) "#356B45" else "#F4F5F6",12); minimumHeight = dp(48); isFocusable = true; setOnClickListener { click() } }
        add(action("예약 내역 확인",true) { dialog.dismiss(); startActivity(android.content.Intent(this,com.example.lastbite.ui.reservation.ReservationActivity::class.java)); finish() },18)
        add(action("계속 둘러보기",false) { dialog.dismiss(); finish() },8)
        dialog.setContentView(ScrollView(this).apply { addView(root); background = bg("#FFFFFF",20); clipToOutline = true })
        dialog.setCancelable(false); dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)); dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels-dp(40)).coerceAtMost(dp(420)),-2); dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND); dialog.window?.setDimAmount(0.45f)
        reservationDialog = dialog; dialog.setOnDismissListener { if (reservationDialog === dialog) reservationDialog = null }
    }

    private fun refreshQuantity() {
        val p = product ?: return
        val open = available(p)
        val canSelect = open && consumer && !submitting && !uncertain && completed == null
        text(R.id.tvDetailQuantity).text = if (open) quantity.toString() else "0"
        text(R.id.tvDetailTotal).text = money(if (open) p.discountPrice.toLong() * quantity else 0L)
        button(R.id.btnDetailMinus).isEnabled = canSelect && quantity > 1
        button(R.id.btnDetailPlus).isEnabled = canSelect && quantity < p.stock
        button(R.id.btnDetailReserve).isEnabled = canSelect
        button(R.id.btnDetailReserve).text = when { submitting -> "예약 처리 중..."; uncertain -> "예약 결과 확인 필요"; completed != null -> "예약 완료"; !open -> "예약 마감"; !consumer -> "소비자 계정 확인 필요"; else -> "예약하기" }
    }
}
