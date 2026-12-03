package com.example.otwin.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.otwin.MainActivity
import com.example.otwin.R
import com.example.otwin.databinding.FragmentPesananBinding
import com.example.otwin.model.UiState
import com.example.otwin.ui.adapters.BookingAdapter
import com.example.otwin.ui.common.HeaderHelper
import com.example.otwin.ui.common.StateOverlayHelper
import com.example.otwin.ui.viewmodel.OrderFilterTab
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class PesananFragment : Fragment() {

    private var _binding: FragmentPesananBinding? = null
    private val binding get() = _binding!!
    private lateinit var bookingAdapter: BookingAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPesananBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = requireActivity() as MainActivity
        val viewModel = main.viewModel

        bookingAdapter = BookingAdapter(
            onOpenBooking = { booking -> main.openBookingScreen(booking) },
            onRentAgain = { vehicleId -> main.openVehicleDetails(vehicleId) }
        )
        binding.rvOrders.layoutManager = LinearLayoutManager(requireContext())
        binding.rvOrders.adapter = bookingAdapter

        val tabs = listOf(
            binding.tabOrdersAll to OrderFilterTab.ALL,
            binding.tabOrdersActive to OrderFilterTab.ACTIVE,
            binding.tabOrdersPending to OrderFilterTab.PENDING,
            binding.tabOrdersDone to OrderFilterTab.DONE
        )
        tabs.forEach { (tabView, filter) ->
            tabView.setOnClickListener { viewModel.setOrderFilterTab(filter) }
        }

        binding.swipeRefreshOrders.setOnRefreshListener {
            binding.swipeRefreshOrders.isRefreshing = false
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
                            binding = binding.headerPesanan,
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
                        viewModel.bookingsState,
                        viewModel.orderFilterTab
                    ) { state, filter ->
                        state to filter
                    }.collect { (state, filter) ->
                        tabs.forEach { (tabView, tabFilter) ->
                            tabView.isSelected = tabFilter == filter
                        }

                        when (state) {
                            is UiState.Loading -> {
                                binding.rvOrders.visibility = View.GONE
                                StateOverlayHelper.showLoading(binding.stateOrders, "Memuat pesanan...")
                            }
                            is UiState.Error -> {
                                binding.rvOrders.visibility = View.GONE
                                StateOverlayHelper.showError(
                                    binding.stateOrders,
                                    message = state.message
                                )
                            }
                            is UiState.Success -> {
                                val filtered = when (filter) {
                                    OrderFilterTab.ALL -> state.data
                                    OrderFilterTab.ACTIVE -> state.data.filter { it.isActiveFilterMatch }
                                    OrderFilterTab.PENDING -> state.data.filter { it.isPendingFilterMatch }
                                    OrderFilterTab.DONE -> state.data.filter { it.isDoneFilterMatch }
                                }
                                if (filtered.isEmpty()) {
                                    binding.rvOrders.visibility = View.GONE
                                    StateOverlayHelper.showEmpty(
                                        binding = binding.stateOrders,
                                        title = getString(R.string.orders_empty_title),
                                        message = getString(R.string.orders_empty_desc),
                                        actionLabel = "Cari Mobil",
                                        onAction = { main.selectTab(R.id.nav_armada) }
                                    )
                                } else {
                                    StateOverlayHelper.hide(binding.stateOrders)
                                    binding.rvOrders.visibility = View.VISIBLE
                                    bookingAdapter.submitList(filtered)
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
