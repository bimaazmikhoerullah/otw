package com.example.otwin.ui.admin

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.otwin.R
import com.example.otwin.data.admin.OtwAdminRepository
import com.example.otwin.databinding.ActivityAdminDashboardBinding
import com.example.otwin.ui.adapters.AdminVerificationAdapter
import kotlinx.coroutines.launch

class AdminDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminDashboardBinding
    private val repository = OtwAdminRepository.getInstance()
    private lateinit var adapter: AdminVerificationAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = AdminVerificationAdapter(
            onApproveClick = { order ->
                repository.approveOrder(order.id, "Dokumen Disetujui Admin")
                Toast.makeText(this, "Pesanan ACC", Toast.LENGTH_SHORT).show()
            },
            onRejectClick = { order ->
                repository.rejectOrder(order.id, "Dokumen Ditolak Admin")
                Toast.makeText(this, "Pesanan Ditolak", Toast.LENGTH_SHORT).show()
            },
            onCheckDocClick = { order ->
                val intent = Intent(this, CekDokumenActivity::class.java).apply {
                    putExtra("ORDER_ID", order.id)
                }
                startActivity(intent)
            }
        )

        binding.rvDashboardVerifikasi.layoutManager = LinearLayoutManager(this)
        binding.rvDashboardVerifikasi.adapter = adapter

        lifecycleScope.launch {
            repository.allOrders.collect { list ->
                adapter.submitList(list)
            }
        }

        binding.btnNavKelolaArmada.setOnClickListener {
            startActivity(Intent(this, KelolaArmadaActivity::class.java))
        }

        binding.btnNavVerifikasiAdmin.setOnClickListener {
            startActivity(Intent(this, VerifikasiAdminActivity::class.java))
        }

        binding.bottomNavAdmin.selectedItemId = R.id.nav_admin_dashboard
        binding.bottomNavAdmin.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_admin_fleet -> {
                    startActivity(Intent(this, KelolaArmadaActivity::class.java))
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
