package com.example.lastbite.ui.reservation

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID
import com.example.lastbite.ui.login.DemoAuthStore

// Single-device demo only. Server must enforce inventory and deadlines in production.
internal object DemoReservationStore {
    data class Entry(val id: String, val email: String, val productId: Long, val name: String,
        val store: String, val price: Int, val quantity: Int, val deadline: String, val cancelled: Boolean)
    private fun prefs(c: Context) = c.getSharedPreferences("eh_demo_reservations", Context.MODE_PRIVATE)
    private fun read(c: Context): List<Entry> {
        val a = JSONArray(prefs(c).getString("entries", "[]") ?: "[]")
        return (0 until a.length()).map { i -> a.getJSONObject(i).let { j ->
            Entry(j.getString("id"), j.getString("email"), j.getLong("productId"), j.getString("name"),
                j.getString("store"), j.getInt("price"), j.getInt("quantity"), j.getString("deadline"), j.getBoolean("cancelled"))
        } }
    }
    private fun save(c: Context, entries: List<Entry>): Boolean {
        val a = JSONArray()
        entries.forEach { e -> a.put(JSONObject().put("id", e.id).put("email", e.email)
            .put("productId", e.productId).put("name", e.name).put("store", e.store).put("price", e.price)
            .put("quantity", e.quantity).put("deadline", e.deadline).put("cancelled", e.cancelled)) }
        return prefs(c).edit().putString("entries", a.toString()).commit()
    }
    fun closed(deadline: String): Boolean {
        val parts = deadline.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return true
        val m = parts.getOrNull(1)?.toIntOrNull() ?: return true
        if (h !in 0..23 || m !in 0..59) return true
        val now = Calendar.getInstance()
        return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE) >= h * 60 + m
    }
    @Synchronized fun remaining(c: Context, id: Long, initial: Int): Int =
        (initial - read(c).filter { it.productId == id && !it.cancelled }.sumOf { it.quantity }).coerceAtLeast(0)
    @Synchronized fun mine(c: Context): List<Entry> = read(c).filter { it.email == DemoAuthStore.current()?.email }.reversed()
    @Synchronized fun reserve(c: Context, id: Long, name: String, store: String, price: Int, initial: Int, deadline: String, quantity: Int): String? {
        val user = DemoAuthStore.current() ?: return "로그인이 필요합니다."
        if (user.role != "consumer") return "소비자만 예약할 수 있습니다."
        if (id <= 0 || price <= 0 || quantity <= 0) return "상품 정보가 올바르지 않습니다."
        if (closed(deadline)) return "판매가 마감되었습니다."
        if (quantity > remaining(c, id, initial)) return "남은 재고가 부족합니다."
        val e = Entry(UUID.randomUUID().toString(), user.email, id, name, store, price, quantity, deadline, false)
        return if (save(c, read(c) + e)) null else "저장에 실패했습니다."
    }
    @Synchronized fun cancel(c: Context, id: String): Boolean {
        val email = DemoAuthStore.current()?.email ?: return false
        val all = read(c)
        if (all.none { it.id == id && it.email == email && !it.cancelled }) return false
        return save(c, all.map { if (it.id == id && it.email == email) it.copy(cancelled = true) else it })
    }
}
