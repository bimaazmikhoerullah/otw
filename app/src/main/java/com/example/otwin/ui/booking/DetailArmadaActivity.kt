package com.example.otwin.ui.booking

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.example.otwin.R
import com.example.otwin.data.AuthRepository
import com.example.otwin.data.FirestoreRepository
import com.example.otwin.databinding.ActivityDetailArmadaBinding
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.PricingCalculator
import com.example.otwin.model.UserProfile
import com.example.otwin.model.Vehicle
import com.example.otwin.ui.adapters.GalleryImageAdapter
import com.example.otwin.ui.auth.LoginActivity
import com.example.otwin.ui.common.HeaderHelper
import com.example.otwin.ui.common.StateOverlayHelper
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class DetailArmadaActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailArmadaBinding
    private lateinit var authRepository: AuthRepository
    private lateinit var repository: FirestoreRepository

    private var vehicleId: String = ""
    private var loadedVehicle: Vehicle? = null
    private var currentProfile: UserProfile? = null
    private var startDateIso: String = FormatUtils.defaultStartDateIso()
    private var days: Int = 2
    private var hasAvailabilityConflict: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authRepository = AuthRepository(applicationContext)
        repository = FirestoreRepository(applicationContext)

        val user = authRepository.currentUser()
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        vehicleId = intent.getStringExtra(EXTRA_VEHICLE_ID).orEmpty()
        binding = ActivityDetailArmadaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        HeaderHelper.bindContextualHeader(
            binding = binding.headerDetail,
            title = getString(R.string.detail_title),
            showActionIcon = true,
            onBackClick = { finish() },
            onActionClick = { toggleFavorite(user.uid) }
        )

        setupScheduleControls()
        loadVehicleAndProfile(user.uid)
    }

    private fun setupScheduleControls() {
        binding.btnPickStartDate.setOnClickListener { openStartDatePicker() }
        binding.btnPickEndDate.setOnClickListener { openEndDatePicker() }

        val quickChips = listOf(
            binding.chipDuration1 to 1,
            binding.chipDuration2 to 2,
            binding.chipDuration3 to 3,
            binding.chipDuration7 to 7
        )
        quickChips.forEach { (chip, presetDays) ->
            chip.setOnClickListener {
                days = presetDays
                refreshScheduleAndPricing()
            }
        }

        binding.btnDecreaseDays.setOnClickListener {
            if (days > PricingCalculator.MIN_DAYS) {
                days -= 1
                refreshScheduleAndPricing()
            }
        }

        binding.btnIncreaseDays.setOnClickListener {
            if (days < PricingCalculator.MAX_DAYS) {
                days += 1
                refreshScheduleAndPricing()
            }
        }

        binding.btnContinueToVerify.setOnClickListener { proceedToNextStep() }
    }

    private fun loadVehicleAndProfile(userId: String) {
        if (vehicleId.isBlank()) {
            binding.scrollDetailContent.visibility = View.GONE
            binding.layoutDetailBottomBar.visibility = View.GONE
            StateOverlayHelper.showError(
                binding.stateDetail,
                title = "Unit tidak ditemukan",
                message = "ID kendaraan tidak valid."
            )
            return
        }

        binding.scrollDetailContent.visibility = View.GONE
        binding.layoutDetailBottomBar.visibility = View.GONE
        StateOverlayHelper.showLoading(binding.stateDetail, "Memuat detail kendaraan...")

        lifecycleScope.launch {
            currentProfile = runCatching {
                repository.observeUserProfile(userId).firstOrNull()
            }.getOrNull()
            updateFavoriteIcon()

            val result = repository.getVehicleById(vehicleId)
            result.onSuccess { vehicle ->
                if (vehicle == null) {
                    StateOverlayHelper.showError(
                        binding.stateDetail,
                        title = "Unit tidak tersedia",
                        message = "Data kendaraan tidak ditemukan di Firestore.",
                        onRetry = { loadVehicleAndProfile(userId) }
                    )
                } else {
                    loadedVehicle = vehicle
                    StateOverlayHelper.hide(binding.stateDetail)
                    binding.scrollDetailContent.visibility = View.VISIBLE
                    binding.layoutDetailBottomBar.visibility = View.VISIBLE
                    bindVehicle(vehicle)
                    refreshScheduleAndPricing()
                }
            }.onFailure { err ->
                StateOverlayHelper.showError(
                    binding.stateDetail,
                    message = err.message ?: "Gagal memuat detail unit.",
                    onRetry = { loadVehicleAndProfile(userId) }
                )
            }
        }
    }

    private fun bindVehicle(vehicle: Vehicle) {
        binding.tvDetailCategory.text = vehicle.displayCategory
        binding.tvDetailName.text = vehicle.name
        binding.tvDetailPlate.text = vehicle.yearAndPlate.ifBlank { "-" }
        binding.tvDetailRating.text = if (vehicle.rating > 0.0) "%.1f".format(vehicle.rating) else "-"
        binding.tvSpecTransmission.text = vehicle.transmission.ifBlank { "-" }
        binding.tvSpecSeats.text = vehicle.seatsLabel
        binding.tvSpecFuel.text = vehicle.fuelType.ifBlank { "-" }
        binding.tvSpecPool.text = vehicle.poolLocation.ifBlank { vehicle.city.ifBlank { "-" } }

        if (vehicle.available) {
            binding.tvDetailAvailability.setText(R.string.status_available)
            binding.tvDetailAvailability.setBackgroundResource(R.drawable.bg_badge_success_soft)
            binding.tvDetailAvailability.setTextColor(ContextCompat.getColor(this, R.color.otw_success))
        } else {
            binding.tvDetailAvailability.setText(R.string.status_unavailable)
            binding.tvDetailAvailability.setBackgroundResource(R.drawable.bg_badge_error_soft)
            binding.tvDetailAvailability.setTextColor(ContextCompat.getColor(this, R.color.otw_error))
        }

        val images = vehicle.allImages
        binding.vpDetailGallery.adapter = GalleryImageAdapter(images)
        val totalSlides = images.size.coerceAtLeast(1)
        binding.tvGalleryCounter.text = "1 / $totalSlides"
        binding.vpDetailGallery.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                binding.tvGalleryCounter.text = "${position + 1} / $totalSlides"
            }
        })
    }

    private fun refreshScheduleAndPricing() {
        val vehicle = loadedVehicle ?: return
        val endDateIso = FormatUtils.addDaysIso(startDateIso, days)

        binding.tvStartDateValue.text = FormatUtils.formatSingleDateIndo(startDateIso)
        binding.tvEndDateValue.text = FormatUtils.formatSingleDateIndo(endDateIso)
        binding.tvDaysCount.text = "$days Hari"

        binding.chipDuration1.isSelected = days == 1
        binding.chipDuration2.isSelected = days == 2
        binding.chipDuration3.isSelected = days == 3
        binding.chipDuration7.isSelected = days == 7

        val subtotal = PricingCalculator.calculateSubtotal(vehicle.dailyRate, days)
        val formattedSubtotal = FormatUtils.formatRupiah(subtotal)
        binding.tvDailyRateSummary.text = FormatUtils.formatRupiah(vehicle.dailyRate)
        binding.tvSubtotalFormulaLabel.text = "Subtotal ($days hari)"
        binding.tvSubtotalAmount.text = formattedSubtotal
        binding.tvBottomSubtotal.text = formattedSubtotal

        checkScheduleAvailability(vehicle, startDateIso, endDateIso)
    }

    private fun checkScheduleAvailability(vehicle: Vehicle, startIso: String, endIso: String) {
        if (!vehicle.available) {
            hasAvailabilityConflict = true
            binding.bannerConflictError.visibility = View.VISIBLE
            binding.tvConflictError.text = "Unit ini sedang tidak tersedia untuk disewa."
            binding.btnContinueToVerify.isEnabled = false
            return
        }

        if (!FormatUtils.isDateRangeValid(startIso, endIso)) {
            hasAvailabilityConflict = true
            binding.bannerConflictError.visibility = View.VISIBLE
            binding.tvConflictError.text = "Rentang tanggal tidak valid. Pilih tanggal mulai hari ini atau setelahnya (1–30 hari)."
            binding.btnContinueToVerify.isEnabled = false
            return
        }

        binding.bannerConflictError.visibility = View.GONE
        binding.btnContinueToVerify.isEnabled = false

        lifecycleScope.launch {
            val res = repository.checkVehicleDateAvailability(vehicle.id, startIso, endIso)
            res.onSuccess { isFree ->
                hasAvailabilityConflict = !isFree
                if (isFree) {
                    binding.bannerConflictError.visibility = View.GONE
                    binding.btnContinueToVerify.isEnabled = true
                } else {
                    binding.bannerConflictError.visibility = View.VISIBLE
                    binding.tvConflictError.text =
                        "Jadwal bentrok dengan pesanan lain. Silakan pilih tanggal lain."
                    binding.btnContinueToVerify.isEnabled = false
                }
            }.onFailure { err ->
                hasAvailabilityConflict = true
                binding.bannerConflictError.visibility = View.VISIBLE
                binding.tvConflictError.text = err.message ?: "Gagal memeriksa jadwal ketersediaan."
                binding.btnContinueToVerify.isEnabled = false
            }
        }
    }

    private fun openStartDatePicker() {
        val currentMillis = FormatUtils.parseIsoDate(startDateIso)
            ?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
            ?: MaterialDatePicker.todayInUtcMilliseconds()
        val constraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointForward.now())
            .build()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Pilih Tanggal Mulai Sewa")
            .setSelection(currentMillis)
            .setCalendarConstraints(constraints)
            .build()
        picker.addOnPositiveButtonClickListener { millis ->
            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            startDateIso = picked.format(DateTimeFormatter.ISO_LOCAL_DATE)
            refreshScheduleAndPricing()
        }
        picker.show(supportFragmentManager, "start_date_picker")
    }

    private fun openEndDatePicker() {
        val startLocal = FormatUtils.parseIsoDate(startDateIso) ?: return
        val minEndMillis = startLocal.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val currentEndMillis = startLocal.plusDays(days.toLong())
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val constraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointForward.from(minEndMillis))
            .build()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Pilih Tanggal Selesai Sewa")
            .setSelection(currentEndMillis)
            .setCalendarConstraints(constraints)
            .build()
        picker.addOnPositiveButtonClickListener { millis ->
            val pickedEnd = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
            val endIso = pickedEnd.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val computedDays = FormatUtils.calculateRentalDays(startDateIso, endIso)
            if (computedDays in PricingCalculator.MIN_DAYS..PricingCalculator.MAX_DAYS) {
                days = computedDays
                refreshScheduleAndPricing()
            } else {
                Toast.makeText(
                    this,
                    "Durasi sewa harus antara 1 sampai 30 hari.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        picker.show(supportFragmentManager, "end_date_picker")
    }

    private fun toggleFavorite(userId: String) {
        val profile = currentProfile ?: return
        val vehicle = loadedVehicle ?: return
        lifecycleScope.launch {
            val res = repository.toggleFavoriteVehicle(userId, profile.favoriteVehicleIds, vehicle.id)
            res.onSuccess {
                val updatedFavs = if (vehicle.id in profile.favoriteVehicleIds) {
                    profile.favoriteVehicleIds - vehicle.id
                } else {
                    profile.favoriteVehicleIds + vehicle.id
                }
                currentProfile = profile.copy(favoriteVehicleIds = updatedFavs)
                updateFavoriteIcon()
            }.onFailure { err ->
                Toast.makeText(this@DetailArmadaActivity, err.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateFavoriteIcon() {
        val isFav = currentProfile?.favoriteVehicleIds?.contains(vehicleId) == true
        binding.headerDetail.btnToolbarAction.setImageResource(
            if (isFav) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
        )
        binding.headerDetail.btnToolbarAction.setColorFilter(
            ContextCompat.getColor(
                this,
                if (isFav) R.color.otw_error else R.color.otw_text_primary
            )
        )
    }

    private fun proceedToNextStep() {
        val vehicle = loadedVehicle ?: return
        if (hasAvailabilityConflict || !vehicle.available) {
            Toast.makeText(this, "Unit tidak tersedia pada jadwal yang dipilih.", Toast.LENGTH_SHORT).show()
            return
        }
        val endDateIso = FormatUtils.addDaysIso(startDateIso, days)
        val intent = Intent(this, VerifikasiJaminanActivity::class.java).apply {
            putExtra(VerifikasiJaminanActivity.EXTRA_BOOKING_FLOW, true)
            putExtra(EXTRA_VEHICLE_ID, vehicle.id)
            putExtra(EXTRA_START_DATE, startDateIso)
            putExtra(EXTRA_END_DATE, endDateIso)
            putExtra(EXTRA_DAYS, days)
        }
        startActivity(intent)
    }

    companion object {
        const val EXTRA_VEHICLE_ID = "extra_vehicle_id"
        const val EXTRA_START_DATE = "extra_start_date"
        const val EXTRA_END_DATE = "extra_end_date"
        const val EXTRA_DAYS = "extra_days"
    }
}
