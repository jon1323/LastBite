package com.example.lastbite.ui.mypage

import android.content.Intent
import android.graphics.Typeface
import android.view.Gravity
import android.text.method.PasswordTransformationMethod
import android.widget.ImageView
import android.widget.EditText
import android.widget.ScrollView
import android.text.InputType
import android.view.WindowManager
import com.example.lastbite.data.remote.RetrofitClient
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.lastbite.R
import com.example.lastbite.data.model.MemberResponse
import com.example.lastbite.data.model.MemberRole
import com.example.lastbite.data.model.MemberStatus
import com.example.lastbite.data.repository.AuthRepository
import com.example.lastbite.ui.login.LoginActivity
import com.example.lastbite.ui.reservation.ReservationActivity
import com.example.lastbite.ui.seller.SellerActivity
import com.example.lastbite.ui.seller.ProductRegisterActivity
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Job
import android.graphics.drawable.GradientDrawable
import com.example.lastbite.ui.store.StoreActivity


class MyPageActivity : AppCompatActivity() {
    private var accountBusy = false
    private var accountDialog: AlertDialog? = null


    private lateinit var authRepository: AuthRepository

    private lateinit var tvName: TextView
    private lateinit var tvEmail: TextView
    private lateinit var tvRole: TextView

    private lateinit var layoutSeller: LinearLayout
    private lateinit var layoutConsumer: LinearLayout

    private lateinit var progressMyPage: ProgressBar

