package com.example.lastbite.ui.home

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.res.ColorStateList
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

internal class AccountPage(private val activity: AppCompatActivity, title: String) {
    private val green = Color.rgb(53,107,69)
    private val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20),dp(20),dp(20),dp(24)) }
    private fun dp(n: Int) = (n * activity.resources.displayMetrics.density + .5f).toInt()
    private fun shape(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(16).toFloat() }
    private fun text(value: String, size: Float, bold: Boolean = false) = TextView(activity).apply {
        text = value; textSize = size; setTextColor(Color.rgb(38,38,38)); if (bold) setTypeface(null, Typeface.BOLD)
        setPadding(0,dp(6),0,dp(6))
    }
    init {
        val scroll = ScrollView(activity).apply { setBackgroundColor(Color.rgb(246,245,240)); isFillViewport = true; addView(body) }
        activity.setContentView(scroll)
        androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightStatusBars = true
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()); view.setPadding(bars.left,bars.top,bars.right,bars.bottom); insets
        }
        body.addView(text(title, 26f, true).apply { setTextColor(green) })
    }
    fun card(vararg lines: String, productId: Long? = null, profile: Boolean = false) {
        val panel = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; background = shape(Color.WHITE); setPadding(dp(18),dp(18),dp(18),dp(18)) }
        if (productId != null || profile) {
            val picture = ImageView(activity).apply {
                scaleType = if (profile) ImageView.ScaleType.CENTER_INSIDE else ImageView.ScaleType.CENTER_CROP
                background = shape(Color.rgb(237,243,233)); clipToOutline = true
                if (profile) setImageResource(com.example.lastbite.R.drawable.ic_person)
                else com.bumptech.glide.Glide.with(activity).load(ProductImages.source(productId ?: -1L)).centerCrop().into(this)
            }
            panel.addView(picture, LinearLayout.LayoutParams(if (profile) dp(64) else -1, dp(if (profile) 64 else 150)).apply { bottomMargin = dp(12) })
        }
        lines.forEachIndexed { index, line -> panel.addView(text(line, if(index == 0) 20f else 15f, index == 0)) }
        body.addView(panel, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(16); bottomMargin = dp(12) })
    }
    fun button(label: String, danger: Boolean = false, action: () -> Unit) {
        val tone = if (danger) Color.rgb(185,74,60) else green
        val button = Button(activity).apply { text = label; isAllCaps = false; setTextColor(Color.WHITE); background = shape(tone); backgroundTintList = ColorStateList.valueOf(tone); minHeight = dp(52); setOnClickListener { action() } }
        body.addView(button, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(12) })
    }
}
