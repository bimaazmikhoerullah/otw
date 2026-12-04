package com.example.otwin.ui.admin

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.otwin.R
import com.example.otwin.databinding.ActivityAkunAdminBinding
import com.example.otwin.ui.common.HeaderHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class AkunAdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAkunAdminBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAkunAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        HeaderHelper.bindContextualHeader(
            binding = binding.headerAkunAdmin,
            title = "Pengaturan & Fitur Admin",
            onBackClick = { finish() }
        )

        setupAdminTools()

        binding.btnAdminLogout.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Keluar dari Sesi Admin")
                .setMessage("Apakah Anda yakin ingin keluar dari Panel Administrator OTW.in?")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_sign_out) { _, _ ->
                    finish()
                }
                .show()
        }

        binding.bottomNavAdmin.selectedItemId = R.id.nav_admin_account
        binding.bottomNavAdmin.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_admin_dashboard -> {
                    startActivity(Intent(this, AdminDashboardActivity::class.java))
                    finish()
                    true
                }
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
                else -> false
            }
        }
    }

    private fun setupAdminTools() {
        // 1. Laporan & Export Keuangan
        binding.btnAdminFinancialReport.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Laporan Keuangan Pool")
                .setMessage(
                    "Ringkasan Penerimaan Hari Ini:\n\n" +
                        "• Pembayaran QRIS Gateway: Rp 3.250.000\n" +
                        "• Pembayaran Cash di Pool: Rp 1.800.000\n" +
                        "• Total Pendapatan Kotor: Rp 5.050.000\n" +
                        "• Total Unit Disewa: 8 Armada"
                )
                .setPositiveButton("Cetak / Export PDF") { dialog, _ ->
                    dialog.dismiss()
                    Toast.makeText(this, "Laporan Keuangan berhasil di-export ke PDF!", Toast.LENGTH_LONG).show()
                }
                .setNegativeButton(R.string.action_close, null)
                .show()
        }

        // 2. Form Pengembalian & Cek Fisik Mobil
        binding.btnAdminReturnInspection.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Inspeksi Pengembalian Unit")
                .setMessage(
                    "Prosedur Cek Pengembalian Armada:\n\n" +
                        "1. Periksa Odometer & Tangki Bensin (sesuai posisi awal).\n" +
                        "2. Periksa Kebersihan Interior & Kelengkapan STNK.\n" +
                        "3. Denda Keterlambatan: Rp 50.000 / jam.\n" +
                        "4. Denda Cuci Mobil (Kotor Berat): Rp 75.000."
                )
                .setPositiveButton("Input Cek Fisik & Selesai") { dialog, _ ->
                    dialog.dismiss()
                    Toast.makeText(this, "Inspeksi unit berhasil dicatat. Status mobil kembali Tersedia!", Toast.LENGTH_LONG).show()
                }
                .setNegativeButton(R.string.action_close, null)
                .show()
        }

        // 3. Jadwal Servis & Perawatan Pool
        binding.btnAdminMaintenance.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Jadwal Perawatan Armada Pool")
                .setMessage(
                    "Daftar Servis Pool Jakarta Selatan:\n\n" +
                        "• Toyota Innova Zenix (B 1029 OTW) — Ganti Oli (15 Des)\n" +
                        "• Hyundai Ioniq 5 (B 8899 EV) — Cek Baterai & Fast Charge (Selesai)\n" +
                        "• Honda HR-V (B 2841 SKN) — Cuci & Salon Detailing (Selesai)"
                )
                .setPositiveButton("Tambah Jadwal Servis") { dialog, _ ->
                    dialog.dismiss()
                    Toast.makeText(this, "Jadwal servis armada diperbarui.", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(R.string.action_close, null)
                .show()
        }

        // 4. Tarif Liburan & Promo Pool
        binding.btnAdminPricingPromo.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Pengaturan Tarif & Voucher Promo")
                .setMessage(
                    "Status Tarif & Promo Pool:\n\n" +
                        "• Surge Pricing Liburan: Nonaktif (Normal Rate)\n" +
                        "• Kode Voucher Promo: 'OTWINAKHIRTAHUN' (Diskon 15%)\n" +
                        "• Kuota Promo Tersisa: 42 Voucher"
                )
                .setPositiveButton("Aktifkan Surge Pricing") { dialog, _ ->
                    dialog.dismiss()
                    Toast.makeText(this, "Surge Pricing Peak Season diaktifkan (+15% Rate).", Toast.LENGTH_LONG).show()
                }
                .setNegativeButton(R.string.action_close, null)
                .show()
        }
    }
}
