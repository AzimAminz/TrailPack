package com.trailpack.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.trailpack.app.R
import com.trailpack.app.ui.main.MainActivity
import com.trailpack.app.util.Validator
import com.trailpack.app.util.applySystemBarsPadding

class LoginActivity : AppCompatActivity() {

    private val viewModel: AuthViewModel by viewModels()

    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var cbRemember: MaterialCheckBox
    private lateinit var btnLogin: MaterialButton
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)
        findViewById<View>(R.id.loginRoot).applySystemBarsPadding(top = false)

        tilEmail = findViewById(R.id.tilEmail)
        tilPassword = findViewById(R.id.tilPassword)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        cbRemember = findViewById(R.id.cbRemember)
        btnLogin = findViewById(R.id.btnLogin)
        progress = findViewById(R.id.progressLogin)

        // Fill in the email if the user ticked "Remember my email" last time
        val savedEmail = viewModel.getRememberedEmail()
        if (savedEmail != null) {
            etEmail.setText(savedEmail)
            cbRemember.isChecked = true
        }

        btnLogin.setOnClickListener { attemptLogin() }
        findViewById<MaterialButton>(R.id.btnGoRegister).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        observeState()
    }

    private fun attemptLogin() {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        // Check the inputs one by one
        tilEmail.error = Validator.checkEmail(email)
        tilPassword.error = if (password.isEmpty()) "Please enter your password" else null
        if (tilEmail.error != null || tilPassword.error != null) return

        viewModel.login(email, password, cbRemember.isChecked)
    }

    private fun observeState() {
        viewModel.state.observe(this) { state ->
            val isLoading = state is AuthState.Loading
            progress.visibility = if (isLoading) View.VISIBLE else View.GONE
            btnLogin.isEnabled = !isLoading

            when (state) {
                is AuthState.Success -> openHome()
                is AuthState.Error -> Snackbar.make(btnLogin, state.message, Snackbar.LENGTH_LONG).show()
                else -> {}
            }
        }
    }

    private fun openHome() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
    }
}
