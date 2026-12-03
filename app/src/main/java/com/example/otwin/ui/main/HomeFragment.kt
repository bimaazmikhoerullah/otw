package com.example.otwin.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.otwin.MainActivity
import com.example.otwin.R
import com.example.otwin.databinding.FragmentHomeBinding
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.OrderLifecycleStatus
import com.example.otwin.model.PaymentStatus
import com.example.otwin.model.UiState
import com.example.otwin.model.VehicleCategory
import com.example.otwin.ui.adapters.VehicleAdapter
import com.example.otwin.ui.common.HeaderHelper
import com.example.otwin.ui.common.StateOverlayHelper
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var vehicleAdapter: VehicleAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = requireActivity() as MainActivity
        val viewModel = main.viewModel

        vehicleAdapter = VehicleAdapter { vehicle ->
            main.openVehicleDetails(vehicle.id)
        }
        binding.rvHomeVehicles.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHomeVehicles.adapter = vehicleAdapter

        binding.etHomeSearch.doAfterTextChanged { editable ->
            viewModel.setHomeSearch(editable?.toString().orEmpty())
        }

        val categoryChips = listOf(
            binding.chipHomeAll to VehicleCategory.ALL,
            binding.chipHomeCity to VehicleCategory.CITY_CAR,
            binding.chipHomeMpv to VehicleCategory.MPV,
            binding.chipHomeSuv to VehicleCategory.SUV,
            binding.chipHomeEv to VehicleCategory.EV
        )
        categoryChips.forEach { (chip, category) ->
            chip.setOnClickListener { viewModel.setHomeCategory(category) }
        }

        binding.btnHomeSeeAll.setOnClickListener {
            main.selectTab(R.id.nav_armada)
        }

        binding.swipeRefreshHome.setOnRefreshListener {
            binding.swipeRefreshHome.isRefreshing = false
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    combine(
                        viewModel.userProfileState,
                        viewModel.notificationsState,
                        viewModel.bookingsState
                    ) { profileState, notifications, bookingsState ->
                        Triple(profileState, notifications, bookingsState)
                    }.collect { (profileState, notifications, bookingsState) ->
                        val profile = (profileState as? UiState.Success)?.data
                        val bookings = (bookingsState as? UiState.Success)?.data.orEmpty()
                        val hasUnread = (profile?.notificationsEnabled ?: true) &&
                            notifications.any { !it.isRead }

                        HeaderHelper.bindMainHeader(
                            binding = binding.headerHome,
                            firstName = profile?.firstName.orEmpty(),
                            city = profile?.city.orEmpty(),
                            hasUnreadNotifications = hasUnread,
                            onCityClick = { main.openCityPicker() },
                            onNotificationsClick = { main.openNotifications() }
                        )

                        val activeBooking = bookings.firstOrNull {
                            it.orderLifecycleStatus != OrderLifecycleStatus.DONE &&
                                it.orderLifecycleStatus != OrderLifecycleStatus.CANCELLED
                        }
                        if (activeBooking != null) {
                            binding.cardQuickRentalSummary.visibility = View.VISIBLE
                            binding.tvQuickOrderCode.text = activeBooking.bookingCode
                            binding.tvQuickOrderCar.text = activeBooking.vehicleName
                            val statusText = PaymentStatus.toIndonesianLabel(activeBooking.paymentStatus)
                            val dates = FormatUtils.formatShortDateRange(
                                activeBooking.startDateIso,
                                activeBooking.endDateIso
                            )
                            binding.tvQuickOrderStatus.text = "$statusText • $dates"
                            binding.btnQuickOrderOpen.setOnClickListener {
                                main.openBookingScreen(activeBooking)
                            }
                        } else {
                            binding.cardQuickRentalSummary.visibility = View.GONE
                        }
                    }
                }

                launch {
                    viewModel.promotionsState.collect { promotions ->
                        val promo = promotions.firstOrNull()
                        if (promo != null) {
                            binding.cardPromoBanner.visibility = View.VISIBLE
                            binding.tvPromoBadge.text = promo.badge
                            binding.tvPromoTitle.text = promo.title
                            binding.tvPromoDescription.text = promo.description
                        } else {
                            binding.cardPromoBanner.visibility = View.GONE
                        }
                    }
                }

                launch {
                    combine(
                        viewModel.vehiclesState,
                        viewModel.homeSearchQuery,
                        viewModel.homeCategory
                    ) { vehiclesState, query, category ->
                        Triple(vehiclesState, query, category)
                    }.collect { (vehiclesState, query, category) ->
                        categoryChips.forEach { (chip, chipCat) ->
                            chip.isSelected = chipCat == category
                        }

                        when (vehiclesState) {
                            is UiState.Loading -> {
                                binding.rvHomeVehicles.visibility = View.GONE
                                StateOverlayHelper.showLoading(
                                    binding.stateHomeVehicles,
                                    "Memuat rekomendasi armada..."
                                )
                            }
                            is UiState.Error -> {
                                binding.rvHomeVehicles.visibility = View.GONE
                                StateOverlayHelper.showError(
                                    binding.stateHomeVehicles,
                                    message = vehiclesState.message
                                )
                            }
                            is UiState.Success -> {
                                val normalized = query.trim().lowercase()
                                val availableCars = vehiclesState.data.filter { it.available }
                                val filtered = availableCars.filter { car ->
                                    val catMatch = category == VehicleCategory.ALL || car.category == category
                                    val queryMatch = normalized.isEmpty() ||
                                        car.name.lowercase().contains(normalized) ||
                                        car.displayCategory.lowercase().contains(normalized) ||
                                        car.poolLocation.lowercase().contains(normalized)
                                    catMatch && queryMatch
                                }.let { list ->
                                    if (category == VehicleCategory.ALL && normalized.isEmpty()) {
                                        val featured = list.filter { it.featured }
                                        featured.ifEmpty { list.take(4) }
                                    } else {
                                        list
                                    }
                                }

                                if (filtered.isEmpty()) {
                                    binding.rvHomeVehicles.visibility = View.GONE
                                    StateOverlayHelper.showEmpty(
                                        binding = binding.stateHomeVehicles,
                                        title = "Armada belum tersedia",
                                        message = "Belum ada kendaraan tersedia pada database Firebase untuk kriteria ini.",
                                        actionLabel = "Buka Katalog",
                                        onAction = { main.selectTab(R.id.nav_armada) }
                                    )
                                } else {
                                    StateOverlayHelper.hide(binding.stateHomeVehicles)
                                    binding.rvHomeVehicles.visibility = View.VISIBLE
                                    vehicleAdapter.submitList(filtered)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
