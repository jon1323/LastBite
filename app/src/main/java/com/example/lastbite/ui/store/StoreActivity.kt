package com.example.lastbite.ui.store

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.lastbite.R
import com.example.lastbite.data.model.Store
import com.example.lastbite.data.model.StoreRequest
import com.example.lastbite.data.repository.AuthRepository
import com.example.lastbite.data.repository.StoreApiException
import com.example.lastbite.data.repository.StoreRepository
import com.example.lastbite.ui.login.LoginActivity
import kotlinx.coroutines.launch

class StoreActivity : AppCompatActivity() {

    private lateinit var storeRepository: StoreRepository
    private lateinit var authRepository: AuthRepository

    private lateinit var layoutStores: LinearLayout
    private lateinit var tvStoreCount: TextView
    private lateinit var tvStoreMessage: TextView
    private lateinit var progressStore: ProgressBar
    private lateinit var btnAddStore: Button

    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_store)

        storeRepository = StoreRepository(applicationContext)
        authRepository = AuthRepository(applicationContext)

        setupWindowInsets()
        initViews()
        initListeners()

        loadStores()
    }

    // 시스템 화면 영역 처리
    private fun setupWindowInsets() {

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { view, insets ->

            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                bars.left,
                bars.top,
                bars.right,
                bars.bottom
            )

            insets
        }
    }

    // 화면 요소 연결
    private fun initViews() {

        layoutStores = findViewById(R.id.layoutStores)
        tvStoreCount = findViewById(R.id.tvStoreCount)
        tvStoreMessage = findViewById(R.id.tvStoreMessage)
        progressStore = findViewById(R.id.progressStore)
        btnAddStore = findViewById(R.id.btnAddStore)
    }

    // 버튼 이벤트
    private fun initListeners() {

        findViewById<View>(R.id.btnBack)
            .setOnClickListener {
                finish()
            }

        btnAddStore.setOnClickListener {

            if (!busy) {
                showStoreDialog()
            }
        }

        tvStoreMessage.setOnClickListener {

            if (!busy) {
                loadStores()
            }
        }
    }

    // 내 매장 목록 조회
    private fun loadStores() {

        if (busy) return

        lifecycleScope.launch {

            setLoading(true)

            layoutStores.removeAllViews()
            tvStoreMessage.visibility = View.GONE

            try {

                val result = storeRepository.getMyStores()

                result.onSuccess { stores ->

                    displayStores(stores)
                    btnAddStore.isEnabled = true
                }

                result.onFailure { error ->

                    handleError(error)

                    tvStoreCount.text = "매장 조회 실패"

                    tvStoreMessage.text =
                        "매장 정보를 불러오지 못했습니다.\n" +
                                "다시 시도하려면 눌러주세요."

                    tvStoreMessage.visibility = View.VISIBLE
                }

            } finally {
                setLoading(false)
            }
        }
    }

    // 매장 목록 표시
    private fun displayStores(stores: List<Store>) {

        layoutStores.removeAllViews()

        val activeStores = stores.filter {
            it.status == "ACTIVE"
        }

        tvStoreCount.text =
            "운영 중인 매장 ${activeStores.size}개"

        if (activeStores.isEmpty()) {

            tvStoreMessage.text =
                "등록된 매장이 없습니다.\n새로운 매장을 등록해주세요."

            tvStoreMessage.visibility = View.VISIBLE

            return
        }

        tvStoreMessage.visibility = View.GONE

        activeStores.forEach { store ->

            layoutStores.addView(
                createStoreCard(store)
            )
        }
    }

    // 매장 카드 생성
    private fun createStoreCard(
        store: Store
    ): LinearLayout {

        val card = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(18), dp(18),
                dp(18), dp(18)
            )

            background = GradientDrawable().apply {

                setColor(
                    color(R.color.lastbite_background)
                )

                cornerRadius = dp(12).toFloat()

                setStroke(
                    dp(1),
                    color(R.color.lastbite_border)
                )
            }

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {

                bottomMargin = dp(16)
            }
        }

        val status = createText(
            "운영 중",
            12f,
            R.color.lastbite_primary
        )

        val name = createText(
            store.name,
            20f,
            R.color.lastbite_text,
            true
        )

        val address = createText(
            listOfNotNull(
                store.address,
                store.detailAddress
                    ?.takeIf { it.isNotBlank() }
            ).joinToString(" "),
            14f,
            R.color.lastbite_text_secondary
        )

        val phone = createText(
            store.phone,
            14f,
            R.color.lastbite_text_secondary
        )

        card.addView(status)
        card.addView(name)
        card.addView(address)
        card.addView(phone)

        if (!store.description.isNullOrBlank()) {

            card.addView(
                createText(
                    store.description,
                    14f,
                    R.color.lastbite_text_secondary
                )
            )
        }

        val buttonLayout = LinearLayout(this).apply {

            orientation = LinearLayout.HORIZONTAL

            setPadding(0, dp(12), 0, 0)
        }

        val btnEdit = Button(this).apply {

            text = "매장 수정"

            backgroundTintList =
                ContextCompat.getColorStateList(
                    this@StoreActivity,
                    R.color.lastbite_primary_light
                )

            setTextColor(
                color(R.color.lastbite_primary)
            )

            layoutParams = LinearLayout.LayoutParams(
                0,
                dp(48),
                1f
            ).apply {

                marginEnd = dp(8)
            }

            setOnClickListener {

                if (!busy) {
                    showStoreDialog(store)
                }
            }
        }

        val btnDeactivate = Button(this).apply {

            text = "비활성화"

            backgroundTintList =
                ContextCompat.getColorStateList(
                    this@StoreActivity,
                    R.color.lastbite_surface
                )

            setTextColor(
                color(R.color.lastbite_error)
            )

            layoutParams = LinearLayout.LayoutParams(
                0,
                dp(48),
                1f
            )

            setOnClickListener {

                if (!busy) {
                    showDeactivateDialog(store)
                }
            }
        }

        buttonLayout.addView(btnEdit)
        buttonLayout.addView(btnDeactivate)

        card.addView(buttonLayout)

        return card
    }

    // 매장 등록 및 수정 다이얼로그
    private fun showStoreDialog(
        store: Store? = null
    ) {

        val form = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(24), dp(8),
                dp(24), dp(8)
            )
        }

        val etName = createEditText(
            "매장명",
            store?.name.orEmpty()
        )

        val etDescription = createEditText(
            "매장 설명",
            store?.description.orEmpty()
        ).apply {

            inputType =
                InputType.TYPE_CLASS_TEXT or
                        InputType.TYPE_TEXT_FLAG_MULTI_LINE

            minLines = 2
        }

        val etAddress = createEditText(
            "도로명주소",
            store?.address.orEmpty()
        ).apply {

            isFocusable = false
            isClickable = true
        }

        var selectedAddress = store?.address.orEmpty()

        val btnSearchAddress = Button(this).apply {

            text = "주소 검색"

            setOnClickListener {

                showAddressSearchDialog { address ->

                    selectedAddress = address

                    etAddress.setText(address)
                }
            }
        }

        etAddress.setOnClickListener {

            btnSearchAddress.performClick()
        }

        val etDetailAddress = createEditText(
            "상세주소",
            store?.detailAddress.orEmpty()
        )

        val etPhone = createEditText(
            "전화번호",
            store?.phone.orEmpty()
        ).apply {

            inputType = InputType.TYPE_CLASS_PHONE
        }

        form.addView(etName)
        form.addView(etDescription)
        form.addView(etAddress)
        form.addView(btnSearchAddress)
        form.addView(etDetailAddress)
        form.addView(etPhone)

        val scrollView = ScrollView(this).apply {

            addView(form)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(
                if (store == null) {
                    "매장 등록"
                } else {
                    "매장 정보 수정"
                }
            )
            .setView(scrollView)
            .setNegativeButton("취소", null)
            .setPositiveButton("저장", null)
            .create()

        dialog.setOnShowListener {

            val saveButton = dialog.getButton(
                AlertDialog.BUTTON_POSITIVE
            )

            saveButton.setOnClickListener {

                if (busy) return@setOnClickListener

                val name =
                    etName.text.toString().trim()

                val description =
                    etDescription.text.toString().trim()

                val detailAddress =
                    etDetailAddress.text.toString().trim()

                val phone =
                    etPhone.text.toString().trim()

                if (name.isBlank() || name.length > 100) {

                    etName.error =
                        "매장명을 100자 이내로 입력해주세요."

                    return@setOnClickListener
                }

                if (description.length > 2000) {

                    etDescription.error =
                        "설명은 2000자 이내로 입력해주세요."

                    return@setOnClickListener
                }

                if (selectedAddress.isBlank()) {

                    showMessage("주소를 검색해주세요.")

                    return@setOnClickListener
                }

                if (detailAddress.length > 100) {

                    etDetailAddress.error =
                        "상세주소는 100자 이내로 입력해주세요."

                    return@setOnClickListener
                }

                val phonePattern =
                    Regex("^[0-9]{2,4}-?[0-9]{3,4}-?[0-9]{4}$")

                if (!phonePattern.matches(phone)) {

                    etPhone.error =
                        "올바른 전화번호를 입력해주세요."

                    return@setOnClickListener
                }

                val request = StoreRequest(
                    name = name,
                    description = description.ifBlank { null },
                    address = selectedAddress,
                    detailAddress = detailAddress.ifBlank { null },
                    phone = phone
                )

                lifecycleScope.launch {

                    setLoading(true)

                    saveButton.isEnabled = false

                    dialog.getButton(
                        AlertDialog.BUTTON_NEGATIVE
                    ).isEnabled = false

                    dialog.setCancelable(false)

                    val fields = listOf(
                        etName,
                        etDescription,
                        etAddress,
                        etDetailAddress,
                        etPhone,
                        btnSearchAddress
                    )

                    fields.forEach {
                        it.isEnabled = false
                    }

                    var saved = false

                    try {

                        val result = if (store == null) {

                            storeRepository.createStore(request)

                        } else {

                            storeRepository.updateStore(
                                store.storeId,
                                request
                            )
                        }

                        result.onSuccess {

                            saved = true

                            showMessage(
                                if (store == null) {
                                    "매장이 등록되었습니다."
                                } else {
                                    "매장 정보가 수정되었습니다."
                                }
                            )

                            dialog.dismiss()
                        }

                        result.onFailure { error ->

                            handleError(error)
                        }

                    } finally {

                        setLoading(false)

                        if (dialog.isShowing) {

                            saveButton.isEnabled = true

                            dialog.getButton(
                                AlertDialog.BUTTON_NEGATIVE
                            ).isEnabled = true

                            dialog.setCancelable(true)

                            fields.forEach {
                                it.isEnabled = true
                            }
                        }
                    }

                    if (saved) {
                        loadStores()
                    }
                }
            }
        }

        dialog.show()
    }

    // 도로명주소 검색
    private fun showAddressSearchDialog(
        onSelected: (String) -> Unit
    ) {

        val container = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(20), dp(8),
                dp(20), dp(8)
            )
        }

        val etKeyword = createEditText(
            "도로명 또는 건물명",
            ""
        )

        val btnSearch = Button(this).apply {

            text = "검색"
        }

        val resultLayout = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL
        }

        val scrollView = ScrollView(this).apply {

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(280)
            )

            addView(resultLayout)
        }

        container.addView(etKeyword)
        container.addView(btnSearch)
        container.addView(scrollView)

        val dialog = AlertDialog.Builder(this)
            .setTitle("도로명주소 검색")
            .setView(container)
            .setNegativeButton("닫기", null)
            .create()

        btnSearch.setOnClickListener {

            val keyword =
                etKeyword.text.toString().trim()

            if (keyword.isBlank()) {

                etKeyword.error =
                    "검색어를 입력해주세요."

                return@setOnClickListener
            }

            lifecycleScope.launch {

                btnSearch.isEnabled = false
                etKeyword.isEnabled = false

                resultLayout.removeAllViews()

                resultLayout.addView(
                    createText(
                        "주소 검색 중...",
                        14f,
                        R.color.lastbite_text_secondary
                    )
                )

                try {

                    val result =
                        storeRepository.searchAddresses(keyword)

                    if (!dialog.isShowing) {
                        return@launch
                    }

                    resultLayout.removeAllViews()

                    result.onSuccess { addresses ->

                        if (addresses.isEmpty()) {

                            resultLayout.addView(
                                createText(
                                    "검색 결과가 없습니다.",
                                    14f,
                                    R.color.lastbite_text_secondary
                                )
                            )
                        }

                        addresses.forEach { address ->

                            val item = createText(
                                "${address.roadAddress}\n" +
                                        "${address.buildingName.orEmpty()}\n" +
                                        "우편번호: ${address.zipCode.orEmpty()}",
                                14f,
                                R.color.lastbite_text
                            ).apply {

                                setPadding(
                                    dp(8), dp(16),
                                    dp(8), dp(16)
                                )

                                setOnClickListener {

                                    onSelected(
                                        address.roadAddress
                                    )

                                    dialog.dismiss()
                                }
                            }

                            resultLayout.addView(item)

                            resultLayout.addView(
                                View(this@StoreActivity).apply {

                                    layoutParams =
                                        LinearLayout.LayoutParams(
                                            -1,
                                            dp(1)
                                        )

                                    setBackgroundColor(
                                        color(R.color.lastbite_border)
                                    )
                                }
                            )
                        }
                    }

                    result.onFailure { error ->

                        handleError(error)

                        resultLayout.addView(
                            createText(
                                "주소 검색에 실패했습니다.",
                                14f,
                                R.color.lastbite_error
                            )
                        )
                    }

                } finally {

                    btnSearch.isEnabled = true
                    etKeyword.isEnabled = true
                }
            }
        }

        dialog.show()
    }

    // 매장 비활성화 확인
    private fun showDeactivateDialog(
        store: Store
    ) {

        AlertDialog.Builder(this)
            .setTitle("매장 비활성화")
            .setMessage(
                "${store.name} 매장을 비활성화하시겠습니까?\n\n" +
                        "비활성화된 매장은 운영 중인 목록에서 제외됩니다."
            )
            .setNegativeButton("취소", null)
            .setPositiveButton("비활성화") { _, _ ->

                deactivateStore(store.storeId)
            }
            .show()
    }

    // 매장 비활성화 API 호출
    private fun deactivateStore(
        storeId: Long
    ) {

        if (busy) return

        lifecycleScope.launch {

            setLoading(true)

            var success = false

            try {

                val result =
                    storeRepository.deactivateStore(storeId)

                result.onSuccess {

                    success = true

                    showMessage(
                        "매장이 비활성화되었습니다."
                    )
                }

                result.onFailure { error ->

                    handleError(error)
                }

            } finally {

                setLoading(false)
            }

            if (success) {
                loadStores()
            }
        }
    }

    // 오류 및 인증 만료 처리
    private fun handleError(
        error: Throwable
    ) {

        val statusCode =
            (error as? StoreApiException)?.statusCode

        when (statusCode) {

            401 -> {

                authRepository.logout()

                showMessage("다시 로그인해주세요.")

                startActivity(
                    Intent(
                        this,
                        LoginActivity::class.java
                    ).apply {

                        flags =
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                )

                finish()
            }

            403 -> {

                showMessage("접근 권한이 없습니다.")

                finish()
            }

            else -> {

                showMessage(
                    error.message
                        ?: "요청 처리에 실패했습니다."
                )
            }
        }
    }

    // 로딩 상태
    private fun setLoading(
        loading: Boolean
    ) {

        busy = loading

        progressStore.visibility =
            if (loading) {
                View.VISIBLE
            } else {
                View.GONE
            }

        if (loading) {
            btnAddStore.isEnabled = false
        } else {
            btnAddStore.isEnabled =
                tvStoreCount.text.toString()
                    .startsWith("운영 중인 매장")
        }
    }

    // TextView 생성
    private fun createText(
        value: String,
        size: Float,
        colorRes: Int,
        bold: Boolean = false
    ): TextView {

        return TextView(this).apply {

            text = value
            textSize = size

            setTextColor(color(colorRes))

            if (bold) {
                setTypeface(
                    null,
                    Typeface.BOLD
                )
            }

            setPadding(
                0, dp(4),
                0, dp(4)
            )
        }
    }

    // EditText 생성
    private fun createEditText(
        hintText: String,
        value: String
    ): EditText {

        return EditText(this).apply {

            hint = hintText

            setText(value)

            textSize = 15f

            inputType = InputType.TYPE_CLASS_TEXT

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {

                bottomMargin = dp(12)
            }
        }
    }

    private fun color(
        resourceId: Int
    ): Int {

        return ContextCompat.getColor(
            this,
            resourceId
        )
    }

    private fun dp(value: Int): Int {

        return (
                value * resources.displayMetrics.density
                ).toInt()
    }

    private fun showMessage(message: String) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}