package com.example.otwin.ui.common

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.otwin.R
import com.example.otwin.databinding.DialogCityPickerBinding
import com.example.otwin.databinding.DialogNotificationsBinding
import com.example.otwin.databinding.ViewContextualHeaderBinding
import com.example.otwin.databinding.ViewMainHeaderBinding
import com.example.otwin.databinding.ViewStateOverlayBinding
import com.example.otwin.model.AppNotification
import com.example.otwin.model.DocumentVerificationStatus
import com.example.otwin.model.PaymentStatus
import com.example.otwin.ui.adapters.CityOptionAdapter
import com.example.otwin.ui.adapters.NotificationAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object StatusBadgeHelper {
    fun applyDocumentStatus(badge: TextView, status: String) {
        val ctx = badge.context
        badge.text = DocumentVerificationStatus.toIndonesianLabel(status)
        when (status) {
            DocumentVerificationStatus.APPROVED -> {
                badge.setBackgroundResource(R.drawable.bg_badge_success_soft)
                badge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_success))
            }
            DocumentVerificationStatus.REJECTED -> {
                badge.setBackgroundResource(R.drawable.bg_badge_error_soft)
                badge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_error))
            }
            DocumentVerificationStatus.PENDING -> {
                badge.setBackgroundResource(R.drawable.bg_badge_warning_soft)
                badge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_warning))
            }
            else -> {
                badge.setBackgroundResource(R.drawable.bg_badge_neutral_soft)
                badge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_text_secondary))
            }
        }
    }

    fun applyPaymentStatus(badge: TextView, paymentStatus: String) {
        val ctx = badge.context
        badge.text = PaymentStatus.toIndonesianLabel(paymentStatus)
        when (paymentStatus) {
            PaymentStatus.PAID -> {
                badge.setBackgroundResource(R.drawable.bg_badge_success_soft)
                badge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_success))
            }
            PaymentStatus.REJECTED, PaymentStatus.EXPIRED, PaymentStatus.CANCELLED -> {
                badge.setBackgroundResource(R.drawable.bg_badge_error_soft)
                badge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_error))
            }
            else -> {
                badge.setBackgroundResource(R.drawable.bg_badge_warning_soft)
                badge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_warning))
            }
        }
    }
}

object HeaderHelper {
    fun bindMainHeader(
        binding: ViewMainHeaderBinding,
        firstName: String,
        city: String,
        hasUnreadNotifications: Boolean,
        onCityClick: () -> Unit,
        onNotificationsClick: () -> Unit
    ) {
        val ctx = binding.root.context
        binding.tvHeaderGreeting.text = if (firstName.isNotBlank()) {
            ctx.getString(R.string.home_greeting_format, firstName)
        } else {
            ctx.getString(R.string.home_greeting_default)
        }
        binding.tvHeaderCity.text = city.ifBlank { "Pilih kota" }
        binding.viewUnreadDot.visibility = if (hasUnreadNotifications) View.VISIBLE else View.GONE
        binding.btnPickCity.setOnClickListener { onCityClick() }
        binding.btnHeaderNotifications.setOnClickListener { onNotificationsClick() }
    }

    fun bindContextualHeader(
        binding: ViewContextualHeaderBinding,
        title: String,
        stepLabel: String? = null,
        showActionIcon: Boolean = false,
        onBackClick: () -> Unit,
        onActionClick: (() -> Unit)? = null
    ) {
        binding.tvToolbarTitle.text = title
        if (!stepLabel.isNullOrBlank()) {
            binding.tvToolbarStep.visibility = View.VISIBLE
            binding.tvToolbarStep.text = stepLabel
        } else {
            binding.tvToolbarStep.visibility = View.GONE
        }
        binding.btnToolbarAction.visibility = if (showActionIcon) View.VISIBLE else View.GONE
        binding.btnBack.setOnClickListener { onBackClick() }
        if (onActionClick != null) {
            binding.btnToolbarAction.setOnClickListener { onActionClick() }
        }
    }

