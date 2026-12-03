package com.example.otwin.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.otwin.data.admin.FleetVehicleEntity
import com.example.otwin.data.admin.IdrFormatter
import com.example.otwin.data.admin.VerificationOrderEntity
import com.example.otwin.databinding.ItemAdminVehicleBinding
import com.example.otwin.databinding.ItemAdminVerificationBinding

class AdminVehicleAdapter(
    private val onViewClick: (FleetVehicleEntity) -> Unit,
    private val onEditClick: (FleetVehicleEntity) -> Unit,
    private val onDeleteClick: (FleetVehicleEntity) -> Unit
) : ListAdapter<FleetVehicleEntity, AdminVehicleAdapter.ViewHolder>(VehicleDiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAdminVehicleBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemAdminVehicleBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(vehicle: FleetVehicleEntity) {
            binding.tvVehicleName.text = vehicle.name
            binding.tvPlateNumber.text = vehicle.plateNumber
            binding.tvVehicleSpecs.text = "${vehicle.category} • ${vehicle.transmission} • ${vehicle.seats} Kursi"
            binding.tvDailyRate.text = "${IdrFormatter.formatRupiah(vehicle.dailyRate)}/hari"
            binding.tvStatusBadge.text = vehicle.status

            binding.btnView.setOnClickListener { onViewClick(vehicle) }
            binding.btnEdit.setOnClickListener { onEditClick(vehicle) }
            binding.btnDelete.setOnClickListener { onDeleteClick(vehicle) }
        }
    }

    object VehicleDiffCallback : DiffUtil.ItemCallback<FleetVehicleEntity>() {
        override fun areItemsTheSame(oldItem: FleetVehicleEntity, newItem: FleetVehicleEntity): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: FleetVehicleEntity, newItem: FleetVehicleEntity): Boolean {
            return oldItem == newItem
        }
    }
}

class AdminVerificationAdapter(
    private val onApproveClick: (VerificationOrderEntity) -> Unit,
    private val onRejectClick: (VerificationOrderEntity) -> Unit,
    private val onCheckDocClick: (VerificationOrderEntity) -> Unit
) : ListAdapter<VerificationOrderEntity, AdminVerificationAdapter.ViewHolder>(OrderDiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAdminVerificationBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemAdminVerificationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(order: VerificationOrderEntity) {
            binding.tvBookingCode.text = order.bookingCode
            binding.tvStatusBadge.text = order.status.uppercase()
            binding.tvCustomerName.text = order.customerName
            binding.tvVehicleSummary.text = "${order.vehicleName} • ${order.durationDays} Hari"
            binding.tvPaymentSummary.text = "${order.paymentMethod} • ${IdrFormatter.formatRupiah(order.totalAmount)}"
            binding.tvDocTitle.text = "NIK: ${order.nikKtp}"
            binding.tvDocSummaryBadge.text = order.docSummaryBadge

            if (order.status == "pending") {
                binding.layoutActionButtons.visibility = View.VISIBLE
                binding.btnCheckDoc.visibility = View.GONE
            } else {
                binding.layoutActionButtons.visibility = View.GONE
                binding.btnCheckDoc.visibility = View.VISIBLE
            }

            binding.btnApprove.setOnClickListener { onApproveClick(order) }
            binding.btnReject.setOnClickListener { onRejectClick(order) }
            binding.btnCheckDoc.setOnClickListener { onCheckDocClick(order) }
            binding.cardDocSummary.setOnClickListener { onCheckDocClick(order) }
        }
    }

    object OrderDiffCallback : DiffUtil.ItemCallback<VerificationOrderEntity>() {
        override fun areItemsTheSame(oldItem: VerificationOrderEntity, newItem: VerificationOrderEntity): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: VerificationOrderEntity, newItem: VerificationOrderEntity): Boolean {
            return oldItem == newItem
        }
    }
}
