package com.example.lastbite.ui.login

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.lastbite.R
import com.example.lastbite.data.model.LoginRequest
import com.example.lastbite.data.model.MemberRole
import com.example.lastbite.data.repository.AuthRepository
import com.example.lastbite.ui.home.HomeActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText

    private lateinit var btnLogin: MaterialButton
    private lateinit var btnSignup: MaterialButton
    private lateinit var progressLogin: ProgressBar

    private lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_login)

        authRepository = AuthRepository(applicationContext)

        initViews()
        initListeners()
    }

    // 화면 요소 연결
    private fun initViews() {

        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)

        btnLogin = findViewById(R.id.btnLogin)
        btnSignup = findViewById(R.id.btnSignup)

        progressLogin =
            findViewById(R.id.progressLogin)
    }

    // 버튼 이벤트
    private fun initListeners() {

        btnLogin.setOnClickListener {
            login()
        }

        btnSignup.setOnClickListener {

            val intent = Intent(
                this,
                SignupActivity::class.java
            )

            startActivity(intent)
        }
    }

    // 로그인
    private fun login() {

        val input = etEmail.text.toString().trim()

        val email = when (input) {
            "seller" -> "seller@lastbite.com"
            "consumer" -> "consumer@lastbite.com"
            else -> input
        }

        val password = etPassword.text.toString()

        // 이메일 검증
        if (
            email.isBlank() ||
            email.length > 255 ||
            !Patterns.EMAIL_ADDRESS.matcher(email).matches()
        ) {

            etEmail.error =
                "올바른 이메일을 입력해 주세요."

            etEmail.requestFocus()

            return
        }

        // 비밀번호 검증
        if (
            password.isBlank() ||
            password.length > 72 ||
            password.toByteArray(Charsets.UTF_8).size > 72
        ) {

            etPassword.error =
                "비밀번호를 올바르게 입력해 주세요."

            etPassword.requestFocus()

            return
        }

        // 로그인 요청 데이터 생성
        val request = LoginRequest(
            email = email,
            password = password
        )

        // 실제 로그인 API 호출
        lifecycleScope.launch {

            setLoading(true)

            try {

                val result =
                    authRepository.login(request)

                result.onSuccess { response ->

                    val member = response.member

                    val role = member.role

                    if (
                        role != MemberRole.CONSUMER &&
                        role != MemberRole.SELLER
                    ) {
                        authRepository.logout()
                        showMessage("지원하지 않는 회원 유형입니다.")
                    } else {

                        etPassword.text?.clear()

                        showMessage(
                            "${member.name}님, 환영합니다."
                        )

                        moveToHome(role)
                    }
                }

                result.onFailure { error ->

                    showMessage(
                        error.message
                            ?: "로그인에 실패했습니다."
                    )
                }

            } finally {

                setLoading(false)
            }
        }
    }

    // 회원 유형에 따른 화면 이동
    private fun moveToHome(role: MemberRole) {

        val intent = Intent(
            this,
            HomeActivity::class.java
        )

        intent.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)

        finish()
    }

    // 로딩 상태 관리
    private fun setLoading(isLoading: Boolean) {

        progressLogin.visibility =
            if (isLoading) View.VISIBLE
            else View.GONE

        btnLogin.isEnabled = !isLoading
        btnSignup.isEnabled = !isLoading

        etEmail.isEnabled = !isLoading
        etPassword.isEnabled = !isLoading

        btnLogin.text =
            if (isLoading) "로그인 중..."
            else "로그인"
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