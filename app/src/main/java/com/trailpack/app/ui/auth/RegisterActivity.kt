package com.trailpack.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.trailpack.app.R
import com.trailpack.app.ui.main.MainActivity
import com.trailpack.app.util.Validator
import com.trailpack.app.util.applySystemBarsPadding

class RegisterActivity : AppCompatActivity() {

    private val viewModel: AuthViewModel by viewModels()

    private lateinit var tilName: TextInputLayout
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPhone: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var tilConfirm: TextInputLayout
    private lateinit var btnRegister: MaterialButton
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_register)
        findViewById<View>(R.id.registerRoot).applySystemBarsPadding()

        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        tilName = findViewById(R.id.tilName)
        tilEmail = findViewById(R.id.tilEmail)
        tilPhone = findViewById(R.id.tilPhone)
        tilPassword = findViewById(R.id.tilPassword)
        tilConfirm = findViewById(R.id.tilConfirm)
        btnRegister = findViewById(R.id.btnRegister)
        progress = findViewById(R.id.progressRegister)

        btnRegister.setOnClickListener { attemptRegister() }
        observeState()
    }

    private fun textOf(id: Int): String = findViewById<TextInputEditText>(id).text.toString().trim()

    private fun attemptRegister() {
        // Step 1: read all inputs
        val name = textOf(R.id.etName)
        val email = textOf(R.id.etEmail)
        val phone = textOf(R.id.etPhone).replace("-", "").replace(" ", "")
        val password = findViewById<TextInputEditText>(R.id.etPassword).text.toString()
        val confirm = findViewById<TextInputEditText>(R.id.etConfirm).text.toString()

        // Step 2: check each one and show the error under the field
        tilName.error = Validator.checkName(name)
        tilEmail.error = Validator.checkEmail(email)
        tilPhone.error = Validator.checkPhone(phone)
        tilPassword.error = Validator.checkPassword(password)
        tilConfirm.error = if (confirm != password) "Passwords don't match" else null

        val hasError = listOf(tilName, tilEmail, tilPhone, tilPassword, tilConfirm).any { it.error != null }
        if (hasError) return

        // Step 3: save the new user
        viewModel.register(name, email, phone, password)
    }

    private fun observeState() {
        viewModel.state.observe(this) { state ->
            val isLoading = state is AuthState.Loading
            progress.visibility = if (isLoading) View.VISIBLE else View.GONE
            btnRegister.isEnabled = !isLoading

            when (state) {
                is AuthState.Success -> {
                    val intent = Intent(this, MainActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                }
                is AuthState.Error -> Snackbar.make(btnRegister, state.message, Snackbar.LENGTH_LONG).show()
                else -> {}
            }
        }
    }
}
