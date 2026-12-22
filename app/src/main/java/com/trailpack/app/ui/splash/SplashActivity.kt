package com.trailpack.app.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.trailpack.app.R
import com.trailpack.app.data.local.AppDatabase
import com.trailpack.app.data.repository.GearRepository
import com.trailpack.app.prefs.SessionManager
import com.trailpack.app.ui.auth.LoginActivity
import com.trailpack.app.ui.main.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_splash)

        lifecycleScope.launch {
            // Step 1: add the sample sellers and gear on the first launch (background thread)
            withContext(Dispatchers.IO) {
                val db = AppDatabase.getDatabase(applicationContext)
                GearRepository(db).seedIfEmpty()
            }

            // Step 2: short pause so the splash doesn't just flash
            delay(1200)

            // Step 3: go to home if logged in, otherwise to login
            val session = SessionManager(this@SplashActivity)
            val next = if (session.isLoggedIn()) MainActivity::class.java else LoginActivity::class.java
            startActivity(Intent(this@SplashActivity, next))
            finish()
        }
    }
}
