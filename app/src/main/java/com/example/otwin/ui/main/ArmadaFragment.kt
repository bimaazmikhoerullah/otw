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
import com.example.otwin.databinding.FragmentArmadaBinding
import com.example.otwin.model.UiState
import com.example.otwin.model.VehicleCategory
import com.example.otwin.ui.adapters.VehicleAdapter
import com.example.otwin.ui.common.HeaderHelper
import com.example.otwin.ui.common.StateOverlayHelper
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ArmadaFragment : Fragment() {

    private var _binding: FragmentArmadaBinding? = null
    private val binding get() = _binding!!
    private lateinit var vehicleAdapter: VehicleAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentArmadaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = requireActivity() as MainActivity
        val viewModel = main.viewModel

        vehicleAdapter = VehicleAdapter { vehicle ->
            main.openVehicleDetails(vehicle.id)
        }
        binding.rvArmadaVehicles.layoutManager = LinearLayoutManager(requireContext())
        binding.rvArmadaVehicles.adapter = vehicleAdapter

        binding.etArmadaSearch.doAfterTextChanged { editable ->
            viewModel.setArmadaSearch(editable?.toString().orEmpty())
        }

        val chips = listOf(
            binding.chipArmadaAll to VehicleCategory.ALL,
            binding.chipArmadaCity to VehicleCategory.CITY_CAR,
            binding.chipArmadaMpv to VehicleCategory.MPV,
            binding.chipArmadaSuv to VehicleCategory.SUV,
            binding.chipArmadaEv to VehicleCategory.EV
        )
        chips.forEach { (chip, category) ->
            chip.setOnClickListener { viewModel.setArmadaCategory(category) }
        }

        binding.swipeRefreshArmada.setOnRefreshListener {
            binding.swipeRefreshArmada.isRefreshing = false
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    combine(
                        viewModel.userProfileState,
                        viewModel.notificationsState
                    ) { profileState, notifications ->
                        profileState to notifications
                    }.collect { (profileState, notifications) ->
                        val profile = (profileState as? UiState.Success)?.data
                        val hasUnread = (profile?.notificationsEnabled ?: true) &&
                            notifications.any { !it.isRead }
                        HeaderHelper.bindMainHeader(
                            binding = binding.headerArmada,
                            firstName = profile?.firstName.orEmpty(),
                            city = profile?.city.orEmpty(),
                            hasUnreadNotifications = hasUnread,
                            onCityClick = { main.openCityPicker() },
                            onNotificationsClick = { main.openNotifications() }
                        )
                    }
                }

                launch {
                    combine(
                        viewModel.vehiclesState,
                        viewModel.armadaSearchQuery,
                        viewModel.armadaCategory
                    ) { vehiclesState, query, category ->
                        Triple(vehiclesState, query, category)
                    }.collect { (vehiclesState, query, category) ->
                        chips.forEach { (chip, chipCat) ->
                            chip.isSelected = chipCat == category
                        }

                        when (vehiclesState) {
                            is UiState.Loading -> {
                                binding.rvArmadaVehicles.visibility = View.GONE
                                binding.tvArmadaCount.text = "Memuat katalog..."
                                StateOverlayHelper.showLoading(binding.stateArmada, "Memuat data armada...")
                            }
                            is UiState.Error -> {
                                binding.rvArmadaVehicles.visibility = View.GONE
                                binding.tvArmadaCount.text = "Gagal memuat katalog"
                                StateOverlayHelper.showError(
                                    binding.stateArmada,
                                    message = vehiclesState.message
                                )
                            }
                            is UiState.Success -> {
                                val normalized = query.trim().lowercase()
                                val filtered = vehiclesState.data.filter { car ->
                                    val catMatch = category == VehicleCategory.ALL || car.category == category
                                    val queryMatch = normalized.isEmpty() ||
                                        car.name.lowercase().contains(normalized) ||
                                        car.displayCategory.lowercase().contains(normalized) ||
                                        car.transmission.lowercase().contains(normalized) ||
                                        car.licensePlate.lowercase().contains(normalized) ||
                                        car.poolLocation.lowercase().contains(normalized)
                                    catMatch && queryMatch
                                }
                                binding.tvArmadaCount.text = "${filtered.size} unit ditemukan"

                                if (filtered.isEmpty()) {
                                    binding.rvArmadaVehicles.visibility = View.GONE
                                    StateOverlayHelper.showEmpty(
                                        binding = binding.stateArmada,
                                        title = "Tidak ada kendaraan ditemukan",
                                        message = "Belum ada data unit yang cocok di Firestore.",
                                        actionLabel = if (query.isNotEmpty() || category != VehicleCategory.ALL) "Reset Filter" else null,
                                        onAction = {
                                            binding.etArmadaSearch.setText("")
                                            viewModel.setArmadaCategory(VehicleCategory.ALL)
                                        }
                                    )
                                } else {
                                    StateOverlayHelper.hide(binding.stateArmada)
                                    binding.rvArmadaVehicles.visibility = View.VISIBLE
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
