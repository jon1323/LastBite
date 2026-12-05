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
class SignupActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        val root = findViewById<android.view.View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        val name = findViewById<EditText>(R.id.name)
        val email = findViewById<EditText>(R.id.email)
        val password = findViewById<EditText>(R.id.password)
        val confirm = findViewById<EditText>(R.id.confirm)
        val role = findViewById<RadioGroup>(R.id.role)
        findViewById<CheckBox>(R.id.showPassword).setOnCheckedChangeListener { button, checked ->
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(if (checked) R.drawable.eh_auth_eye_off else R.drawable.eh_auth_eye, 0, 0, 0)
            button.text = if (checked) "비밀번호 숨기기" else "비밀번호 보기"
            for (field in listOf(password, confirm)) {
                field.transformationMethod = if (checked) null else PasswordTransformationMethod.getInstance()
                field.setSelection(field.text.length)
            }
        }
        findViewById<Button>(R.id.back).setOnClickListener { finish() }
        findViewById<Button>(R.id.signup).setOnClickListener {
            val username = name.text.toString().trim()
            val address = email.text.toString().trim().lowercase(Locale.ROOT)
            val pw = password.text.toString()
            when {
                username.isEmpty() -> name.error = "이름을 입력하세요"
                !Patterns.EMAIL_ADDRESS.matcher(address).matches() -> email.error = "올바른 이메일을 입력하세요"
                pw.length < 8 -> password.error = "비밀번호는 8자 이상 입력하세요"
                pw != confirm.text.toString() -> confirm.error = "비밀번호가 일치하지 않습니다"
                else -> {
                    val type = if (role.checkedRadioButtonId == R.id.seller) "seller" else "consumer"
                    val signupButton = findViewById<Button>(R.id.signup)
                    signupButton.isEnabled = false
                    Thread {
                        val registered = runCatching { DemoAuthStore.register(this, username, address, pw, type) }
                        runOnUiThread result@{
                            if (isFinishing || isDestroyed) return@result
                            signupButton.isEnabled = true
                            if (registered.isFailure) {
                                Toast.makeText(this, "회원정보 저장 실패", Toast.LENGTH_SHORT).show()
                                return@result
                            }
                    if (!registered.getOrDefault(false)) {
                        email.error = "이미 가입된 이메일입니다"
                        return@result
                    }
                    Toast.makeText(this, "회원가입 완료! 로그인해 주세요.", Toast.LENGTH_SHORT).show()
                    finish()
                        }
                    }.start()
                }
            }
        }
    }
}
