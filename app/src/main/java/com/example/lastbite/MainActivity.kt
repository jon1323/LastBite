package com.example.lastbite

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.lastbite.data.model.MemberStatus
import com.example.lastbite.data.remote.RetrofitClient
import com.example.lastbite.data.repository.AuthRepository
import com.example.lastbite.ui.home.HomeActivity
import com.example.lastbite.ui.login.LoginActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        RetrofitClient.initialize(applicationContext)

        authRepository = AuthRepository(applicationContext)

        checkSession()
    }

    // 자동 로그인 확인
    private fun checkSession() {

        lifecycleScope.launch {

            val hasSession = withContext(Dispatchers.IO) {
                authRepository.isLoggedIn()
            }

            if (!hasSession) {

                moveToLogin()

                return@launch
            }

            val result = authRepository.restoreSession()

            result.onSuccess { member ->

                if (member.status == MemberStatus.ACTIVE) {

                    moveToHome()

                } else {

                    authRepository.logout()

                    moveToLogin()
                }
            }

            result.onFailure { error ->

                val statusCode =
                    (error as? AuthRepository.AuthApiException)
                        ?.statusCode

                if (statusCode == 401 || statusCode == 403) {

                    authRepository.logout()

                    moveToLogin()

                } else {

                    showConnectionError()
                }
            }
        }
    }

    // 서버 연결 실패 처리
    private fun showConnectionError() {

        AlertDialog.Builder(this)
            .setTitle("로그인 확인 실패")
            .setMessage(
                "서버에 연결하거나 로그인 정보를 확인하지 못했습니다."
            )
            .setPositiveButton("다시 시도") { _, _ ->

                checkSession()
            }
            .setNegativeButton("다시 로그인") { _, _ ->

                authRepository.logout()

                moveToLogin()
            }
            .setCancelable(false)
            .show()
    }

    // 로그인 화면 이동
    private fun moveToLogin() {

        moveToActivity(LoginActivity::class.java)
    }

    // 공통 홈 화면 이동
    private fun moveToHome() {

        moveToActivity(HomeActivity::class.java)
    }

    // 화면 이동 기록 초기화
    private fun moveToActivity(target: Class<*>) {

        val intent = Intent(this, target)

        intent.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)

        finish()
    }
}