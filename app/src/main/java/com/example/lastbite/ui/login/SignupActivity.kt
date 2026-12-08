package com.example.lastbite.ui.login

import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.lastbite.R
import com.example.lastbite.data.model.MemberRole
import com.example.lastbite.data.model.SignupRequest
import com.example.lastbite.data.repository.AuthRepository
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

class SignupActivity : AppCompatActivity() {

    private lateinit var etName: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var etPasswordConfirm: TextInputEditText
    private lateinit var etPhone: TextInputEditText

    private lateinit var rgRole: RadioGroup

    private lateinit var btnBack: TextView
    private lateinit var btnSignup: MaterialButton
    private lateinit var progressSignup: ProgressBar

    private lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_signup)

        authRepository = AuthRepository(applicationContext)

        initViews()
        initListeners()
    }

    // 화면 요소 연결
    private fun initViews() {

        etName = findViewById(R.id.etName)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)

        etPasswordConfirm =
            findViewById(R.id.etPasswordConfirm)

        etPhone = findViewById(R.id.etPhone)

        rgRole = findViewById(R.id.rgRole)

        btnBack = findViewById(R.id.btnBack)
        btnSignup = findViewById(R.id.btnSignup)

        progressSignup =
            findViewById(R.id.progressSignup)
    }

    // 버튼 이벤트
    private fun initListeners() {

        btnBack.setOnClickListener {
            finish()
        }

        btnSignup.setOnClickListener {
            signup()
        }
    }

    // 회원가입
    private fun signup() {

        val name = etName.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        val passwordConfirm =
            etPasswordConfirm.text.toString()

        val phone = etPhone.text.toString().trim()

        // 회원 유형 확인
        val role = when (rgRole.checkedRadioButtonId) {

            R.id.rbConsumer -> MemberRole.CONSUMER

            R.id.rbSeller -> MemberRole.SELLER

            else -> {
                showMessage("회원 유형을 선택해 주세요.")
                return
            }
        }

        // 이름 검증
        if (name.isBlank() || name.length > 50) {

            etName.error = "이름을 1~50자로 입력해 주세요."
            etName.requestFocus()

            return
        }

        // 이메일 검증
        if (
            email.isBlank() ||
            email.length > 255 ||
            !Patterns.EMAIL_ADDRESS.matcher(email).matches()
        ) {

            etEmail.error = "올바른 이메일을 입력해 주세요."
            etEmail.requestFocus()

            return
        }

        // 비밀번호 검증
        if (
            password.isBlank() ||
            password.length !in 8..72
        ) {

            etPassword.error =
                "비밀번호는 8~72자로 입력해 주세요."

            etPassword.requestFocus()

            return
        }

        // BCrypt UTF-8 바이트 제한
        if (password.toByteArray(Charsets.UTF_8).size > 72) {

            etPassword.error =
                "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다."

            etPassword.requestFocus()

            return
        }

        // 비밀번호 일치 확인
        if (password != passwordConfirm) {

            etPasswordConfirm.error =
                "비밀번호가 일치하지 않습니다."

            etPasswordConfirm.requestFocus()

            return
        }

        // 전화번호 검증
        val phonePattern =
            Regex("^01[016789]-?[0-9]{3,4}-?[0-9]{4}$")

        if (!phonePattern.matches(phone)) {

            etPhone.error =
                "올바른 휴대전화 번호를 입력해 주세요."

            etPhone.requestFocus()

            return
        }

        // 회원가입 요청 데이터 생성
        val request = SignupRequest(
            email = email,
            password = password,
            name = name,
            phone = phone,
            role = role
        )

        // 실제 회원가입 API 호출
        lifecycleScope.launch {

            setLoading(true)

            try {

                val result =
                    authRepository.signup(request)

                result.onSuccess { response ->

                    showMessage(response.message)

                    // 회원가입 완료 후 로그인 화면 복귀
                    finish()
                }

                result.onFailure { error ->

                    showMessage(
                        error.message
                            ?: "회원가입에 실패했습니다."
                    )
                }

            } finally {

                setLoading(false)
            }
        }
    }

    // 로딩 상태 관리
    private fun setLoading(isLoading: Boolean) {

        progressSignup.visibility =
            if (isLoading) View.VISIBLE
            else View.GONE

        btnSignup.isEnabled = !isLoading
        btnBack.isEnabled = !isLoading

        etName.isEnabled = !isLoading
        etEmail.isEnabled = !isLoading
        etPassword.isEnabled = !isLoading
        etPasswordConfirm.isEnabled = !isLoading
        etPhone.isEnabled = !isLoading

        findViewById<View>(R.id.rbConsumer)
            .isEnabled = !isLoading

        findViewById<View>(R.id.rbSeller)
            .isEnabled = !isLoading

        btnSignup.text =
            if (isLoading) "가입 처리 중..."
            else "가입하기"
    }

    // 메시지 표시
    private fun showMessage(message: String) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}