package com.example.otwin.ui.admin

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.otwin.data.admin.FleetVehicleEntity
import com.example.otwin.data.admin.IdrFormatter
import com.example.otwin.data.admin.OtwAdminRepository
import com.example.otwin.databinding.ActivityTambahEditMobilBinding

class TambahEditMobilActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTambahEditMobilBinding
    private val repository = OtwAdminRepository.getInstance()
    private var vehicleId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTambahEditMobilBinding.inflate(layoutInflater)
        setContentView(binding.root)

        vehicleId = intent.getIntExtra("VEHICLE_ID", -1)
        if (vehicleId != -1) {
            val existing = repository.getVehicleById(vehicleId)
            existing?.let {
                binding.etNamaMobil.setText(it.name)
                binding.etKategoriMobil.setText(it.category)
                binding.etHargaHarian.setText(it.dailyRate.toString())
                binding.etPlatPolisi.setText(it.plateNumber)
                binding.etFotoUrl.setText(it.imageUri)
            }
        }

        binding.btnSimpanMobil.setOnClickListener {
            val nama = binding.etNamaMobil.text?.toString()?.trim().orEmpty()
            val kategori = binding.etKategoriMobil.text?.toString()?.trim().orEmpty().ifBlank { "City Car" }
            val hargaRaw = binding.etHargaHarian.text?.toString()?.trim().orEmpty()
            val harga = IdrFormatter.parseRate(hargaRaw) ?: 500000
            val plat = binding.etPlatPolisi.text?.toString()?.trim().orEmpty().ifBlank { "B 1234 OTW" }
            val foto = binding.etFotoUrl.text?.toString()?.trim().orEmpty()

            if (nama.isBlank()) {
                Toast.makeText(this, "Nama mobil tidak boleh kosong", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (vehicleId != -1) {
                val entity = FleetVehicleEntity(
                    id = vehicleId,
                    name = nama,
                    category = kategori,
                    dailyRate = harga,
                    plateNumber = plat,
                    imageUri = foto,
                    status = "Tersedia"
                )
                repository.updateVehicle(entity)
            } else {
                repository.addVehicle(
                    name = nama,
                    plateNumber = plat,
                    category = kategori,
                    transmission = "Matik",
                    seats = 5,
                    year = 2024,
                    dailyRate = harga,
                    fuelType = "Bensin (Pertamax)",
                    stnkExpiry = "31 Des 2029",
                    imageUri = foto,
                    status = "Tersedia"
                )
            }

            Toast.makeText(this, "Armada berhasil disimpan", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
