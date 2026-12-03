package com.example.otwin.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.otwin.R
import com.example.otwin.databinding.ItemVehicleCardBinding
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.Vehicle

class VehicleAdapter(
    private val onVehicleClick: (Vehicle) -> Unit
) : ListAdapter<Vehicle, VehicleAdapter.VehicleViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VehicleViewHolder {
        val binding = ItemVehicleCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VehicleViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VehicleViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class VehicleViewHolder(
        private val binding: ItemVehicleCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(vehicle: Vehicle) {
            val ctx = binding.root.context
            binding.tvVehicleCategory.text = vehicle.displayCategory
            binding.tvVehicleName.text = vehicle.name
            binding.tvVehiclePlateYear.text = vehicle.yearAndPlate.ifBlank { "-" }
            binding.tvVehicleRating.text = if (vehicle.rating > 0.0) {
                "%.1f".format(vehicle.rating)
            } else {
                "-"
            }
            binding.tvVehicleSeats.text = vehicle.seatsLabel
            binding.tvVehicleTransmission.text = vehicle.transmission.ifBlank { "-" }
            binding.tvVehicleFuel.text = vehicle.fuelType.ifBlank { "-" }
            binding.tvVehicleRate.text = FormatUtils.formatRupiah(vehicle.dailyRate)

            if (vehicle.imageUrl.isNotBlank()) {
                binding.ivVehiclePhoto.load(vehicle.imageUrl) {
                    crossfade(true)
                    placeholder(R.drawable.bg_card_secondary)
                    error(R.drawable.bg_card_secondary)
                }
            } else {
                binding.ivVehiclePhoto.setImageResource(R.drawable.bg_card_secondary)
            }

            if (vehicle.available) {
                binding.tvVehicleAvailability.setText(R.string.status_available)
                binding.tvVehicleAvailability.setBackgroundResource(R.drawable.bg_badge_success_soft)
                binding.tvVehicleAvailability.setTextColor(ContextCompat.getColor(ctx, R.color.otw_success))
                binding.btnSelectVehicle.isEnabled = true
                binding.btnSelectVehicle.setText(R.string.action_choose_car)
                binding.btnSelectVehicle.setOnClickListener { onVehicleClick(vehicle) }
                binding.root.setOnClickListener { onVehicleClick(vehicle) }
            } else {
                binding.tvVehicleAvailability.setText(R.string.status_unavailable)
                binding.tvVehicleAvailability.setBackgroundResource(R.drawable.bg_badge_error_soft)
                binding.tvVehicleAvailability.setTextColor(ContextCompat.getColor(ctx, R.color.otw_error))
                binding.btnSelectVehicle.isEnabled = false
                binding.btnSelectVehicle.setText(R.string.status_unavailable)
                binding.btnSelectVehicle.setOnClickListener(null)
                binding.root.setOnClickListener(null)
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<Vehicle>() {
        override fun areItemsTheSame(oldItem: Vehicle, newItem: Vehicle): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Vehicle, newItem: Vehicle): Boolean =
            oldItem == newItem
    }
}
