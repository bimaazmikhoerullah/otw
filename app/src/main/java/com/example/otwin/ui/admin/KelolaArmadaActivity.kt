package com.example.otwin.ui.admin

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.otwin.R
import com.example.otwin.data.admin.OtwAdminRepository
import com.example.otwin.databinding.ActivityKelolaArmadaBinding
import com.example.otwin.ui.adapters.AdminVehicleAdapter
import kotlinx.coroutines.launch

class KelolaArmadaActivity : AppCompatActivity() {

    private lateinit var binding: ActivityKelolaArmadaBinding
    private val repository = OtwAdminRepository.getInstance()
    private lateinit var adapter: AdminVehicleAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityKelolaArmadaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = AdminVehicleAdapter(
            onViewClick = { vehicle ->
                val intent = Intent(this, LihatMobilActivity::class.java).apply {
                    putExtra("VEHICLE_ID", vehicle.id)
                }
                startActivity(intent)
            },
            onEditClick = { vehicle ->
                val intent = Intent(this, TambahEditMobilActivity::class.java).apply {
                    putExtra("VEHICLE_ID", vehicle.id)
                }
                startActivity(intent)
            },
            onDeleteClick = { vehicle ->
                val intent = Intent(this, HapusMobilActivity::class.java).apply {
                    putExtra("VEHICLE_ID", vehicle.id)
                }
                startActivity(intent)
            }
        )

        binding.rvKelolaArmada.layoutManager = LinearLayoutManager(this)
        binding.rvKelolaArmada.adapter = adapter

        lifecycleScope.launch {
            repository.allVehicles.collect { list ->
                adapter.submitList(list)
            }
        }

        binding.fabTambahMobil.setOnClickListener {
            startActivity(Intent(this, TambahEditMobilActivity::class.java))
        }

        binding.bottomNavAdmin.selectedItemId = R.id.nav_admin_fleet
        binding.bottomNavAdmin.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_admin_dashboard -> {
                    startActivity(Intent(this, AdminDashboardActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_admin_verify -> {
                    startActivity(Intent(this, VerifikasiAdminActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_admin_account -> {
                    startActivity(Intent(this, AkunAdminActivity::class.java))
                    finish()
                    true
                }
                else -> false
            }
        }
    }
}
