package com.example.otwin.ui.admin

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.otwin.R
import com.example.otwin.databinding.ActivityAkunAdminBinding

class AkunAdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAkunAdminBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAkunAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAdminLogout.setOnClickListener {
            finish()
        }

        binding.bottomNavAdmin.selectedItemId = R.id.nav_admin_account
        binding.bottomNavAdmin.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_admin_dashboard -> {
                    startActivity(Intent(this, AdminDashboardActivity::class.java))
                    true
                }
                R.id.nav_admin_fleet -> {
                    startActivity(Intent(this, KelolaArmadaActivity::class.java))
                    true
                }
                R.id.nav_admin_verify -> {
                    startActivity(Intent(this, VerifikasiAdminActivity::class.java))
                    true
                }
                else -> false
            }
        }
    }
}