    private var currentMember: MemberResponse? = null
    private var memberLoadJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_my_page)

        authRepository = AuthRepository(applicationContext)

        setupWindowInsets()
        initViews()
        initListeners()
    }

    override fun onResume() {
        super.onResume()

        loadMemberInfo()
    }

    // 시스템 화면 영역 처리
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

    // 화면 요소 연결
    private fun initViews() {

        tvName = findViewById(R.id.tvMemberName)
        tvEmail = findViewById(R.id.tvMemberEmail)
        tvRole = findViewById(R.id.tvMemberRole)

        layoutSeller = findViewById(R.id.layoutSeller)
        layoutConsumer = findViewById(R.id.layoutConsumer)

        progressMyPage =
            findViewById(R.id.progressMyPage)
    }

    // 버튼 이벤트
    private fun initListeners() {

        findViewById<View>(R.id.btnBack)
            .setOnClickListener {

                finish()
            }

        findViewById<View>(R.id.btnReservationHistory)
            .setOnClickListener {

                if (currentMember?.role == MemberRole.CONSUMER) {

                    startActivity(
                        Intent(
                            this,
                            ReservationActivity::class.java
                        )
                    )
                }
            }

        findViewById<View>(R.id.btnSettings).setOnClickListener { showMemberInfo() }

        // 내 정보 확인
        findViewById<View>(R.id.btnMyInfo)
            .setOnClickListener {

                showMemberInfo()
            }

        // 내 매장 관리
        findViewById<View>(R.id.btnMyStore)
            .setOnClickListener {

                if (isSeller()) {

                    startActivity(
                        Intent(
                            this,
                            StoreActivity::class.java
                        )
                    )
                }
            }

        // 상품 등록
        findViewById<View>(R.id.btnProductRegister)
            .setOnClickListener {

                if (isSeller()) {

                    startActivity(
                        Intent(
                            this,
                            ProductRegisterActivity::class.java
                        )
                    )
                }
            }

        // 내 상품 관리
        findViewById<View>(R.id.btnMyProducts)
            .setOnClickListener {

                if (isSeller()) {

                    startActivity(
                        Intent(
                            this,
                            SellerActivity::class.java
                        )
                    )
                }
            }

        // 판매 예약 관리
        findViewById<View>(R.id.btnSellerReservations)
            .setOnClickListener {

                if (isSeller()) {

                    startActivity(
                        Intent(
                            this,
                            ReservationActivity::class.java
                        ).putExtra("sellerMode", true)
                    )
                }
            }

        // 로그아웃
        findViewById<View>(R.id.btnLogout)
            .setOnClickListener {

                showLogoutDialog()
            }
    }

    // 실제 회원 정보 조회
    private fun loadMemberInfo() {

        memberLoadJob?.cancel()
        memberLoadJob = lifecycleScope.launch {

            currentMember = null

            progressMyPage.visibility = View.VISIBLE

            layoutSeller.visibility = View.GONE
            layoutConsumer.visibility = View.GONE

            tvName.text = "회원 정보 확인 중..."
            tvEmail.text = ""
            tvRole.text = ""
            tvRole.visibility = View.GONE

            try {

                val result = authRepository.restoreSession()

                result.onSuccess { member ->

                    if (member.status != MemberStatus.ACTIVE) {

                        logout()

                    } else {

                        currentMember = member

                        displayMemberInfo(member)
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

                        showMessage(
                            "다시 로그인해 주세요."
                        )

                        logout()

                    } else {

                        tvName.text = "회원 정보 조회 실패"

                        showRetryDialog()
                    }
                }

            } finally {

                progressMyPage.visibility = View.GONE
            }
        }
    }

    // 회원 정보 및 권한별 메뉴 표시
    private fun displayMemberInfo(
        member: MemberResponse
    ) {

        tvName.text = "${member.name}님"

        tvEmail.text = member.email

        tvRole.visibility = View.VISIBLE

        // 회원 유형 표시
        val isSeller = member.role == MemberRole.SELLER

        tvRole.text = if (isSeller) {
            "판매자 회원"
        } else {
            "일반 회원"
        }

// 회원 유형별 글씨 색상
        tvRole.setTextColor(
            ContextCompat.getColor(this, if (isSeller) R.color.lastbite_seller else R.color.lastbite_consumer)
        )

// 회원 유형별 배경 디자인
        tvRole.background = GradientDrawable().apply {

            cornerRadius = 8f * resources.displayMetrics.density

            setColor(
                ContextCompat.getColor(this@MyPageActivity, if (isSeller) R.color.lastbite_seller_background else R.color.lastbite_consumer_background)
            )
        }

        layoutConsumer.visibility =
            if (member.role == MemberRole.CONSUMER) {
                View.VISIBLE
            } else {
                View.GONE
            }

        layoutSeller.visibility =
            if (member.role == MemberRole.SELLER) {
                View.VISIBLE
            } else {
                View.GONE
            }
    }

    // 내 정보 상세 표시
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun tint(id: Int) = ContextCompat.getColor(this, id)
    private fun rounded(id: Int, radius: Int = 12) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(tint(id))
    }
    private fun accountPanel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(24), dp(24), dp(24))
        isFocusableInTouchMode = true
    }
    private fun textLine(value: String, size: Float, color: Int = R.color.lastbite_text,
                         bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(tint(color))
        if (bold) setTypeface(null, Typeface.BOLD)
    }
    private fun LinearLayout.space(n: Int) { addView(View(this@MyPageActivity), LinearLayout.LayoutParams(1, dp(n))) }
    private fun LinearLayout.rule() { addView(View(this@MyPageActivity).apply {
        setBackgroundColor(tint(R.color.lastbite_border))
    }, LinearLayout.LayoutParams(-1, dp(1))) }
    private fun action(value: String, primary: Boolean = true) = TextView(this).apply {
        text = value; textSize = 15f; gravity = Gravity.CENTER
        setTypeface(null, Typeface.BOLD); minHeight = dp(48)
        setTextColor(tint(if (primary) R.color.lastbite_text_white else R.color.lastbite_text))
        background = rounded(if (primary) R.color.lastbite_primary else R.color.lastbite_surface)
        isClickable = true; isFocusable = true
    }
    private fun header(panel: LinearLayout, title: String, close: () -> Unit) {
        panel.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(textLine(title, 21f, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(textLine("×", 28f, R.color.lastbite_text_secondary).apply {
                gravity = Gravity.CENTER; contentDescription = "닫기"; setOnClickListener { close() }
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
        })
    }
    private fun field(panel: LinearLayout, label: String, value: String = "",
                      type: Int = InputType.TYPE_CLASS_TEXT, password: Boolean = false): EditText {
        panel.space(12)
        panel.addView(textLine(label, 13f, bold = true)); panel.space(6)
        val edit = EditText(this).apply {
            inputType = type; setSingleLine(true); setText(value); textSize = 15f
            setTextColor(tint(R.color.lastbite_text)); setPadding(dp(14), dp(10), dp(10), dp(10))
            background = null; minHeight = dp(50)
            if (password) transformationMethod = PasswordTransformationMethod.getInstance()
        }
        panel.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = rounded(R.color.lastbite_surface)
            addView(edit, LinearLayout.LayoutParams(0, -2, 1f))
            if (password) addView(textLine("표시", 12f, R.color.lastbite_primary, true).apply {
                gravity = Gravity.CENTER; contentDescription = "비밀번호 표시"
                setOnClickListener {
                    val hidden = edit.transformationMethod != null
                    edit.transformationMethod = if (hidden) null else PasswordTransformationMethod.getInstance()
                    text = if (hidden) "숨기기" else "표시"
                    contentDescription = "비밀번호 $text"
                    edit.setSelection(edit.text.length)
                }
            }, LinearLayout.LayoutParams(dp(56), dp(48)))
        })
        return edit
    }
    private fun openAccount(panel: LinearLayout, secure: Boolean = false): AlertDialog {
        val dialog = AlertDialog.Builder(this).setView(ScrollView(this).apply {
            isFillViewport = false; addView(panel)
        }).create()
        accountDialog = dialog
        if (secure) dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(rounded(R.color.lastbite_background, 24))
            setLayout((resources.displayMetrics.widthPixels - dp(32)).coerceAtMost(dp(420)), -2)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            if (secure) addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        panel.requestFocus()
        return dialog
    }
    private fun showMemberInfo() {
        if (accountBusy || accountDialog?.isShowing == true) return
        val member = currentMember ?: return
        val panel = accountPanel()
        header(panel, "내 정보 관리") { if (!accountBusy) accountDialog?.dismiss() }
        panel.space(12)
        val seller = member.role == MemberRole.SELLER
        panel.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(textLine(member.name.take(1), 25f, R.color.lastbite_primary, true).apply {
                gravity = Gravity.CENTER; background = rounded(R.color.lastbite_primary_light, 40)
            }, LinearLayout.LayoutParams(dp(60), dp(60)))
            addView(LinearLayout(this@MyPageActivity).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0)
                addView(textLine(member.name, 19f, bold = true))
                addView(textLine(member.email, 13f, R.color.lastbite_text_secondary)); space(5)
                addView(textLine(if (seller) "판매자 회원" else "소비자 회원", 12f,
                    if (seller) R.color.lastbite_seller else R.color.lastbite_consumer, true).apply {
                    background = rounded(if (seller) R.color.lastbite_seller_background else R.color.lastbite_consumer_background, 20)
                    setPadding(dp(9), dp(4), dp(9), dp(4))
                }, LinearLayout.LayoutParams(-2, -2))
            }, LinearLayout.LayoutParams(0, -2, 1f))
        })
        panel.space(20); panel.rule(); panel.space(18)
        panel.addView(textLine("기본 정보", 14f, R.color.lastbite_primary, true))
        val name = field(panel, "이름", member.name)
        val phone = field(panel, "전화번호", member.phone.orEmpty(), InputType.TYPE_CLASS_PHONE)
        panel.space(18)
        val save = action("변경사항 저장"); panel.addView(save)
        panel.space(22); panel.rule(); panel.space(16)
        panel.addView(textLine("계정 보안", 14f, R.color.lastbite_primary, true)); panel.space(10)
        val security = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(8))
            addView(textLine("비밀번호 변경", 15f, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(textLine("›", 26f, R.color.lastbite_text_secondary))
        }
        panel.addView(security)
        val dialog = openAccount(panel)
        security.setOnClickListener { if (!accountBusy) { dialog.dismiss(); showPasswordChange() } }
        save.setOnClickListener {
            if (accountBusy) return@setOnClickListener
            val n = name.text.toString().trim(); val p = phone.text.toString().trim()
            if (n.isBlank() || n.length > 50) { name.error = "이름은 1~50자로 입력해 주세요."; return@setOnClickListener }
            if (!Regex("^01[016789]-?[0-9]{3,4}-?[0-9]{4}$").matches(p)) { phone.error = "전화번호를 확인해 주세요."; return@setOnClickListener }
            val body = JsonObject().apply { addProperty("name", n); addProperty("phone", p) }
            accountRequest(dialog, false, listOf(save, security, name, phone)) { RetrofitClient.apiService.updateMyInfo(body) }
        }
    }
    private fun showPasswordChange() {
        val panel = accountPanel()
        header(panel, "") { if (!accountBusy) accountDialog?.dismiss() }
        panel.addView(ImageView(this).apply {
            setImageResource(android.R.drawable.ic_lock_lock); setColorFilter(tint(R.color.lastbite_primary))
            background = rounded(R.color.lastbite_primary_light, 40); setPadding(dp(17), dp(17), dp(17), dp(17))
        }, LinearLayout.LayoutParams(dp(64), dp(64)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        panel.space(12)
        panel.addView(textLine("비밀번호 변경", 22f, bold = true).apply { gravity = Gravity.CENTER })
        panel.space(5)
        panel.addView(textLine("새로운 비밀번호를 설정해 주세요.", 13f, R.color.lastbite_text_secondary).apply { gravity = Gravity.CENTER })
        panel.space(12)
        val type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val old = field(panel, "현재 비밀번호", type = type, password = true)
        val next = field(panel, "새 비밀번호", type = type, password = true)
        panel.space(5); panel.addView(textLine("8자 이상 · UTF-8 최대 72바이트", 12f, R.color.lastbite_text_secondary))
        val confirm = field(panel, "새 비밀번호 확인", type = type, password = true)
        panel.space(18)
        panel.addView(textLine("변경 후 다시 로그인해야 합니다.", 13f).apply {
            background = rounded(R.color.lastbite_soft_beige); setPadding(dp(12), dp(12), dp(12), dp(12))
        })
        panel.space(18)
        val cancel = action("취소", false); val save = action("변경 완료")
        panel.addView(LinearLayout(this).apply {
            addView(cancel, LinearLayout.LayoutParams(0, -2, 1f))
            addView(save, LinearLayout.LayoutParams(0, -2, 2f).apply { leftMargin = dp(8) })
        })
        val dialog = openAccount(panel, true)
        cancel.setOnClickListener { if (!accountBusy) dialog.dismiss() }
        save.setOnClickListener {
            if (accountBusy) return@setOnClickListener
            val a = old.text.toString(); val b = next.text.toString()
            if (a.isBlank() || a.length > 72 || a.toByteArray(Charsets.UTF_8).size > 72) { old.error = "현재 비밀번호를 확인해 주세요."; return@setOnClickListener }
            if (b.isBlank() || b.length !in 8..72 || b.toByteArray(Charsets.UTF_8).size > 72 || a == b) { next.error = "기존과 다른 유효한 비밀번호를 입력해 주세요."; return@setOnClickListener }
            if (b != confirm.text.toString()) { confirm.error = "비밀번호가 일치하지 않습니다."; return@setOnClickListener }
            val body = JsonObject().apply { addProperty("currentPassword", a); addProperty("newPassword", b) }
            accountRequest(dialog, true, listOf(save, cancel, old, next, confirm)) { RetrofitClient.apiService.changePassword(body) }
        }
    }

    private fun accountRequest(dialog: AlertDialog, password: Boolean, controls: List<View>, call: suspend () -> retrofit2.Response<*>) {
        if (accountBusy) return
        accountBusy = true
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        controls.forEach { it.isEnabled = false; it.alpha = 0.6f }
        lifecycleScope.launch {
            try {
                val response = call()
                if (response.code() == 401) {
                    dialog.dismiss(); showMessage("다시 로그인해 주세요."); logout()
                } else if (password && response.code() == 204) {
                    dialog.dismiss(); showMessage("비밀번호가 변경되었습니다. 다시 로그인해 주세요."); logout()
                } else if (!password && response.code() == 200 && response.body() is MemberResponse) {
                    dialog.dismiss(); showMessage("회원정보가 수정되었습니다."); loadMemberInfo()
                } else if (response.code() >= 500 || response.isSuccessful) {
                    dialog.dismiss(); showMessage("변경 결과를 확인하지 못했습니다.")
                    if (password) logout() else loadMemberInfo()
                } else {
                    val message = runCatching { JsonParser.parseString(response.errorBody()?.string().orEmpty()).asJsonObject.get("message")?.asString }.getOrNull()
                    showMessage(message ?: "요청 실패 (${response.code()})")
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                dialog.dismiss(); showMessage("변경 결과를 확인하지 못했습니다. 다시 확인해 주세요.")
                if (password) logout() else loadMemberInfo()
            } finally {
                accountBusy = false
                if (dialog.isShowing) {
                    dialog.setCancelable(true)
                    controls.forEach { it.isEnabled = true; it.alpha = 1f }
                }
            }
        }
    }

    override fun onDestroy() {
        accountDialog?.dismiss()
        super.onDestroy()
    }

    // 판매자 여부 확인
    private fun isSeller(): Boolean {

        return currentMember?.role == MemberRole.SELLER
    }

    // 회원 정보 조회 재시도
    private fun showRetryDialog() {

        AlertDialog.Builder(this)
            .setTitle("회원 정보 조회 실패")
            .setMessage(
                "인터넷 연결을 확인해 주세요."
            )
            .setPositiveButton("다시 시도") { _, _ ->

                loadMemberInfo()
            }
            .setNegativeButton("닫기", null)
            .show()
    }

    // 로그아웃 확인
    private fun showLogoutDialog() {

        AlertDialog.Builder(this)
            .setTitle("로그아웃")
            .setMessage("로그아웃 하시겠습니까?")
            .setPositiveButton("로그아웃") { _, _ ->

                logout()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // 로그아웃 처리
    private fun logout() {

        memberLoadJob?.cancel()
        currentMember = null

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

    private fun showMessage(message: String) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}