package com.example.otwin.ui.admin

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.otwin.data.admin.OtwAdminRepository
import com.example.otwin.databinding.ActivityCekDokumenBinding

class CekDokumenActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCekDokumenBinding
    private val repository = OtwAdminRepository.getInstance()
    private var orderId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCekDokumenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        orderId = intent.getIntExtra("ORDER_ID", -1)
        val order = repository.getOrderById(orderId)

        order?.let {
            binding.tvDokumenNamaUser.text = "Penyewa: ${it.customerName}"
            binding.tvDokumenNik.text = "NIK: ${it.nikKtp}"
            binding.tvDokumenSim.text = "SIM A: ${it.simNumber}"
        }

        binding.btnSetujuiVerifikasi.setOnClickListener {
            if (orderId != -1) {
                repository.approveOrder(orderId, "Dokumen Lengkap & Sesuai")
                Toast.makeText(this, "Dokumen Disetujui (ACC)", Toast.LENGTH_SHORT).show()
            }
            finish()
        }

        binding.btnTolakVerifikasi.setOnClickListener {
            if (orderId != -1) {
                repository.rejectOrder(orderId, "Dokumen Tidak Sesuai")
                Toast.makeText(this, "Dokumen Ditolak", Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }
}
