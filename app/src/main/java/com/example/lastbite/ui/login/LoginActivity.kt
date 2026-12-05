package com.example.lastbite.ui.login
import android.content.Intent
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.util.Patterns
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.lastbite.R
import java.util.Locale
import com.example.lastbite.ui.home.HomeActivity
import com.example.lastbite.ui.seller.SellerActivity
class LoginActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        val root = findViewById<android.view.View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        val email = findViewById<EditText>(R.id.email)
        val password = findViewById<EditText>(R.id.password)
        findViewById<CheckBox>(R.id.showPassword).setOnCheckedChangeListener { button, checked ->
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(if (checked) R.drawable.eh_auth_eye_off else R.drawable.eh_auth_eye, 0, 0, 0)
            button.text = if (checked) "비밀번호 숨기기" else "비밀번호 보기"
            password.transformationMethod = if (checked) null else PasswordTransformationMethod.getInstance()
            password.setSelection(password.text.length)
        }
        findViewById<Button>(R.id.signup).setOnClickListener {
            startActivity(Intent(this, SignupActivity::class.java))
        }
        findViewById<Button>(R.id.login).setOnClickListener {
            val address = email.text.toString().trim().lowercase(Locale.ROOT)
            val pw = password.text.toString()
            if (!Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
                email.error = "올바른 이메일을 입력하세요"
                return@setOnClickListener
            }
            if (pw.isEmpty()) {
                password.error = "비밀번호를 입력하세요"
                return@setOnClickListener
            }
            val loginButton = findViewById<Button>(R.id.login)
            loginButton.isEnabled = false
            Thread {
                val role = runCatching { DemoAuthStore.login(this, address, pw) }.getOrNull()
                runOnUiThread result@{
                    if (isFinishing || isDestroyed) return@result
                    loginButton.isEnabled = true
            if (role == null) {
                Toast.makeText(this, "이메일 또는 비밀번호가 일치하지 않습니다.", Toast.LENGTH_SHORT).show()
                return@result
            }
            val destination = if (role == "seller") SellerActivity::class.java else HomeActivity::class.java
            startActivity(Intent(this, destination))
            finish()
                }
            }.start()
        }
    }
}
