package com.example.lastbite.ui.reservation

import android.app.Dialog
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import android.graphics.Bitmap
import android.os.SystemClock
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.lastbite.R
import com.example.lastbite.data.model.Reservation
import com.example.lastbite.data.repository.ReservationRepository
import com.example.lastbite.data.repository.ReservationRequestException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.text.NumberFormat
import java.util.Locale

class ReservationActivity : AppCompatActivity() {
    private val repository = ReservationRepository()
    private val filters = listOf(null to "전체", "CONFIRMED" to "예약 확정", "COMPLETED" to "픽업 완료", "CANCELLED" to "취소", "NO_SHOW" to "미수령")
    private val sellerMode by lazy { intent.getBooleanExtra("sellerMode", false) }
    private var selectedStore: Long? = null
    private var storeOptions = listOf<Pair<Long?, String>>(null to "전체 매장")
    private var sellerReservations = emptyList<Reservation>()
    private lateinit var storeFilter: Spinner
    private var selected = 0
    private var job: Job? = null
    private var busy = false
    private var scanningReservationId: Long? = null
    private val scanner = registerForActivityResult(ScanContract()) { result ->
        val id = scanningReservationId
        scanningReservationId = null
        val token = result.contents
        if (id != null && sellerMode && token != null) {
            if (!Regex("[A-Za-z0-9_-]{43}").matches(token)) {
                toast("LastBite 픽업 QR 코드를 스캔해 주세요.")
                load()
            } else {
                job?.cancel()
                setBusy(true)
                lifecycleScope.launch {
                    val response = repository.completePickupQr(id, token)
                    setBusy(false)
                    response.onSuccess { toast("픽업이 완료되었습니다.") }.onFailure {
                        toast(if ((it as? ReservationRequestException)?.uncertain == true)
                            "픽업 결과를 확인하지 못했습니다. 목록을 다시 조회합니다."
                        else it.message ?: "QR 인증 실패")
                    }
                    load()
                }
            }
        } else if (!busy) load()
    }
    private fun scanPickup(r: Reservation) {
        if (busy || !sellerMode || scanningReservationId != null) return
        if (r.status != "CONFIRMED" || r.pickupStatus != "PENDING" || !before(r.pickupEndAt) || before(r.pickupStartAt)) {
            toast("픽업 가능한 예약인지 다시 확인해 주세요."); load(); return
        }
        scanningReservationId = r.reservationId
        try {
            scanner.launch(ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                setPrompt("예약자의 픽업 QR 코드를 스캔해 주세요.")
                setBeepEnabled(false)
                setBarcodeImageEnabled(false)
                setOrientationLocked(false)
            })
        } catch (e: Exception) {
            scanningReservationId = null
            toast("카메라를 실행하지 못했습니다. 수동 픽업을 이용해 주세요.")
        }
    }
    private var dialog: Dialog? = null
    private lateinit var cards: LinearLayout
    private lateinit var tabs: LinearLayout
    private lateinit var count: TextView
    private lateinit var message: TextView
    private lateinit var retry: Button
    private lateinit var progress: ProgressBar
    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
    private fun color(id: Int) = getColor(id)
    private val ink get() = R.color.lastbite_text
    private val muted get() = R.color.lastbite_text_secondary
    private val green get() = R.color.lastbite_primary
    private val white get() = R.color.lastbite_background
    private val gray get() = R.color.lastbite_surface
    private fun bg(id: Int, radius: Int = 12) = GradientDrawable().apply { setColor(color(id)); cornerRadius = dp(radius).toFloat() }
    private fun label(value: String, size: Int = 14, tint: Int = ink, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color(tint)); if (bold) setTypeface(null, Typeface.BOLD)
    }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun LinearLayout.add(v: View, top: Int = 0) { addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }) }
    private fun LinearLayout.weight(v: View, weight: Float = 1f) { addView(v, LinearLayout.LayoutParams(0, -2, weight)) }
    private fun pad(v: View, n: Int) = v.setPadding(dp(n), dp(n), dp(n), dp(n))
    private fun LinearLayout.addLine(top: Int = 0) {
        addView(View(this@ReservationActivity).apply {
            setBackgroundColor(color(R.color.lastbite_border))
        }, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(top) })
    }
    private fun action(value: String, fill: Int, tint: Int, click: () -> Unit) = label(value, 14, tint, true).apply {
        background = bg(fill); gravity = Gravity.CENTER; minHeight = dp(48); pad(this, 8); setOnClickListener { if (!busy) click() }
    }
    private fun date(value: String?, pattern: String = "M월 d일 HH:mm") = runCatching {
        OffsetDateTime.parse(value.orEmpty()).atZoneSameInstant(ZoneId.of("Asia/Seoul")).format(DateTimeFormatter.ofPattern(pattern, Locale.KOREA))
    }.getOrDefault("확인 불가")
    private fun money(value: Int) = NumberFormat.getIntegerInstance(Locale.KOREA).format(value) + "원"
    private fun before(value: String) = runCatching { OffsetDateTime.parse(value).toInstant().isAfter(java.time.Instant.now()) }.getOrDefault(false)
    private fun status(r: Reservation) = when (r.status) {
        "CONFIRMED" -> Triple("예약 확정", R.color.lastbite_soft_green, green)
        "COMPLETED" -> Triple("픽업 완료", R.color.lastbite_soft_blue, R.color.lastbite_blue)
        "CANCELLED" -> Triple("예약 취소", R.color.lastbite_soft_gray, muted)
        "NO_SHOW" -> Triple("미수령", R.color.lastbite_soft_peach, R.color.lastbite_error)
        else -> Triple(r.status, gray, muted)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reservation)
        cards = findViewById(R.id.reservationCards); tabs = findViewById(R.id.reservationFilters)
        count = findViewById(R.id.reservationCount); message = findViewById(R.id.reservationMessage)
        retry = findViewById(R.id.reservationRetry); progress = findViewById(R.id.reservationProgress)
        scanningReservationId = savedInstanceState?.getLong("scanReservationId", -1L)?.takeIf { it > 0 }
        selected = (savedInstanceState?.getInt("filter") ?: 0).coerceIn(filters.indices)
        findViewById<View>(R.id.btnReservationBack).setOnClickListener { if (!busy) finish() }
        retry.setOnClickListener { load() }
        selectedStore = savedInstanceState?.getLong("storeId", -1L)?.takeIf { it > 0 }
        storeFilter = findViewById(R.id.reservationStoreFilter)
        if (sellerMode) {
            findViewById<TextView>(R.id.reservationTitle).text = "예약 관리"
            findViewById<View>(R.id.reservationStoreArea).visibility = View.VISIBLE
            storeFilter.background = bg(gray)
            storeFilter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (progress.visibility == View.VISIBLE || busy) return
                    selectedStore = storeOptions.getOrNull(position)?.first
                    renderSellerCards()
                }
            }
        }
        renderTabs()
    }
    override fun onResume() { super.onResume(); if (!busy && scanningReservationId == null) load() }
    override fun onSaveInstanceState(outState: Bundle) { outState.putLong("scanReservationId", scanningReservationId ?: -1L); outState.putInt("filter", selected); outState.putLong("storeId", selectedStore ?: -1L); super.onSaveInstanceState(outState) }
    @Suppress("DEPRECATION")
    override fun onBackPressed() { if (!busy) super.onBackPressed() }
    private fun renderTabs() {
        tabs.removeAllViews()
        filters.forEachIndexed { i, item ->
            val tab = label(item.second, 13, if (i == selected) white else muted, true).apply {
                background = bg(if (i == selected) green else gray, 24); gravity = Gravity.CENTER
                setPadding(dp(13), 0, dp(13), 0); setOnClickListener { if (!busy && selected != i) { selected = i; renderTabs(); load() } }
            }
            tabs.addView(tab, LinearLayout.LayoutParams(-2, dp(40)).apply { marginEnd = dp(6) })
        }
    }
    private fun load() {
        if (busy) return
        if (sellerMode) { loadSeller(); return }
        job?.cancel(); cards.removeAllViews(); count.text = "예약 조회 중"; message.visibility = View.GONE; retry.visibility = View.GONE; progress.visibility = View.VISIBLE
        val filter = filters[selected].first
        job = lifecycleScope.launch {
            val result = repository.getMyReservations(filter)
            progress.visibility = View.GONE
            result.onSuccess { list ->
                val sorted = list.sortedWith(compareByDescending<Reservation> { runCatching { OffsetDateTime.parse(it.reservedAt).toInstant() }.getOrDefault(java.time.Instant.EPOCH) }.thenByDescending { it.reservationId })
                count.text = "${filters[selected].second} 예약 ${sorted.size}건"
                if (sorted.isEmpty()) { message.text = "예약 내역이 없습니다."; message.visibility = View.VISIBLE }
                sorted.forEach { cards.add(card(it), 12) }
            }.onFailure { count.text = "예약 조회 실패"; message.text = it.message ?: "예약을 조회하지 못했습니다."; message.visibility = View.VISIBLE; retry.visibility = View.VISIBLE }
        }
    }
    private fun loadSeller() {
        job?.cancel(); cards.removeAllViews(); sellerReservations = emptyList()
        count.text = "예약 조회 중"; message.visibility = View.GONE; retry.visibility = View.GONE
        progress.visibility = View.VISIBLE; storeFilter.isEnabled = false
        job = lifecycleScope.launch {
            val result = repository.getSellerReservations()
            if (result.isFailure) {
                progress.visibility = View.GONE
                count.text = "예약 조회 실패"; message.text = result.exceptionOrNull()?.message ?: "예약 조회 실패"
                message.visibility = View.VISIBLE; retry.visibility = View.VISIBLE
                return@launch
            }
            sellerReservations = result.getOrThrow()
            val stores = repository.getSellerStores()
            val names = linkedMapOf<Long, String>()
            stores.getOrNull()?.forEach { names[it.storeId] = it.name }
            sellerReservations.forEach { if (!names.containsKey(it.storeId)) names[it.storeId] = it.storeName }
            storeOptions = listOf<Pair<Long?, String>>(null to "전체 매장") + names.map { it.key to it.value }
            val position = storeOptions.indexOfFirst { it.first == selectedStore }.coerceAtLeast(0)
            selectedStore = storeOptions[position].first
            storeFilter.adapter = ArrayAdapter(this@ReservationActivity, android.R.layout.simple_spinner_item, storeOptions.map { it.second }).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            storeFilter.setSelection(position)
            progress.visibility = View.GONE; storeFilter.isEnabled = true
            renderSellerCards()
            if (stores.isFailure) toast("매장 목록 조회 실패: 예약이 있는 매장만 표시합니다.")
        }
    }
    private fun renderSellerCards() {
        if (!sellerMode) return
        cards.removeAllViews()
        val filter = filters[selected].first
        val sorted = sellerReservations.filter { (selectedStore == null || it.storeId == selectedStore) && (filter == null || it.status == filter) }
            .sortedWith(compareByDescending<Reservation> { runCatching { OffsetDateTime.parse(it.reservedAt).toInstant() }.getOrDefault(java.time.Instant.EPOCH) }.thenByDescending { it.reservationId })
        count.text = "${filters[selected].second} 예약 ${sorted.size}건"
        message.text = "예약 내역이 없습니다."
        message.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
        sorted.forEach { cards.add(card(it), 12) }
    }
    private fun card(r: Reservation): LinearLayout = column().apply {
        background = bg(white, 16); pad(this, 16)
        val state = status(r)
        add(row().apply {
            weight(label(date(r.reservedAt, if (sellerMode) "yyyy.MM.dd HH:mm" else "yyyy.MM.dd"), 13, muted))
            addView(label(state.first, 12, state.third, true).apply { background = bg(state.second, 8); pad(this, 7) })
        })
        addLine(12)
        add(row().apply {
            val image = ImageView(this@ReservationActivity).apply { background = bg(gray); clipToOutline = true; scaleType = ImageView.ScaleType.CENTER_CROP; contentDescription = "상품 이미지" }
            addView(image, LinearLayout.LayoutParams(dp(82), dp(82)).apply { marginEnd = dp(12) })
            Glide.with(this@ReservationActivity).load(r.imageUrl).placeholder(android.R.drawable.ic_menu_gallery).error(android.R.drawable.ic_menu_gallery).into(image)
            weight(column().apply {
                add(label(r.storeName, 12, muted)); add(label(r.productName, 16, ink, true), 3)
                add(label("예약 수량 ${r.quantity}개", 13, muted), 4); add(label(money(r.totalPrice), 18, ink, true), 4)
            })
            addView(label("›", 24, muted)); setOnClickListener { if (!busy) detail(r.reservationId) }
        }, 12)
        if (sellerMode) {
            if (r.status == "CONFIRMED") {
                add(column().apply {
                    background = bg(gray); pad(this, 12)
                    info(this, "예약자", r.memberName)
                    info(this, "예약번호", r.reservationNumber)
                    info(this, "픽업 마감", date(r.pickupEndAt))
                }, 14)
                val available = r.pickupStatus == "PENDING" && before(r.pickupEndAt) && !before(r.pickupStartAt)
                add(row().apply {
                    val manual = action("픽업 처리", R.color.lastbite_soft_green, green) { confirmManual(r) }
                    val scan = action("QR 스캔", green, white) { scanPickup(r) }
                    listOf(manual, scan).forEach { it.isEnabled = available; it.alpha = if (available) 1f else .5f }
                    weight(manual); addView(View(this@ReservationActivity), LinearLayout.LayoutParams(dp(8), 1)); weight(scan, 1.4f)
                }, 12)
            } else {
                add(label("예약자 ${r.memberName}", 13, muted), 12)
                if (r.status == "COMPLETED") add(label("✓  ${date(r.pickedUpAt)} 픽업 완료", 12, R.color.lastbite_blue), 8)
            }
            return@apply
        }
        when (r.status) {
            "CONFIRMED" -> {
                add(column().apply {
                    background = bg(R.color.lastbite_soft_beige); pad(this, 12)
                    add(label("◷  픽업 마감 시간", 12, R.color.lastbite_accent, true))
                    add(label(date(r.pickupEndAt) + "까지", 15, ink, true), 5)
                    add(label("마감 시간 전에 매장을 방문해 주세요.", 12, muted), 4)
                }, 14)
                add(row().apply {
                    val cancel = action("예약 취소", gray, muted) { if (before(r.deadline)) confirmCancel(r) else { toast("예약 취소 시간이 지났습니다."); load() } }
                    cancel.isEnabled = before(r.deadline); cancel.alpha = if (cancel.isEnabled) 1f else .5f
                    weight(cancel); addView(View(this@ReservationActivity), LinearLayout.LayoutParams(dp(8), 1))
                    weight(action("픽업 QR 코드", green, white) { showPickupQr(r) }, 1.7f)
                }, 12)
            }
            "COMPLETED" -> add(label("✓  ${date(r.pickedUpAt)} 픽업 완료", 12, R.color.lastbite_blue), 12)
        }
    }
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    private fun setBusy(value: Boolean) { busy = value; progress.visibility = if (value) View.VISIBLE else View.GONE }
    private fun detail(id: Long) {
        setBusy(true)
        lifecycleScope.launch {
            val result = if (sellerMode) repository.getSellerReservation(id) else repository.getMyReservation(id); setBusy(false)
            result.onSuccess { r -> popup("예약 상세") { body, d ->
                body.add(label(status(r).first, 14, status(r).third, true))
                body.add(label(r.productName, 19, ink, true), 8)
                body.add(label(r.storeName, 14, muted), 4)
                body.addLine(14)
                if (sellerMode) info(body, "예약자", r.memberName)
                info(body, "예약번호", r.reservationNumber); info(body, "예약 수량", "${r.quantity}개"); info(body, "상품 단가", money(r.unitPrice)); info(body, "예약 금액", money(r.totalPrice))
                info(body, "예약 일시", date(r.reservedAt)); info(body, "픽업 마감", date(r.pickupEndAt))
                if (r.cancelledAt != null) info(body, "취소 일시", date(r.cancelledAt))
                if (r.pickedUpAt != null) info(body, "픽업 일시", date(r.pickedUpAt))
                body.add(label("매장 주소", 13, muted, true), 14); body.add(label(listOfNotNull(r.storeAddress, r.storeDetailAddress).joinToString(" ")), 4)
                body.add(label(r.storePhone, 14, muted), 4)
                body.add(action("닫기", green, white) { d.dismiss() }, 18)
            } }.onFailure { toast(it.message ?: "상세 조회 실패") }
        }
    }
    private fun info(body: LinearLayout, key: String, value: String) {
        body.add(row().apply { weight(label(key, 13, muted)); weight(label(value, 14, ink, true).apply { gravity = Gravity.END }, 1.5f) }, 10)
    }
    private fun showPickupQr(r: Reservation) {
        if (busy || sellerMode) return
        if (r.status != "CONFIRMED" || r.pickupStatus != "PENDING" || !before(r.pickupEndAt)) {
            toast("픽업 가능한 예약인지 확인해 주세요."); load(); return
        }
        popup("픽업 QR 코드") { body, d ->
            body.add(label("매장 직원에게 QR 코드를 보여주세요.", 13, muted), 8)
            body.addLine(12)
            body.add(label(r.productName, 18, ink, true).apply { gravity = Gravity.CENTER }, 12)
            body.add(label("${r.storeName} · ${r.quantity}개", 13, muted).apply { gravity = Gravity.CENTER }, 4)
            val image = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = "픽업 QR 코드"; visibility = View.INVISIBLE }
            body.addView(image, LinearLayout.LayoutParams(-1, dp(220)).apply { topMargin = dp(12) })
            val timer = label("QR 발급 중", 22, green, true).apply { gravity = Gravity.CENTER }
            body.add(timer, 8)
            body.add(label("픽업 마감 ${date(r.pickupEndAt)}", 13, green, true).apply { gravity = Gravity.CENTER; background = bg(R.color.lastbite_soft_green); pad(this, 10) }, 12)
            var task: Job? = null
            var refresh: TextView? = null
            fun issue() {
                if (task?.isActive == true || !d.isShowing) return
                image.setImageDrawable(null); image.visibility = View.INVISIBLE
                timer.text = "QR 발급 중"
                refresh?.isEnabled = false
                task = lifecycleScope.launch {
                    val result = repository.issuePickupQr(r.reservationId)
                    if (!d.isShowing) return@launch
                    val parsed = result.mapCatching { data ->
                        require(data.get("reservationId").asLong == r.reservationId)
                        val token = data.get("qrToken").asString
                        require(token.matches(Regex("[A-Za-z0-9_-]{43}")))
                        val expiry = OffsetDateTime.parse((data.get("qrExpiresAt") ?: data.get("expiresAt")).asString).toInstant()
                        val end = minOf(expiry, OffsetDateTime.parse(r.pickupEndAt).toInstant())
                        val millis = java.time.Duration.between(java.time.Instant.now(), end).toMillis().coerceIn(0L, 300000L)
                        require(millis > 0)
                        val matrix = QRCodeWriter().encode(token, BarcodeFormat.QR_CODE, 512, 512)
                        val pixels = IntArray(512 * 512) { i -> if (matrix[i % 512, i / 512]) Color.BLACK else Color.WHITE }
                        Bitmap.createBitmap(pixels, 512, 512, Bitmap.Config.ARGB_8888) to millis
                    }
                    val value = parsed.getOrNull()
                    if (value == null) {
                        timer.text = result.exceptionOrNull()?.message ?: "QR 응답을 확인하지 못했습니다."
                        delay(10000); refresh?.isEnabled = true; return@launch
                    }
                    image.setImageBitmap(value.first); image.visibility = View.VISIBLE
                    val started = SystemClock.elapsedRealtime()
                    val end = started + value.second
                    while (d.isShowing) {
                        val left = (end - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                        val seconds = (left + 999L) / 1000L
                        timer.text = if (left == 0L) "QR 유효시간 만료" else String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
                        refresh?.isEnabled = false
                        if (left == 0L) { image.setImageDrawable(null); image.visibility = View.INVISIBLE; break }
                        delay(200)
                    }
                    refresh?.isEnabled = true
                }
            }
            refresh = action("QR 코드 재발급", gray, ink) { issue() }
            body.add(refresh!!, 12)
            body.add(action("닫기", green, white) { d.dismiss() }, 8)
            d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            d.setOnShowListener { issue() }
            d.setOnDismissListener { task?.cancel(); image.setImageDrawable(null); if (dialog === d) dialog = null; if (!isFinishing && !isDestroyed) load() }
        }
    }
    private fun confirmManual(r: Reservation) = popup("픽업 완료 처리") { body, d ->
        body.add(label("예약자가 상품을 수령했는지 확인해 주세요.", 14, muted), 6)
        body.addLine(14)
        body.add(label(r.productName, 17, ink, true), 14)
        body.add(label(r.storeName, 13, muted), 4)
        info(body, "예약자", r.memberName); info(body, "예약번호", r.reservationNumber)
        info(body, "수량", "${r.quantity}개"); info(body, "예약 금액", money(r.totalPrice))
        body.add(column().apply {
            background = bg(R.color.lastbite_soft_beige)
            pad(this, 12)
            add(row().apply {
                addView(label("⚠", 16, R.color.lastbite_accent, true))
                addView(label("QR 미인증 픽업", 14, ink, true),
                    LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
            }, 0)
            add(label("예약자 및 예약번호를 확인해 주세요.", 13, ink), 6)
            add(label("완료 후 취소 불가", 13, R.color.lastbite_error, true), 4)
        }, 14)
        body.add(row().apply {
            weight(action("취소", gray, ink) { d.dismiss() }); addView(View(this@ReservationActivity), LinearLayout.LayoutParams(dp(8), 1))
            weight(action("픽업 완료", green, white) { d.dismiss(); completeManual(r) })
        }, 20)
    }
    private fun completeManual(r: Reservation) {
        if (busy || !sellerMode) return
        if (r.status != "CONFIRMED" || r.pickupStatus != "PENDING" || !before(r.pickupEndAt)) {
            toast("픽업 가능한 예약인지 다시 확인해 주세요."); load(); return
        }
        setBusy(true)
        lifecycleScope.launch {
            val result = repository.completePickupManually(r.reservationId)
            setBusy(false)
            result.onSuccess { toast("픽업이 완료되었습니다.") }
                .onFailure {
                    toast(if ((it as? ReservationRequestException)?.uncertain == true)
                        "픽업 결과를 확인하지 못했습니다. 목록을 다시 조회합니다."
                    else it.message ?: "픽업 처리 실패")
                }
            load()
        }
    }
    private fun confirmCancel(r: Reservation) = popup("예약을 취소하시겠습니까?") { body, d ->
        body.add(label("취소한 예약은 되돌릴 수 없습니다.", 14, muted), 4)
        body.add(label(r.productName, 17, ink, true), 14)
        info(body, "예약 수량", "${r.quantity}개"); info(body, "예약 금액", money(r.totalPrice))
        body.add(row().apply {
            weight(action("돌아가기", gray, ink) { d.dismiss() }); addView(View(this@ReservationActivity), LinearLayout.LayoutParams(dp(8), 1))
            weight(action("예약 취소", R.color.lastbite_error, white) { d.dismiss(); cancel(r) })
        }, 20)
    }
    private fun cancel(r: Reservation) {
        if (busy) return
        if (!before(r.deadline)) { toast("예약 취소 시간이 지났습니다."); load(); return }
        setBusy(true)
        lifecycleScope.launch {
            val result = repository.cancelReservation(r.reservationId); setBusy(false)
            result.onSuccess { toast(if (it.status == "CANCELLED") "예약이 취소되었습니다." else "예약 상태를 다시 확인해 주세요.") }
                .onFailure { toast(if ((it as? ReservationRequestException)?.uncertain == true) "취소 결과를 확인하지 못했습니다. 목록을 다시 조회합니다." else it.message ?: "예약 취소 실패") }
            load()
        }
    }
    private fun popup(title: String, content: (LinearLayout, Dialog) -> Unit) {
        if (isFinishing || isDestroyed) return
        dialog?.dismiss()
        val d = Dialog(this); dialog = d
        val body = column().apply { background = bg(white, 20); pad(this, 24); add(label(title, 20, ink, true)) }
        content(body, d)
        val scroll = ScrollView(this).apply { addView(body); background = bg(white, 20); clipToOutline = true }
        d.setContentView(scroll); if (title != "픽업 QR 코드") d.setOnDismissListener { if (dialog === d) dialog = null }; d.show()
        d.window?.apply { setBackgroundDrawableResource(android.R.color.transparent); addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); setDimAmount(.45f); setLayout((resources.displayMetrics.widthPixels - dp(40)).coerceAtMost(dp(420)), -2) }
    }
    override fun onDestroy() { dialog?.dismiss(); super.onDestroy() }
}
