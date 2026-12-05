package com.example.lastbite.ui.login

// 개발 시연 전용: 프로세스 종료 시 계정 삭제. 실제 인증은 서버에서 처리해야 함.
internal object DemoAuthStore {
    private data class Account(val name: String, val password: String, val role: String)
    private val accounts = mutableMapOf<String, Account>()
    fun register(name: String, email: String, password: String, role: String): Boolean {
        if (accounts.containsKey(email)) return false
        accounts[email] = Account(name, password, role)
        return true
    }
    fun login(email: String, password: String): String? =
        accounts[email]?.takeIf { it.password == password }?.role
}
