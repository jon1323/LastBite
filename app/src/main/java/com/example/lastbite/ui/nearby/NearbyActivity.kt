package com.example.lastbite.ui.nearby

import android.Manifest
import android.content.Intent
import android.app.Dialog
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.lastbite.ui.home.ProductAdapter
import com.example.lastbite.ui.product.ProductDetailActivity
import com.example.lastbite.data.repository.ProductRepository
import androidx.lifecycle.lifecycleScope
import com.example.lastbite.data.repository.StoreRepository
import com.google.gson.Gson
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebSettings
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.lastbite.BuildConfig
import com.example.lastbite.R
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

class NearbyActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var status: TextView
    private var ready = false
    private val focusId by lazy { intent.getLongExtra("focusStoreId", -1L) }
    private val focusLat by lazy { intent.getDoubleExtra("focusLatitude", Double.NaN) }
    private val focusLng by lazy { intent.getDoubleExtra("focusLongitude", Double.NaN) }
    private lateinit var repository: StoreRepository
    private var mapJob: Job? = null
    private var lastBounds = ""
    private var generation = 0L
    private var resumed = false
    private var visibleStores = emptyMap<Long, String>()
    private var productsDialog: Dialog? = null
    private var productsJob: Job? = null
    private val productRepository = ProductRepository()
    private var refreshProducts: (() -> Unit)? = null

    private fun showStoreProducts(id: Long, name: String) {
        if (productsDialog?.isShowing == true || !resumed || isFinishing) return
        fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
        val dialog = Dialog(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ContextCompat.getColor(this@NearbyActivity, R.color.lastbite_background))
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val header = TextView(this).apply {
            text = "‹  $name"
            textSize = 20f
            setTextColor(ContextCompat.getColor(this@NearbyActivity, R.color.lastbite_text))
            setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { dialog.dismiss() }
        }
        val message = TextView(this).apply { textSize = 14f; setPadding(0, dp(8), 0, dp(8)) }
        val list = RecyclerView(this).apply { layoutManager = GridLayoutManager(this@NearbyActivity, 2) }
        val adapter = ProductAdapter(emptyList()) { product ->
            startActivity(Intent(this, ProductDetailActivity::class.java).apply {
                putExtra("productId", product.id)
                putExtra("productName", product.name)
            })
        }
        list.adapter = adapter
        root.addView(header)
        root.addView(message)
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        dialog.setContentView(root)
        productsDialog = dialog
        val load: () -> Unit = {
            productsJob?.cancel()
            message.text = "상품을 불러오는 중..."
            message.setOnClickListener(null)
            adapter.updateProducts(emptyList())
            productsJob = lifecycleScope.launch {
                val result = productRepository.getStoreProducts(id)
                if (!dialog.isShowing || productsDialog !== dialog) return@launch
                result.onSuccess { products ->
                    adapter.updateProducts(products)
                    message.text = if (products.isEmpty()) "현재 판매 중인 상품이 없습니다." else "판매 상품 ${products.size}개"
                }.onFailure {
                    message.text = "${it.message ?: "상품 조회 실패"} · 눌러서 다시 시도"
                    message.setOnClickListener { refreshProducts?.invoke() }
                }
            }
        }
        refreshProducts = load
        dialog.setOnDismissListener {
            productsJob?.cancel()
            productsDialog = null
            refreshProducts = null
        }
        dialog.show()
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        load()
    }
    private val poll = object : Runnable {
        override fun run() {
            if (!ready || !resumed || isDestroyed) return
            web.evaluateJavascript("readViewport()") { raw ->
                if (!ready || !resumed || isDestroyed) return@evaluateJavascript
                val bounds = runCatching { JSONArray(raw) }.getOrNull()
                if (bounds != null && bounds.length() == 5 && raw != lastBounds) {
                    lastBounds = raw
                    loadStores(bounds)
                }
                web.evaluateJavascript("takeStoreClick()") clickResult@{ clicked ->
                    if (!resumed || isDestroyed || !ready) return@clickResult
                    val id = clicked?.trim('"')?.toLongOrNull()
                    if (id != null) visibleStores[id]?.let { showStoreProducts(id, it) }
                    web.postDelayed(this, 250)
                }
            }
        }
    }

    private fun loadStores(bounds: JSONArray) {
        mapJob?.cancel()
        val request = ++generation
        val revision = bounds.getLong(4)
        mapJob = lifecycleScope.launch {
            delay(400)
            status.text = "매장 조회 중..."
            val result = repository.getMapStores(bounds.getDouble(0), bounds.getDouble(1),
                bounds.getDouble(2), bounds.getDouble(3))
            if (request != generation || !resumed || !ready) return@launch
            result.onSuccess { stores ->
                val json = Gson().toJson(stores.map { store ->
                    mapOf("id" to store.storeId.toString(), "name" to store.name,
                        "address" to store.address, "detailAddress" to store.detailAddress,
                        "lat" to store.latitude, "lng" to store.longitude,
                        "count" to (store.availableProductCount ?: 0),
                        "stock" to (store.availableStock ?: 0))
                })
                web.evaluateJavascript("renderStores($revision, ${JSONObject.quote(json)})") { applied ->
                    if (request == generation && resumed && applied == "true") {
                        visibleStores = stores.associate { it.storeId to it.name }
                        status.text = "현재 지도 영역 · 매장 ${stores.size}개"
                    }
                }
            }.onFailure { error ->
                web.evaluateJavascript("renderStores($revision, '[]')") { applied ->
                    if (request == generation && resumed && applied == "true") {
                        visibleStores = emptyMap()
                        status.text = error.message ?: "매장 조회 실패"
                    }
                }
            }
        }
    }
    private var token: CancellationTokenSource? = null
    private val permissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { if (hasLocation()) locate() else status.text = "위치 권한이 필요합니다." }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_nearby)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        web = findViewById(R.id.mapContainer)
        status = findViewById(R.id.tvMapStatus)
        repository = StoreRepository(this)
        status.setOnClickListener { lastBounds = "" }
        findViewById<TextView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.btnCurrentLocation).setOnClickListener { requestLocation() }
        val key = BuildConfig.KAKAO_JAVASCRIPT_KEY
        if (!key.matches(Regex("[a-fA-F0-9]{32}"))) {
            status.text = "JavaScript 앱 키를 확인해 주세요."
            return
        }
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically = false
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) status.text = "지도 연결 실패"
            }
        }
        val html = assets.open("nearby_map.html").bufferedReader().use { it.readText() }
            .replace("__KAKAO_KEY__", key)
        web.loadDataWithBaseURL("https://lastbite.duckdns.org/", html, "text/html", "UTF-8", null)
        checkMap(0)
    }

    private fun checkMap(attempt: Int) {
        if (isFinishing || isDestroyed) return
        web.evaluateJavascript("typeof mapState === 'function' ? mapState() : 'loading'") { result ->
            if (isFinishing || isDestroyed) return@evaluateJavascript
            when {
                result == "\"ready\"" -> { ready = true; status.text = "지도 연결 완료"; web.removeCallbacks(poll); if (focusId > 0 && focusLat.isFinite() && focusLng.isFinite() && focusLat in -90.0..90.0 && focusLng in -180.0..180.0) {
                    web.evaluateJavascript("focusStore(${JSONObject.quote(focusId.toString())}, $focusLat, $focusLng)") { web.removeCallbacks(poll); if (resumed) web.post(poll) }
                } else { web.post(poll); requestLocation() } }
                result == "\"error\"" || attempt >= 60 -> status.text = "지도 연결 실패 · 키 및 도메인을 확인해 주세요."
                else -> web.postDelayed({ checkMap(attempt + 1) }, 500)
            }
        }
    }
    private fun hasFine() = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    private fun hasLocation() = hasFine() || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    private fun requestLocation() {
        if (!ready) return
        if (hasLocation()) locate() else permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    @SuppressLint("MissingPermission")
    private fun locate() {
        if (!ready || !hasLocation()) return
        token?.cancel()
        val request = CancellationTokenSource()
        token = request
        status.text = "현재 위치 확인 중..."
        try {
            LocationServices.getFusedLocationProviderClient(this).getCurrentLocation(
                if (hasFine()) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY, request.token
            ).addOnSuccessListener(this) { location ->
                if (token !== request || isFinishing || isDestroyed) return@addOnSuccessListener
                if (location == null) { status.text = "위치 서비스를 확인해 주세요."; return@addOnSuccessListener }
                web.evaluateJavascript("setCurrentLocation(${location.latitude}, ${location.longitude})") { result ->
                    if (!isDestroyed && token === request) status.text = if (result != "true") "위치 표시 실패" else if (hasFine()) "현재 위치 표시" else "대략적인 현재 위치 표시"
                }
            }.addOnFailureListener(this) { if (token === request) status.text = "현재 위치를 가져오지 못했습니다." }
        } catch (e: SecurityException) { status.text = "위치 권한을 확인해 주세요." }
    }
    override fun onResume() { super.onResume(); resumed = true; refreshProducts?.invoke(); web.onResume(); lastBounds = ""; web.removeCallbacks(poll); if (ready) web.post(poll) }
    override fun onPause() { resumed = false; generation++; mapJob?.cancel(); web.removeCallbacks(poll); token?.cancel(); token = null; web.onPause(); super.onPause() }
    override fun onDestroy() { productsDialog?.dismiss(); productsJob?.cancel(); mapJob?.cancel(); web.removeCallbacks(poll); token?.cancel(); ready = false; web.stopLoading(); (web.parent as? android.view.ViewGroup)?.removeView(web); web.destroy(); super.onDestroy() }
}
