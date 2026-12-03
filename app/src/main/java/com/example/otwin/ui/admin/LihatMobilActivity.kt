package com.example.otwin.ui.admin

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.otwin.data.admin.IdrFormatter
import com.example.otwin.data.admin.OtwAdminRepository
import com.example.otwin.databinding.ActivityLihatMobilBinding

class LihatMobilActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLihatMobilBinding
    private val repository = OtwAdminRepository.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLihatMobilBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val vehicleId = intent.getIntExtra("VEHICLE_ID", -1)
        val vehicle = repository.getVehicleById(vehicleId)

        vehicle?.let {
            binding.tvLihatMobilNama.text = it.name
            binding.tvLihatMobilKategori.text = "${it.category} • ${it.plateNumber}"
            binding.tvLihatMobilHarga.text = "${IdrFormatter.formatRupiah(it.dailyRate)} / hari"
        }
    }
}
