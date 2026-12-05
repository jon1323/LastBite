
package com.example.lastbite.ui.home

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.lastbite.R
import com.example.lastbite.data.model.Product
import com.example.lastbite.ui.product.ProductDetailActivity
import com.example.lastbite.ui.reservation.ReservationActivity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

class HomeActivity : AppCompatActivity() {

    // 화면 요소
    private lateinit var rvProducts: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var tvLocation: TextView

    private lateinit var productAdapter: ProductAdapter

    // 카테고리
    private lateinit var categoryAll: TextView
    private lateinit var categoryBakery: TextView
    private lateinit var categoryLunch: TextView
    private lateinit var categoryCafe: TextView
    private lateinit var categoryEtc: TextView

    // 검색 및 필터링
    private var selectedCategory = "전체"
    private var searchKeyword = ""

    private val productList = mutableListOf<Product>()

    // 위치 정보
    private lateinit var fusedLocationClient:
            FusedLocationProviderClient

    private var currentLatitude: Double? = null
    private var currentLongitude: Double? = null

    private var locationTokenSource: CancellationTokenSource? = null
    private var locationRequestId = 0

    // 위치 권한 요청 결과
    private val locationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            val fineLocationGranted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true

            val coarseLocationGranted =
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            if (fineLocationGranted || coarseLocationGranted) {

                getCurrentLocation()

            } else {

                tvLocation.text = "위치 설정"

                Toast.makeText(
                    this,
                    "현재 위치를 확인하려면 위치 권한이 필요합니다.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (com.example.lastbite.ui.login.DemoAuthStore.current() == null) {
            startActivity(Intent(this, com.example.lastbite.ui.login.LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
            return
        }

        setContentView(R.layout.activity_home)

        setupWindowInsets()
        initViews()
        loadProducts()
        setupRecyclerView()
        setupSearch()
        setupCategories()
        setupBottomNavigation()
        setupLocation()
    }

    // ========================================
    // 시스템 화면 영역 처리
    // ========================================

    override fun onResume() {
        super.onResume()
        if (::productAdapter.isInitialized) filterProducts()
    }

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

        categoryAll = findViewById(R.id.categoryAll)
        categoryBakery = findViewById(R.id.categoryBakery)
        categoryLunch = findViewById(R.id.categoryLunch)
        categoryCafe = findViewById(R.id.categoryCafe)
        categoryEtc = findViewById(R.id.categoryEtc)
    }

    // ========================================
    // 상품 데이터
    // 추후 Spring Boot API 연동 예정
    // ========================================

    private fun loadProducts() {

        productList.clear()

        productList.addAll(
            listOf(
                Product(
                    id = 1L,
                    storeId = 1L,
                    name = "버터 크루아상 세트",
                    storeName = "우리동네 베이커리",
                    category = "베이커리",
                    description = "당일 생산한 버터 크루아상 세트",
                    originalPrice = 9000,
                    discountPrice = 4500,
                    stock = 3,
                    deadline = "20:00",
                    imageUrl = null
                ),

                Product(
                    id = 2L,
                    storeId = 2L,
                    name = "정성 가득 불고기 도시락",
                    storeName = "한끼 도시락",
                    category = "도시락",
                    description = "불고기와 반찬으로 구성된 도시락",
                    originalPrice = 9000,
                    discountPrice = 5400,
                    stock = 5,
                    deadline = "21:00",
                    imageUrl = null
                ),

                Product(
                    id = 3L,
                    storeId = 3L,
                    name = "닭가슴살 샐러드",
                    storeName = "그린키친",
                    category = "기타",
                    description = "신선한 채소와 닭가슴살 샐러드",
                    originalPrice = 7000,
                    discountPrice = 3500,
                    stock = 2,
                    deadline = "21:30",
                    imageUrl = null
                ),

                Product(
                    id = 4L,
                    storeId = 4L,
                    name = "커피 & 디저트 세트",
                    storeName = "오늘의 카페",
                    category = "카페",
                    description = "커피와 디저트로 구성된 세트",
                    originalPrice = 8000,
                    discountPrice = 5600,
                    stock = 4,
                    deadline = "22:00",
                    imageUrl = null
                ),

                Product(
                    id = 5L,
                    storeId = 1L,
                    name = "마감 빵 모음 세트",
                    storeName = "우리동네 베이커리",
                    category = "베이커리",
                    description = "당일 생산한 베이커리 모음 세트",
                    originalPrice = 12000,
                    discountPrice = 6000,
                    stock = 6,
                    deadline = "22:00",
                    imageUrl = null
                ),

                Product(
                    id = 6L,
                    storeId = 1L,
                    name = "소금빵 3개 세트",
                    storeName = "우리동네 베이커리",
                    category = "베이커리",
                    description = "버터 풍미와 소금의 조화가 좋은 소금빵 3개",
                    originalPrice = 9000,
                    discountPrice = 4500,
                    stock = 4,
                    deadline = "21:00",
                    imageUrl = null
                ),

                Product(
                    id = 7L,
                    storeId = 1L,
                    name = "딸기 생크림 케이크",
                    storeName = "우리동네 베이커리",
                    category = "베이커리",
                    description = "신선한 딸기와 부드러운 생크림 케이크",
                    originalPrice = 8000,
                    discountPrice = 4800,
                    stock = 5,
                    deadline = "21:30",
                    imageUrl = null
                ),

                Product(
                    id = 8L,
                    storeId = 1L,
                    name = "초코칩 쿠키 세트",
                    storeName = "우리동네 베이커리",
                    category = "베이커리",
                    description = "초콜릿이 듬뿍 들어간 쿠키 세트",
                    originalPrice = 6000,
                    discountPrice = 3000,
                    stock = 6,
                    deadline = "22:00",
                    imageUrl = null
                ),

                Product(
                    id = 9L,
                    storeId = 2L,
                    name = "제육볶음 도시락",
                    storeName = "한끼 도시락",
                    category = "도시락",
                    description = "매콤한 제육볶음과 밥, 반찬",
                    originalPrice = 9000,
                    discountPrice = 4500,
                    stock = 7,
                    deadline = "22:30",
                    imageUrl = null
                ),

                Product(
                    id = 10L,
                    storeId = 2L,
                    name = "치킨마요 덮밥",
                    storeName = "한끼 도시락",
                    category = "도시락",
                    description = "치킨과 마요 소스를 곁들인 덮밥",
                    originalPrice = 8000,
                    discountPrice = 4800,
                    stock = 3,
                    deadline = "20:30",
                    imageUrl = null
                ),

                Product(
                    id = 11L,
                    storeId = 2L,
                    name = "수제 돈가스 도시락",
                    storeName = "한끼 도시락",
                    category = "도시락",
                    description = "바삭한 돈가스와 밥, 채소",
                    originalPrice = 11000,
                    discountPrice = 6600,
                    stock = 4,
                    deadline = "21:00",
                    imageUrl = null
                ),

                Product(
                    id = 12L,
                    storeId = 5L,
                    name = "연어 초밥 세트",
                    storeName = "스시마루",
                    category = "도시락",
                    description = "연어 초밥 모음",
                    originalPrice = 15000,
                    discountPrice = 9000,
                    stock = 5,
                    deadline = "21:30",
                    imageUrl = null
                ),

                Product(
                    id = 13L,
                    storeId = 4L,
                    name = "딸기 생크림 와플",
                    storeName = "오늘의 카페",
                    category = "카페",
                    description = "딸기와 생크림을 올린 와플",
                    originalPrice = 7000,
                    discountPrice = 3500,
                    stock = 6,
                    deadline = "22:00",
                    imageUrl = null
                ),

                Product(
                    id = 14L,
                    storeId = 4L,
                    name = "티라미수 & 아메리카노",
                    storeName = "오늘의 카페",
                    category = "카페",
                    description = "티라미수와 아이스 아메리카노",
                    originalPrice = 10000,
                    discountPrice = 6000,
                    stock = 7,
                    deadline = "22:30",
                    imageUrl = null
                ),

                Product(
                    id = 15L,
                    storeId = 4L,
                    name = "수제 마카롱 세트",
                    storeName = "오늘의 카페",
                    category = "카페",
                    description = "다양한 맛의 마카롱",
                    originalPrice = 12000,
                    discountPrice = 6000,
                    stock = 3,
                    deadline = "20:30",
                    imageUrl = null
                ),

                Product(
                    id = 16L,
                    storeId = 4L,
                    name = "베이글 & 크림치즈",
                    storeName = "오늘의 카페",
                    category = "카페",
                    description = "크림치즈를 곁들인 베이글",
                    originalPrice = 7000,
                    discountPrice = 4200,
                    stock = 4,
                    deadline = "21:00",
                    imageUrl = null
                ),

                Product(
                    id = 17L,
                    storeId = 3L,
                    name = "신선한 과일 컵",
                    storeName = "그린키친",
                    category = "기타",
                    description = "한입 크기로 손질한 과일 모음",
                    originalPrice = 6000,
                    discountPrice = 3000,
                    stock = 5,
                    deadline = "21:30",
                    imageUrl = null
                ),

                Product(
                    id = 18L,
                    storeId = 3L,
                    name = "모둠 샌드위치",
                    storeName = "그린키친",
                    category = "기타",
                    description = "채소와 달걀 등을 넣은 샌드위치",
                    originalPrice = 8000,
                    discountPrice = 4000,
                    stock = 6,
                    deadline = "22:00",
                    imageUrl = null
                ),

                Product(
                    id = 19L,
                    storeId = 6L,
                    name = "떡볶이 & 튀김 세트",
                    storeName = "동네 분식",
                    category = "기타",
                    description = "매콤한 떡볶이와 바삭한 튀김",
                    originalPrice = 10000,
                    discountPrice = 5000,
                    stock = 7,
                    deadline = "22:30",
                    imageUrl = null
                ),

                Product(
                    id = 20L,
                    storeId = 3L,
                    name = "수제 그릭요거트",
                    storeName = "그린키친",
                    category = "기타",
                    description = "과일과 그래놀라를 곁들인 그릭요거트",
                    originalPrice = 6000,
                    discountPrice = 3600,
                    stock = 3,
                    deadline = "20:30",
                    imageUrl = null
                )
            )
        )
    }

    // ========================================
    // RecyclerView 설정
    // ========================================

    private fun setupRecyclerView() {

        productAdapter = ProductAdapter(
            productList.toList()
        ) { product ->

            val intent = Intent(
                this,
                ProductDetailActivity::class.java
            )

            intent.putExtra("productId", product.id)
            intent.putExtra("productName", product.name)
            intent.putExtra("storeName", product.storeName)
            intent.putExtra("category", product.category)
            intent.putExtra("description", product.description)
            intent.putExtra("deadline", product.deadline)
            intent.putExtra("imageUrl", product.imageUrl)
            intent.putExtra("originalPrice", product.originalPrice)
            intent.putExtra("discountPrice", product.discountPrice)
            intent.putExtra("stock", productList.first { it.id == product.id }.stock)

            startActivity(intent)
        }

        // 2열 상품 배치
        rvProducts.layoutManager = GridLayoutManager(this, 2)

        rvProducts.adapter = productAdapter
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

            filterProducts()
        }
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

                filterProducts()

                rvProducts.scrollToPosition(0)
            }
        }

        updateCategoryDesign(categoryAll)
    }

    // 카테고리 선택 디자인
    private fun updateCategoryDesign(selectedView: TextView) {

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
    // 상품 필터링
    // ========================================

    private fun filterProducts() {

        val filteredProducts = productList.filter { product ->

            val matchesCategory =
                selectedCategory == "전체" ||
                        product.category == selectedCategory

            val matchesSearch =
                searchKeyword.isBlank() ||
                        product.name.contains(
                            searchKeyword,
                            ignoreCase = true
                        ) ||
                        product.storeName.contains(
                            searchKeyword,
                            ignoreCase = true
                        )

            matchesCategory && matchesSearch
        }

        productAdapter.updateProducts(filteredProducts.map { it.copy(stock = com.example.lastbite.ui.reservation.DemoReservationStore.remaining(this, it.id, it.stock)) })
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

        navHome.setOnClickListener {

            selectedCategory = "전체"
            searchKeyword = ""

            etSearch.text.clear()

            updateCategoryDesign(categoryAll)

            filterProducts()

            rvProducts.scrollToPosition(0)
        }

        navReservation.setOnClickListener {

            val intent = Intent(
                this,
                ReservationActivity::class.java
            )

            startActivity(intent)
        }

        navMyPage.setOnClickListener {

            startActivity(Intent(this, MyPageActivity::class.java))
        }
    }

    // ========================================
    // 위치 기능 초기화
    // ========================================

    private fun setupLocation() {

        fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(this)

        // 지역명 클릭 시 현재 위치 다시 조회
        tvLocation.setOnClickListener {

            checkLocationPermission()
        }

        // 홈 화면 진입 시 현재 위치 확인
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
    // 현재 위치 좌표 가져오기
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

        currentLatitude = null
        currentLongitude = null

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
            ).addOnSuccessListener(this) { location ->

                if (!isLocationRequestValid(requestId)) {
                    return@addOnSuccessListener
                }

                if (location != null) {

                    currentLatitude = location.latitude
                    currentLongitude = location.longitude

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

            }.addOnFailureListener(this) {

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

        val geocoder = Geocoder(this, Locale.KOREA)

        try {

            if (Build.VERSION.SDK_INT >=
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

                                if (isLocationRequestValid(requestId)) {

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

                            if (isLocationRequestValid(requestId)) {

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

    private fun displayLocationAddress(address: Address?) {

        if (isFinishing || isDestroyed) return

        if (address == null) {

            tvLocation.text = "주소 확인 실패"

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

    // ========================================
    // 위치 조회 실패 처리
    // ========================================

    private fun showLocationError(
        requestId: Int,
        message: String
    ) {

        if (!isLocationRequestValid(requestId)) return

        tvLocation.text = "위치 다시 확인"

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

        super.onDestroy()
    }
}
