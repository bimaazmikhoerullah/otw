package com.example.otwin

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.otwin.data.AuthRepository
import com.example.otwin.databinding.ActivityMainBinding
import com.example.otwin.model.PaymentMethod
import com.example.otwin.model.PaymentStatus
import com.example.otwin.model.RentalBooking
import com.example.otwin.model.UiState
import com.example.otwin.ui.auth.LoginActivity
import com.example.otwin.ui.booking.DetailArmadaActivity
import com.example.otwin.ui.booking.PembayaranCashActivity
import com.example.otwin.ui.booking.PembayaranQrisActivity
import com.example.otwin.ui.booking.StatusPembayaranActivity
import com.example.otwin.ui.common.HeaderHelper
import com.example.otwin.ui.main.AkunFragment
import com.example.otwin.ui.main.ArmadaFragment
import com.example.otwin.ui.main.HomeFragment
import com.example.otwin.ui.main.PesananFragment
import com.example.otwin.ui.viewmodel.OtwViewModel
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var authRepository: AuthRepository
    lateinit var viewModel: OtwViewModel
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authRepository = AuthRepository(applicationContext)
        val user = authRepository.currentUser()
        if (user == null) {
            redirectToLogin()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(
            this,
            OtwViewModel.provideFactory(applicationContext, user.uid)
        )[OtwViewModel::class.java]
        viewModel.ensureProfileExists()

        setupBottomNav(savedInstanceState == null)
        observeMessages()

        val initialTab = intent.getIntExtra(EXTRA_TAB_ID, R.id.nav_home)
        if (savedInstanceState == null) {
            binding.bottomNavigation.selectedItemId = initialTab
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val targetTab = intent.getIntExtra(EXTRA_TAB_ID, -1)
        if (targetTab != -1 && ::binding.isInitialized) {
            binding.bottomNavigation.selectedItemId = targetTab
        }
    }

    override fun onResume() {
        super.onResume()
        if (::authRepository.isInitialized && authRepository.currentUser() == null) {
            redirectToLogin()
        }
    }

    private fun setupBottomNav(isInitialCreate: Boolean) {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> switchFragment(HomeFragment(), TAG_HOME)
                R.id.nav_armada -> switchFragment(ArmadaFragment(), TAG_ARMADA)
                R.id.nav_pesanan -> switchFragment(PesananFragment(), TAG_PESANAN)
                R.id.nav_akun -> switchFragment(AkunFragment(), TAG_AKUN)
                else -> return@setOnItemSelectedListener false
            }
            true
        }
        if (isInitialCreate) {
            switchFragment(HomeFragment(), TAG_HOME)
        }
    }

    private fun switchFragment(fragment: Fragment, tag: String) {
        val current = supportFragmentManager.findFragmentById(R.id.mainFragmentContainer)
        if (current != null && current.tag == tag) return
        supportFragmentManager.beginTransaction()
            .replace(R.id.mainFragmentContainer, fragment, tag)
            .commit()
    }

    private fun observeMessages() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.toastMessage.collect { msg ->
                    if (!msg.isNullOrBlank()) {
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                        viewModel.consumeToast()
                    }
                }
            }
        }
    }

    fun selectTab(menuId: Int) {
        binding.bottomNavigation.selectedItemId = menuId
    }

    fun openVehicleDetails(vehicleId: String) {
        val intent = Intent(this, DetailArmadaActivity::class.java).apply {
            putExtra(DetailArmadaActivity.EXTRA_VEHICLE_ID, vehicleId)
        }
        startActivity(intent)
    }

    fun openBookingScreen(booking: RentalBooking) {
        val intent = when {
            booking.paymentMethod == PaymentMethod.QRIS &&
                booking.paymentStatus == PaymentStatus.WAITING_PAYMENT -> {
                Intent(this, PembayaranQrisActivity::class.java)
            }
            booking.paymentMethod == PaymentMethod.CASH &&
                booking.paymentStatus == PaymentStatus.WAITING_ADMIN -> {
                Intent(this, PembayaranCashActivity::class.java)
            }
            else -> Intent(this, StatusPembayaranActivity::class.java)
        }.apply {
            putExtra(StatusPembayaranActivity.EXTRA_BOOKING_ID, booking.id)
        }
        startActivity(intent)
    }

    fun openCityPicker() {
        val profile = (viewModel.userProfileState.value as? UiState.Success)?.data
        val currentCity = profile?.city.orEmpty()
        val poolCities = viewModel.poolsState.value.map { it.city }.filter { it.isNotBlank() }.distinct()
        HeaderHelper.showCityPickerDialog(
            context = this,
            currentCity = currentCity,
            cities = poolCities
        ) { chosen ->
            viewModel.updateCity(chosen)
        }
    }

    fun openNotifications() {
        val notifications = viewModel.notificationsState.value
        HeaderHelper.showNotificationsDialog(this, notifications) { item ->
            if (item.bookingId.isNotBlank()) {
                val intent = Intent(this, StatusPembayaranActivity::class.java).apply {
                    putExtra(StatusPembayaranActivity.EXTRA_BOOKING_ID, item.bookingId)
                }
                startActivity(intent)
            }
        }
    }

    fun performLogout() {
        viewModel.signOut()
        redirectToLogin()
    }

    private fun redirectToLogin() {
        val intent = Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }

    companion object {
        const val EXTRA_TAB_ID = "extra_tab_id"
        private const val TAG_HOME = "tab_home"
        private const val TAG_ARMADA = "tab_armada"
        private const val TAG_PESANAN = "tab_pesanan"
        private const val TAG_AKUN = "tab_akun"
    }
}
