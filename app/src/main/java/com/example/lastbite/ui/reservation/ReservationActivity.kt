package com.example.lastbite.ui.reservation

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import com.example.lastbite.ui.home.AccountPage
import com.example.lastbite.ui.login.DemoAuthStore
import java.text.NumberFormat
import java.util.Locale

class ReservationActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }
    private fun render() {
        if (DemoAuthStore.current() == null) { finish(); return }
        val page = AccountPage(this, "예약 내역")
        val entries = DemoReservationStore.mine(this)
        val format = NumberFormat.getNumberInstance(Locale.KOREA)
        if (entries.isEmpty()) page.card("아직 예약 내역이 없어요", "홈에서 마감 할인 상품을 예약해 보세요.")
        entries.forEach { e ->
            page.card(if (e.cancelled) "예약 취소" else "예약 완료", e.name, e.store,
                "예약 수량 ${e.quantity}개", "예약 금액 ${format.format(e.price.toLong() * e.quantity)}원", "픽업 마감 ${e.deadline}", productId = e.productId)
            if (!e.cancelled) page.button("예약 취소 · ${e.name}", danger = true) {
                AlertDialog.Builder(this).setMessage("예약을 취소하시겠습니까?")
                    .setNegativeButton("아니요", null).setPositiveButton("예약 취소") { _, _ ->
                        val ok = DemoReservationStore.cancel(this, e.id)
                        Toast.makeText(this, if (ok) "예약이 취소되었습니다." else "취소에 실패했습니다.", Toast.LENGTH_SHORT).show()
                        render()
                    }.show()
            }
        }
        page.button("이전 화면으로 돌아가기") { finish() }
    }
}