    fun showCityPickerDialog(
        context: Context,
        currentCity: String,
        cities: List<String>,
        onCitySelected: (String) -> Unit
    ) {
        val dialogBinding = DialogCityPickerBinding.inflate(LayoutInflater.from(context))
        val dialog = MaterialAlertDialogBuilder(context)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_close, null)
            .create()

        if (cities.isEmpty()) {
            dialogBinding.rvCityList.visibility = View.GONE
            dialogBinding.tvCityEmpty.visibility = View.VISIBLE
        } else {
            dialogBinding.rvCityList.visibility = View.VISIBLE
            dialogBinding.tvCityEmpty.visibility = View.GONE
            dialogBinding.rvCityList.layoutManager = LinearLayoutManager(context)
            dialogBinding.rvCityList.adapter = CityOptionAdapter(cities, currentCity) { chosen ->
                onCitySelected(chosen)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    fun showNotificationsDialog(
        context: Context,
        notifications: List<AppNotification>,
        onNotificationClick: (AppNotification) -> Unit
    ) {
        val dialogBinding = DialogNotificationsBinding.inflate(LayoutInflater.from(context))
        val dialog = MaterialAlertDialogBuilder(context)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_close, null)
            .create()

        if (notifications.isEmpty()) {
            dialogBinding.rvNotifications.visibility = View.GONE
            dialogBinding.tvNotificationsEmpty.visibility = View.VISIBLE
        } else {
            dialogBinding.rvNotifications.visibility = View.VISIBLE
            dialogBinding.tvNotificationsEmpty.visibility = View.GONE
            dialogBinding.rvNotifications.layoutManager = LinearLayoutManager(context)
            dialogBinding.rvNotifications.adapter = NotificationAdapter(notifications) { item ->
                dialog.dismiss()
                onNotificationClick(item)
            }
        }
        dialog.show()
    }
}

object StateOverlayHelper {
    fun showLoading(binding: ViewStateOverlayBinding, title: String = "Memuat data...") {
        binding.root.visibility = View.VISIBLE
        binding.progressState.visibility = View.VISIBLE
        binding.iconStateWrapper.visibility = View.GONE
        binding.tvStateTitle.text = title
        binding.tvStateMessage.visibility = View.GONE
        binding.btnStateAction.visibility = View.GONE
    }

    fun showEmpty(
        binding: ViewStateOverlayBinding,
        title: String,
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        binding.root.visibility = View.VISIBLE
        binding.progressState.visibility = View.GONE
        binding.iconStateWrapper.visibility = View.VISIBLE
        binding.ivStateIcon.setImageResource(R.drawable.ic_directions_car)
        binding.ivStateIcon.setColorFilter(ContextCompat.getColor(binding.root.context, R.color.otw_primary))
        binding.tvStateTitle.text = title
        binding.tvStateMessage.visibility = View.VISIBLE
        binding.tvStateMessage.text = message
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            binding.btnStateAction.visibility = View.VISIBLE
            binding.btnStateAction.text = actionLabel
            binding.btnStateAction.setOnClickListener { onAction() }
        } else {
            binding.btnStateAction.visibility = View.GONE
        }
    }

    fun showError(
        binding: ViewStateOverlayBinding,
        title: String = "Gagal memuat data",
        message: String,
        onRetry: (() -> Unit)? = null
    ) {
        binding.root.visibility = View.VISIBLE
        binding.progressState.visibility = View.GONE
        binding.iconStateWrapper.visibility = View.VISIBLE
        binding.ivStateIcon.setImageResource(R.drawable.ic_error_outline)
        binding.ivStateIcon.setColorFilter(ContextCompat.getColor(binding.root.context, R.color.otw_error))
        binding.tvStateTitle.text = title
        binding.tvStateMessage.visibility = View.VISIBLE
        binding.tvStateMessage.text = message
        if (onRetry != null) {
            binding.btnStateAction.visibility = View.VISIBLE
            binding.btnStateAction.setText(R.string.action_retry)
            binding.btnStateAction.setOnClickListener { onRetry() }
        } else {
            binding.btnStateAction.visibility = View.GONE
        }
    }

    fun hide(binding: ViewStateOverlayBinding) {
        binding.root.visibility = View.GONE
    }
}
