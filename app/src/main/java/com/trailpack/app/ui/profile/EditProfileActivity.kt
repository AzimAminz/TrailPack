package com.trailpack.app.ui.profile

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.trailpack.app.R
import com.trailpack.app.util.Validator
import com.trailpack.app.util.applySystemBarsPadding

class EditProfileActivity : AppCompatActivity() {

    private val viewModel: ProfileViewModel by viewModels()
    private var filledOnce = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_edit_profile)
        findViewById<View>(R.id.editRoot).applySystemBarsPadding()
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        val etName = findViewById<TextInputEditText>(R.id.etName)
        val etPhone = findViewById<TextInputEditText>(R.id.etPhone)
        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val tilName = findViewById<TextInputLayout>(R.id.tilName)
        val tilPhone = findViewById<TextInputLayout>(R.id.tilPhone)

        // Fill the form with the current data (only once, so typing isn't overwritten)
        viewModel.user.observe(this) { user ->
            if (user == null || filledOnce) return@observe
            etName.setText(user.fullName)
            etPhone.setText(user.phone)
            etEmail.setText(user.email)
            filledOnce = true
        }

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener {
            val name = etName.text.toString().trim()
            val phone = etPhone.text.toString().trim().replace("-", "").replace(" ", "")
            tilName.error = Validator.checkName(name)
            tilPhone.error = Validator.checkPhone(phone)
            if (tilName.error == null && tilPhone.error == null) {
                viewModel.updateProfile(name, phone)
            }
        }

        viewModel.saved.observe(this) { saved ->
            if (saved == true) {
                Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }
}
