package com.example.lastbite.data.repository

import android.content.Context
import com.example.lastbite.data.local.SessionManager
import com.example.lastbite.data.model.ErrorResponse
import com.example.lastbite.data.model.LoginRequest
import com.example.lastbite.data.model.LoginResponse
import com.example.lastbite.data.model.MemberResponse
import com.example.lastbite.data.model.MemberStatus
import com.example.lastbite.data.model.SignupRequest
import com.example.lastbite.data.model.SignupResponse
import com.example.lastbite.data.remote.RetrofitClient
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

class AuthRepository(context: Context) {

    private val sessionManager =
        SessionManager(context.applicationContext)

    private val gson = Gson()

    init {
        RetrofitClient.initialize(context)
    }

    // ==============================
    // 회원가입
    // ==============================

    suspend fun signup(
        signupRequest: SignupRequest
    ): Result<SignupResponse> {

        return request {

            RetrofitClient.apiService.signup(
                signupRequest
            )
        }
    }


    // ==============================
    // 로그인
    // ==============================

    suspend fun login(
        loginRequest: LoginRequest
    ): Result<LoginResponse> =
        withContext(Dispatchers.IO) {

            val result = request {

                RetrofitClient.apiService.login(
                    loginRequest
                )
            }

            if (result.isFailure) {

                return@withContext result
            }

            val loginResponse = result.getOrThrow()

            try {

                // 회원 상태 확인
                check(
                    loginResponse.member.status ==
                            MemberStatus.ACTIVE
                ) {
                    "사용할 수 없는 회원 계정입니다."
                }

                // JWT 암호화 저장
                sessionManager.saveSession(
                    loginResponse
                )

                Result.success(loginResponse)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                sessionManager.clearSession()

                Result.failure(
                    IllegalStateException(
                        "로그인 정보를 저장하지 못했습니다."
                    )
                )
            }
        }


    // ==============================
    // 로그인 회원 정보 조회
    // ==============================

    suspend fun getMyInfo(): Result<MemberResponse> {

        return request {

            RetrofitClient.apiService.getMyInfo()
        }
    }


    // ==============================
    // 자동 로그인 확인
    // ==============================

    suspend fun restoreSession(): Result<MemberResponse> =
        withContext(Dispatchers.IO) {

            if (!sessionManager.isLoggedIn()) {

                return@withContext Result.failure(
                    IllegalStateException(
                        "로그인이 필요합니다."
                    )
                )
            }

            getMyInfo()
        }


    // ==============================
    // 로컬 로그인 상태 확인
    // ==============================

    fun isLoggedIn(): Boolean {

        return sessionManager.isLoggedIn()
    }


    // ==============================
    // 로그아웃
    // ==============================

    fun logout() {

        sessionManager.clearSession()
    }


    // ==============================
    // 공통 API 요청 처리
    // ==============================

    private suspend fun <T> request(
        apiCall: suspend () -> Response<T>
    ): Result<T> =
        withContext(Dispatchers.IO) {

            if (!RetrofitClient.isConfigured) {

                return@withContext Result.failure(
                    IllegalStateException(
                        "서버 주소가 설정되지 않았습니다."
                    )
                )
            }

            try {

                val response = apiCall()

                if (response.isSuccessful) {

                    val body = response.body()

                    if (body != null) {

                        Result.success(body)

                    } else {

                        Result.failure(
                            IllegalStateException(
                                "서버 응답 데이터가 없습니다."
                            )
                        )
                    }

                } else {

                    val message = getErrorMessage(response)

                    // 인증이 필요한 API에서 401 발생
                    val requestPath =
                        response.raw().request.url.encodedPath

                    val isAuthRequest =
                        requestPath == "/api/auth/login" ||
                                requestPath == "/api/auth/signup"

                    if (
                        response.code() == 401 &&
                        !isAuthRequest
                    ) {

                        sessionManager.clearSession()
                    }

                    Result.failure(
                        AuthApiException(
                            response.code(),
                            message
                        )
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: IOException) {

                Result.failure(
                    IOException(
                        "서버에 연결할 수 없습니다. " +
                                "인터넷 연결을 확인해 주세요."
                    )
                )

            } catch (e: Exception) {

                Result.failure(
                    IllegalStateException(
                        "서버 응답을 처리하는 중 " +
                                "오류가 발생했습니다."
                    )
                )
            }
        }


    // ==============================
    // 서버 오류 메시지 처리
    // ==============================

    private fun getErrorMessage(
        response: Response<*>
    ): String {

        val serverMessage = try {

            val errorBody =
                response.errorBody()?.string()

            if (!errorBody.isNullOrBlank()) {

                gson.fromJson(
                    errorBody,
                    ErrorResponse::class.java
                )?.message

            } else {

                null
            }

        } catch (e: Exception) {

            null
        }

        return when (response.code()) {

            429 ->
                "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."

            500, 502, 503, 504 ->
                "서버에 문제가 발생했습니다. 잠시 후 다시 시도해 주세요."

            else -> {

                serverMessage
                    ?.takeIf { it.isNotBlank() }
                    ?: when (response.code()) {

                        400 ->
                            "입력 정보를 다시 확인해 주세요."

                        401 ->
                            "로그인 정보를 확인해 주세요."

                        403 ->
                            "접근 권한이 없습니다."

                        404 ->
                            "요청한 정보를 찾을 수 없습니다."

                        409 ->
                            "이미 등록된 정보입니다."

                        else ->
                            "요청에 실패했습니다. (${response.code()})"
                    }
            }
        }
    }

    // HTTP 오류 상태 관리
    class AuthApiException(
        val statusCode: Int,
        message: String
    ) : Exception(message)
}