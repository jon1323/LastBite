package com.example.lastbite.ui.home

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.lastbite.ui.login.DemoAuthStore
import com.example.lastbite.ui.login.LoginActivity
import com.example.lastbite.ui.reservation.ReservationActivity
import com.example.lastbite.ui.seller.SellerActivity

class MyPageActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val profile = DemoAuthStore.current()
        if (profile == null) { returnToLogin(); return }
        val page = AccountPage(this, "마이페이지")
        page.card("${profile.name}님", profile.email, if (profile.role == "seller") "판매자 회원" else "소비자 회원", profile = true)
        if (profile.role == "consumer") page.button("예약 내역") { startActivity(Intent(this, ReservationActivity::class.java)) }
        page.button(if (profile.role == "seller") "판매자 화면으로 돌아가기" else "홈으로 돌아가기") {
            val target = if (profile.role == "seller") SellerActivity::class.java else HomeActivity::class.java
            startActivity(Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)); finish()
        }
        page.button("로그아웃", danger = true) {
            androidx.appcompat.app.AlertDialog.Builder(this).setMessage("로그아웃 하시겠습니까?")
                .setNegativeButton("취소", null).setPositiveButton("로그아웃") { _, _ -> DemoAuthStore.logout(); returnToLogin() }.show()
        }
    }
    private fun returnToLogin() {
        startActivity(Intent(this, LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)); finish()
    }
}
