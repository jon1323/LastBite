package com.example.lastbite.data.model

// 회원 유형
enum class MemberRole {
    CONSUMER,
    SELLER
}

// 회원 상태
enum class MemberStatus {
    ACTIVE,
    INACTIVE,
    SUSPENDED
}

// 회원가입 요청
data class SignupRequest(
    val email: String,
    val password: String,
    val name: String,
    val phone: String,
    val role: MemberRole
)

// 회원가입 응답
data class SignupResponse(
    val memberId: Long,
    val email: String,
    val name: String,
    val role: MemberRole,
    val message: String
)

// 로그인 요청
data class LoginRequest(
    val email: String,
    val password: String
)

// 로그인 응답
data class LoginResponse(
    val accessToken: String,
    val tokenType: String,
    val expiresIn: Long,
    val member: MemberResponse
)

// 회원 정보 응답
data class MemberResponse(
    val memberId: Long,
    val email: String,
    val name: String,
    val phone: String,
    val role: MemberRole,
    val status: MemberStatus,
    val createdAt: String
)

// 서버 오류 응답
data class ErrorResponse(
    val status: Int? = null,
    val code: String? = null,
    val message: String? = null,
    val timestamp: String? = null
)