package com.example.lastbite.ui.home

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.lastbite.R
import com.example.lastbite.data.model.MemberRole
import com.example.lastbite.data.model.MemberStatus
import com.example.lastbite.data.repository.AuthRepository
import com.example.lastbite.data.repository.ProductRepository
import com.example.lastbite.ui.login.LoginActivity
import com.example.lastbite.ui.mypage.MyPageActivity
import com.example.lastbite.ui.product.ProductDetailActivity
import com.example.lastbite.ui.reservation.ReservationActivity
import com.example.lastbite.ui.nearby.NearbyActivity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class HomeActivity : AppCompatActivity() {

    // 화면 요소
    private lateinit var rvProducts: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var tvLocation: TextView
    private lateinit var tvProductMessage: TextView
    private lateinit var productAdapter: ProductAdapter

    // 카테고리
    private lateinit var categoryAll: TextView
    private lateinit var categoryBakery: TextView
    private lateinit var categoryLunch: TextView
    private lateinit var categoryCafe: TextView
    private lateinit var categoryEtc: TextView

    // Repository
    private lateinit var authRepository: AuthRepository
    private val productRepository = ProductRepository()

    // 회원 정보
    private var currentRole: MemberRole? = null
    private var sessionCheckJob: Job? = null

    // 상품 검색 및 필터링
    private var selectedCategory = "전체"
    private var searchKeyword = ""
    private var productLoadJob: Job? = null

    // 위치 정보
    private lateinit var fusedLocationClient:
            FusedLocationProviderClient

    private var locationTokenSource:
            CancellationTokenSource? = null

    private var locationRequestId = 0

    // 위치 권한 요청 결과
    private val locationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val fineLocationGranted =
                permissions[
                    Manifest.permission.ACCESS_FINE_LOCATION
                ] == true

            val coarseLocationGranted =
                permissions[
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ] == true

            if (fineLocationGranted || coarseLocationGranted) {

                getCurrentLocation()

            } else {

                tvLocation.text = "위치 설정"

                showMessage(
                    "현재 지역을 확인하려면 위치 권한이 필요합니다."
                )
            }
        }

    // ========================================
    // Activity 초기화
    // ========================================

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_home)

        authRepository = AuthRepository(applicationContext)

        setupWindowInsets()
        initViews()
        setupRecyclerView()
        setupSearch()
        setupCategories()
        setupBottomNavigation()
        setupLocation()
    }

    override fun onResume() {

        super.onResume()

        checkMemberSession()
        loadProducts()
    }

    // ========================================
    // 시스템 화면 영역 처리
    // ========================================

    private fun setupWindowInsets() {

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }
    }

    // ========================================
    // 화면 요소 초기화
    // ========================================

    private fun initViews() {

        rvProducts = findViewById(R.id.rvProducts)
        etSearch = findViewById(R.id.etSearch)
        tvLocation = findViewById(R.id.tvLocation)

        tvProductMessage =
            findViewById(R.id.tvProductMessage)

        categoryAll = findViewById(R.id.categoryAll)
        categoryBakery = findViewById(R.id.categoryBakery)
        categoryLunch = findViewById(R.id.categoryLunch)
        categoryCafe = findViewById(R.id.categoryCafe)
        categoryEtc = findViewById(R.id.categoryEtc)
    }

    // ========================================
    // RecyclerView 설정
    // ========================================

    private fun setupRecyclerView() {

        productAdapter = ProductAdapter(
            emptyList()
        ) { product ->

            val intent = Intent(
                this,
                ProductDetailActivity::class.java
            )

            intent.putExtra("productId", product.id)
            intent.putExtra("productName", product.name)

            startActivity(intent)
        }

        rvProducts.layoutManager =
            GridLayoutManager(this, 2)

        rvProducts.adapter = productAdapter
    }

    // ========================================
    // 실제 서버 상품 조회
    // ========================================

    private fun loadProducts(
        debounce: Boolean = false
    ) {

        // 이전 상품 조회 요청 취소
        productLoadJob?.cancel()

        tvProductMessage.visibility = View.VISIBLE
        tvProductMessage.text = "상품을 불러오는 중..."
        tvProductMessage.isClickable = false

        productAdapter.updateProducts(emptyList())

        productLoadJob = lifecycleScope.launch {

            // 검색어 입력 시 과도한 API 요청 방지
            if (debounce) {
                delay(400)
            }

            // 위치 제한 없이 전체 상품 조회
            val result = productRepository.getProducts(

                category = selectedCategory.takeUnless {
                    it == "전체"
                },

                keyword = searchKeyword.takeIf {
                    it.isNotBlank()
                },

                sort = "LATEST"
            )

            result.onSuccess { products ->

                productAdapter.updateProducts(products)

                if (products.isEmpty()) {

                    tvProductMessage.text =
                        "조회된 상품이 없습니다."

                    tvProductMessage.visibility =
                        View.VISIBLE

                } else {

                    tvProductMessage.visibility =
                        View.GONE
                }
            }

            result.onFailure { error ->

                tvProductMessage.visibility =
                    View.VISIBLE

                tvProductMessage.text =
                    "${error.message ?: "상품 조회 실패"}\n" +
                            "눌러서 다시 시도"

                tvProductMessage.isClickable = true
            }
        }
    }

    // ========================================
    // 상품 검색
    // ========================================

    private fun setupSearch() {

        etSearch.doAfterTextChanged { text ->

            searchKeyword = text
                ?.toString()
                ?.trim()
                .orEmpty()

            loadProducts(debounce = true)
        }

        // 상품 조회 실패 시 재시도
        tvProductMessage.setOnClickListener {

            loadProducts()
        }

        tvProductMessage.isClickable = false
    }

    // ========================================
    // 카테고리 선택
    // ========================================

    private fun setupCategories() {

        val categories = mapOf(
            categoryAll to "전체",
            categoryBakery to "베이커리",
            categoryLunch to "도시락",
            categoryCafe to "카페",
            categoryEtc to "기타"
        )

        categories.forEach { (view, category) ->

            view.setOnClickListener {

                selectedCategory = category

                updateCategoryDesign(view)

                loadProducts()

                rvProducts.scrollToPosition(0)
            }
        }

        updateCategoryDesign(categoryAll)
    }

    // 카테고리 선택 디자인
    private fun updateCategoryDesign(
        selectedView: TextView
    ) {

        val categories = listOf(
            categoryAll,
            categoryBakery,
            categoryLunch,
            categoryCafe,
            categoryEtc
        )

        categories.forEach { category ->

            val isSelected = category == selectedView

            category.backgroundTintList = null

            category.setBackgroundResource(
                if (isSelected) {
                    R.drawable.bg_category_selected
                } else {
                    R.drawable.bg_category
                }
            )

            category.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (isSelected) {
                        R.color.lastbite_primary
                    } else {
                        R.color.lastbite_text
                    }
                )
            )
        }
    }

    // ========================================
    // 하단 내비게이션
    // ========================================

    private fun setupBottomNavigation() {

        val navHome =
            findViewById<TextView>(R.id.navHome)

        val navReservation =
            findViewById<TextView>(R.id.navReservation)

        val navMyPage =
            findViewById<TextView>(R.id.navMyPage)

        val navNearby =
            findViewById<TextView>(R.id.navNearby)

        navNearby.setOnClickListener {
            startActivity(
                Intent(this, NearbyActivity::class.java)
            )
        }

        // 홈
        navHome.setOnClickListener {

            selectedCategory = "전체"
            searchKeyword = ""

            etSearch.text.clear()

            updateCategoryDesign(categoryAll)

            loadProducts()

            rvProducts.scrollToPosition(0)
        }

        // 예약 내역
        navReservation.setOnClickListener {

            when (currentRole) {

                MemberRole.CONSUMER -> {

                    startActivity(
                        Intent(
                            this,
                            ReservationActivity::class.java
                        )
                    )
                }

                MemberRole.SELLER -> {

                    showMessage(
                        "판매 예약 관리 기능은 준비 중입니다."
                    )
                }

                null -> {

                    checkMemberSession()

                    showMessage(
                        "회원 정보를 확인하고 있습니다."
                    )
                }
            }
        }

        // 마이페이지
        navMyPage.setOnClickListener {

            startActivity(
                Intent(
                    this,
                    MyPageActivity::class.java
                )
            )
        }
    }

    // ========================================
    // 위치 기능 초기화
    // ========================================

    private fun setupLocation() {

        fusedLocationClient =
            LocationServices
                .getFusedLocationProviderClient(this)

        // 지역명 클릭 시 위치 다시 조회
        tvLocation.setOnClickListener {

            checkLocationPermission()
        }

        checkLocationPermission()
    }

    // ========================================
    // 위치 권한 확인
    // ========================================

    private fun checkLocationPermission() {

        val fineLocationGranted =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val coarseLocationGranted =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        if (fineLocationGranted || coarseLocationGranted) {

            getCurrentLocation()

        } else {

            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // ========================================
    // 현재 위치 좌표 조회
    // 지역명 표시 용도로만 사용
    // ========================================

    @SuppressLint("MissingPermission")
    private fun getCurrentLocation() {

        val fineLocationGranted =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val coarseLocationGranted =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        if (!fineLocationGranted && !coarseLocationGranted) {

            tvLocation.text = "위치 설정"

            return
        }

        tvLocation.text = "위치 확인 중..."

        locationTokenSource?.cancel()

        val tokenSource = CancellationTokenSource()

        locationTokenSource = tokenSource

        val requestId = ++locationRequestId

        val priority = if (fineLocationGranted) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        try {

            fusedLocationClient.getCurrentLocation(
                priority,
                tokenSource.token
            ).addOnSuccessListener { location ->

                if (!isLocationRequestValid(requestId)) {

                    return@addOnSuccessListener
                }

                if (location != null) {

                    // 좌표를 지역명으로 변환
                    getAddressFromLocation(
                        location.latitude,
                        location.longitude,
                        requestId
                    )

                } else {

                    showLocationError(
                        requestId,
                        "기기의 위치 서비스가 켜져 있는지 확인해 주세요."
                    )
                }

            }.addOnFailureListener {

                showLocationError(
                    requestId,
                    "현재 위치를 가져오지 못했습니다."
                )
            }

        } catch (e: SecurityException) {

            showLocationError(
                requestId,
                "위치 권한을 확인해 주세요."
            )
        }
    }

    // ========================================
    // 위도 및 경도를 주소로 변환
    // ========================================

    @Suppress("DEPRECATION")
    private fun getAddressFromLocation(
        latitude: Double,
        longitude: Double,
        requestId: Int
    ) {

        if (!Geocoder.isPresent()) {

            showLocationError(
                requestId,
                "주소 변환 서비스를 사용할 수 없습니다."
            )

            return
        }

        val geocoder = Geocoder(
            this,
            Locale.KOREA
        )

        try {

            if (
                Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.TIRAMISU
            ) {

                // Android 13 이상
                geocoder.getFromLocation(
                    latitude,
                    longitude,
                    1,
                    object : Geocoder.GeocodeListener {

                        override fun onGeocode(
                            addresses: MutableList<Address>
                        ) {

                            runOnUiThread {

                                if (
                                    isLocationRequestValid(
                                        requestId
                                    )
                                ) {

                                    displayLocationAddress(
                                        addresses.firstOrNull()
                                    )
                                }
                            }
                        }

                        override fun onError(
                            errorMessage: String?
                        ) {

                            runOnUiThread {

                                showLocationError(
                                    requestId,
                                    "현재 지역명을 확인하지 못했습니다."
                                )
                            }
                        }
                    }
                )

            } else {

                // Android 12 이하
                Thread {

                    try {

                        val addresses =
                            geocoder.getFromLocation(
                                latitude,
                                longitude,
                                1
                            )

                        runOnUiThread {

                            if (
                                isLocationRequestValid(
                                    requestId
                                )
                            ) {

                                displayLocationAddress(
                                    addresses?.firstOrNull()
                                )
                            }
                        }

                    } catch (e: Exception) {

                        runOnUiThread {

                            showLocationError(
                                requestId,
                                "현재 지역명을 확인하지 못했습니다."
                            )
                        }
                    }

                }.start()
            }

        } catch (e: Exception) {

            showLocationError(
                requestId,
                "주소 변환 중 오류가 발생했습니다."
            )
        }
    }

    // ========================================
    // 현재 지역명 표시
    // ========================================

    private fun displayLocationAddress(
        address: Address?
    ) {

        if (isFinishing || isDestroyed) return

        if (address == null) {

            tvLocation.text = "현재 위치"

            return
        }

        val locationParts = listOfNotNull(
            address.adminArea,
            address.subAdminArea,
            address.locality,
            address.subLocality,
            address.thoroughfare
        ).flatMap {

            it.trim().split(Regex("\\s+"))

        }.filter {

            it.isNotBlank() && (
                    it.endsWith("시") ||
                            it.endsWith("군") ||
                            it.endsWith("구") ||
                            it.endsWith("동") ||
                            it.endsWith("읍") ||
                            it.endsWith("면")
                    )

        }.distinct()

        val locationName =
            locationParts.joinToString(" ")

        tvLocation.text = locationName.ifBlank {

            address.locality
                ?: address.subLocality
                ?: address.adminArea
                ?: address.countryName
                ?: "현재 위치"
        }
    }

    // ========================================
    // 위치 요청 상태 확인
    // ========================================

    private fun isLocationRequestValid(
        requestId: Int
    ): Boolean {

        return !isFinishing &&
                !isDestroyed &&
                requestId == locationRequestId
    }

    // 위치 조회 실패 처리
    private fun showLocationError(
        requestId: Int,
        message: String
    ) {

        if (!isLocationRequestValid(requestId)) return

        tvLocation.text = "위치 다시 확인"

        showMessage(message)
    }

    // ========================================
    // 회원 로그인 세션 확인
    // ========================================

    private fun checkMemberSession() {

        // 중복 회원 조회 방지
        sessionCheckJob?.cancel()

        currentRole = null

        sessionCheckJob = lifecycleScope.launch {

            val result =
                authRepository.restoreSession()

            result.onSuccess { member ->

                if (member.status != MemberStatus.ACTIVE) {

                    moveToLogin()

                } else {

                    currentRole = member.role

                    val navReservation =
                        findViewById<TextView>(
                            R.id.navReservation
                        )

                    navReservation.text =
                        if (member.role == MemberRole.SELLER) {
                            "판매 예약"
                        } else {
                            "예약 내역"
                        }
                }
            }

            result.onFailure { error ->

                val statusCode =
                    (error as? AuthRepository.AuthApiException)
                        ?.statusCode

                if (
                    statusCode == 401 ||
                    statusCode == 403 ||
                    !authRepository.isLoggedIn()
                ) {

                    moveToLogin()

                } else {

                    showMessage(
                        "회원 정보를 확인하지 못했습니다."
                    )
                }
            }
        }
    }

    // ========================================
    // 로그인 화면 이동
    // ========================================

    private fun moveToLogin() {

        productLoadJob?.cancel()

        currentRole = null

        authRepository.logout()

        val intent = Intent(
            this,
            LoginActivity::class.java
        )

        intent.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)

        finish()
    }

    // ========================================
    // 안내 메시지
    // ========================================

    private fun showMessage(message: String) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }

    // ========================================
    // Activity 종료 처리
    // ========================================

    override fun onDestroy() {

        locationRequestId++

        locationTokenSource?.cancel()

        productLoadJob?.cancel()

        sessionCheckJob?.cancel()

        super.onDestroy()
    }
}