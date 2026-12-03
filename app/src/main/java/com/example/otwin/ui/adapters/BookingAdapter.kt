package com.example.otwin.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.otwin.R
import com.example.otwin.databinding.ItemBookingCardBinding
import com.example.otwin.model.DocumentVerificationStatus
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.PaymentMethod
import com.example.otwin.model.PaymentStatus
import com.example.otwin.model.RentalBooking
import com.example.otwin.ui.common.StatusBadgeHelper

class BookingAdapter(
    private val onOpenBooking: (RentalBooking) -> Unit,
    private val onRentAgain: (String) -> Unit
) : ListAdapter<RentalBooking, BookingAdapter.BookingViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookingViewHolder {
        val binding = ItemBookingCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return BookingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BookingViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class BookingViewHolder(
        private val binding: ItemBookingCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(booking: RentalBooking) {
            val ctx = binding.root.context
            binding.tvBookingCode.text = booking.bookingCode
            binding.tvBookingCarName.text = booking.vehicleName
            val dateLabel = FormatUtils.formatShortDateRange(booking.startDateIso, booking.endDateIso)
            binding.tvBookingDates.text = "$dateLabel • ${booking.days} Hari"
            binding.tvBookingMethod.text = "Metode: ${PaymentMethod.displayName(booking.paymentMethod)}"
            binding.tvBookingTotal.text = FormatUtils.formatRupiah(booking.totalAmount)

            StatusBadgeHelper.applyPaymentStatus(binding.tvPaymentBadge, booking.paymentStatus)

            val ktpText = DocumentVerificationStatus.toIndonesianLabel(booking.ktpVerificationStatus)
            val simText = DocumentVerificationStatus.toIndonesianLabel(booking.simVerificationStatus)
            binding.tvDocVerificationBadge.text = "KTP: $ktpText • SIM A: $simText"
            when {
                booking.ktpVerificationStatus == DocumentVerificationStatus.APPROVED &&
                    booking.simVerificationStatus == DocumentVerificationStatus.APPROVED -> {
                    binding.tvDocVerificationBadge.setBackgroundResource(R.drawable.bg_badge_success_soft)
                    binding.tvDocVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_success))
                }
                booking.ktpVerificationStatus == DocumentVerificationStatus.REJECTED ||
                    booking.simVerificationStatus == DocumentVerificationStatus.REJECTED -> {
                    binding.tvDocVerificationBadge.setBackgroundResource(R.drawable.bg_badge_error_soft)
                    binding.tvDocVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_error))
                }
                else -> {
                    binding.tvDocVerificationBadge.setBackgroundResource(R.drawable.bg_badge_warning_soft)
                    binding.tvDocVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_warning))
                }
            }

            if (booking.vehicleImageUrl.isNotBlank()) {
                binding.ivBookingCar.load(booking.vehicleImageUrl) {
                    crossfade(true)
                    placeholder(R.drawable.bg_card_secondary)
                    error(R.drawable.bg_card_secondary)
                }
            } else {
                binding.ivBookingCar.setImageResource(R.drawable.bg_card_secondary)
            }

            binding.btnBookingPrimary.text = when {
                booking.paymentMethod == PaymentMethod.QRIS &&
                    booking.paymentStatus == PaymentStatus.WAITING_PAYMENT -> "Bayar QRIS"
                booking.paymentMethod == PaymentMethod.CASH &&
                    booking.paymentStatus == PaymentStatus.WAITING_ADMIN -> "Info Bayar Cash"
                else -> "Lihat Status"
            }

            if (booking.isDoneFilterMatch && booking.vehicleId.isNotBlank()) {
                binding.btnBookingSecondary.visibility = View.VISIBLE
                binding.btnBookingSecondary.setOnClickListener { onRentAgain(booking.vehicleId) }
            } else {
                binding.btnBookingSecondary.visibility = View.GONE
            }

            binding.btnBookingPrimary.setOnClickListener { onOpenBooking(booking) }
            binding.root.setOnClickListener { onOpenBooking(booking) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<RentalBooking>() {
        override fun areItemsTheSame(oldItem: RentalBooking, newItem: RentalBooking): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: RentalBooking, newItem: RentalBooking): Boolean =
            oldItem == newItem
    }
}
