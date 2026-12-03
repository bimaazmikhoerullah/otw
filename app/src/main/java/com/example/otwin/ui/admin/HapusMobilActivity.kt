package com.example.otwin.ui.admin

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.otwin.data.admin.OtwAdminRepository
import com.example.otwin.databinding.ActivityHapusMobilBinding

class HapusMobilActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHapusMobilBinding
    private val repository = OtwAdminRepository.getInstance()
    private var vehicleId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHapusMobilBinding.inflate(layoutInflater)
        setContentView(binding.root)

        vehicleId = intent.getIntExtra("VEHICLE_ID", -1)
        val vehicle = repository.getVehicleById(vehicleId)

        vehicle?.let {
            binding.tvHapusConfirmMsg.text = "Apakah Anda yakin ingin menghapus ${it.name} (${it.plateNumber}) dari sistem?"
        }

        binding.btnKonfirmasiHapus.setOnClickListener {
            if (vehicleId != -1) {
                repository.deleteVehicle(vehicleId)
                Toast.makeText(this, "Armada berhasil dihapus", Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }
}
