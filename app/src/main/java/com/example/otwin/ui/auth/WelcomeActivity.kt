package com.example.otwin.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.otwin.MainActivity
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.LocalPreferences
import com.example.otwin.databinding.ActivityWelcomeBinding
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WelcomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWelcomeBinding
    private lateinit var authRepository: AuthRepository
    private lateinit var localPreferences: LocalPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authRepository = AuthRepository(applicationContext)
        localPreferences = LocalPreferences(applicationContext)

        if (authRepository.currentUser() != null) {
            openDashboard()
            return
        }

        binding = ActivityWelcomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        lifecycleScope.launch {
            val seen = localPreferences.hasSeenOnboarding.first()
            if (seen && !intent.getBooleanExtra(EXTRA_FORCE_SHOW, false)) {
                openLogin(replaceTask = true)
            }
        }

        binding.btnWelcomeStart.setOnClickListener {
            lifecycleScope.launch {
                localPreferences.setOnboardingSeen(true)
                startActivity(Intent(this@WelcomeActivity, RegisterActivity::class.java))
            }
        }

        binding.btnWelcomeLogin.setOnClickListener {
            lifecycleScope.launch {
                localPreferences.setOnboardingSeen(true)
                openLogin(replaceTask = false)
            }
        }

        binding.btnWelcomeSkip.setOnClickListener {
            lifecycleScope.launch {
                localPreferences.setOnboardingSeen(true)
                openLogin(replaceTask = true)
            }
        }
    }

    private fun openLogin(replaceTask: Boolean) {
        startActivity(Intent(this, LoginActivity::class.java))
        if (replaceTask) finish()
    }

    private fun openDashboard() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    companion object {
        const val EXTRA_FORCE_SHOW = "extra_force_show"
    }
}
