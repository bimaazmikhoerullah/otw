package com.example.otwin.ui.main

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.example.otwin.MainActivity
import com.example.otwin.R
import com.example.otwin.data.ValidationUtils
import com.example.otwin.databinding.DialogEditProfileBinding
import com.example.otwin.databinding.FragmentAkunBinding
import com.example.otwin.model.DocumentVerificationStatus
import com.example.otwin.model.FormatUtils
import com.example.otwin.model.UiState
import com.example.otwin.model.UserProfile
import com.example.otwin.ui.booking.VerifikasiJaminanActivity
import com.example.otwin.ui.common.HeaderHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class AkunFragment : Fragment() {

    private var _binding: FragmentAkunBinding? = null
    private val binding get() = _binding!!
    private var suppressSwitchCallback = false

    private val pickAvatarLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            (requireActivity() as MainActivity).viewModel.uploadProfilePhoto(uri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAkunBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val main = requireActivity() as MainActivity
        val viewModel = main.viewModel

        binding.btnChangeAvatar.setOnClickListener {
            pickAvatarLauncher.launch("image/*")
        }

        binding.rowPersonalInfo.setOnClickListener {
            val profile = (viewModel.userProfileState.value as? UiState.Success)?.data
            showEditProfileDialog(profile, viewModel::updatePersonalProfile)
        }

        binding.rowGuaranteeDocs.setOnClickListener {
            startActivity(Intent(requireContext(), VerifikasiJaminanActivity::class.java))
        }

        binding.rowBookingHistory.setOnClickListener {
            main.selectTab(R.id.nav_pesanan)
        }

        binding.switchOrderNotifications.setOnCheckedChangeListener { _, isChecked ->
            if (!suppressSwitchCallback) {
                viewModel.updateNotificationsEnabled(isChecked)
            }
        }

        binding.rowHelpCenter.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.account_help_center)
                .setMessage(
                    "Pusat Bantuan OTW.in:\n\n" +
                        "• Pastikan KTP dan SIM A aktif sudah diunggah untuk verifikasi admin.\n" +
                        "• Pembayaran QRIS diverifikasi otomatis melalui payment gateway.\n" +
                        "• Pembayaran Cash dibayarkan langsung di pool resmi dan dikonfirmasi admin."
                )
                .setPositiveButton(R.string.action_close, null)
                .show()
        }

        binding.btnSignOut.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Keluar dari Akun")
                .setMessage("Apakah Anda yakin ingin keluar dari sesi OTW.in?")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_sign_out) { _, _ ->
                    main.performLogout()
                }
                .show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    viewModel.userProfileState,
                    viewModel.bookingsState,
                    viewModel.notificationsState
                ) { profileState, bookingsState, notifications ->
                    Triple(profileState, bookingsState, notifications)
                }.collect { (profileState, bookingsState, notifications) ->
                    if (!isAdded || _binding == null) return@collect
                    val profile = (profileState as? UiState.Success)?.data
                    val bookings = (bookingsState as? UiState.Success)?.data.orEmpty()
                    val hasUnread = (profile?.notificationsEnabled ?: true) &&
                        notifications.any { !it.isRead }

                    HeaderHelper.bindMainHeader(
                        binding = binding.headerAkun,
                        firstName = profile?.firstName.orEmpty(),
                        city = profile?.city.orEmpty(),
                        hasUnreadNotifications = hasUnread,
                        onCityClick = { main.openCityPicker() },
                        onNotificationsClick = { main.openNotifications() }
                    )

                    bindProfile(profile, bookings.size)
                }
            }
        }
    }

    private fun bindProfile(profile: UserProfile?, orderCount: Int) {
        val ctx = context ?: return
        if (!isAdded || _binding == null) return
        val displayName = profile?.fullName?.ifBlank { "Pelanggan OTW.in" } ?: "Memuat..."
        binding.tvAccountName.text = displayName
        binding.tvAccountEmail.text = profile?.email.orEmpty().ifBlank { "-" }
        binding.tvAccountPhone.text = profile?.phone.orEmpty().ifBlank { "Nomor HP belum diisi" }
        binding.tvAccountInitials.text = FormatUtils.extractInitials(displayName)

        val photoUrl = profile?.profilePhotoUrl.orEmpty()
        if (photoUrl.isNotBlank()) {
            binding.ivAccountAvatar.visibility = View.VISIBLE
            binding.ivAccountAvatar.load(photoUrl) { crossfade(true) }
        } else {
            binding.ivAccountAvatar.visibility = View.GONE
        }

        binding.tvAccountVerificationBadge.text =
            profile?.overallVerificationLabel ?: "Belum Terverifikasi"
        when {
            profile?.isFullyVerified == true -> {
                binding.tvAccountVerificationBadge.setBackgroundResource(R.drawable.bg_badge_success_soft)
                binding.tvAccountVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_success))
            }
            profile?.hasRejectedDocument == true -> {
                binding.tvAccountVerificationBadge.setBackgroundResource(R.drawable.bg_badge_error_soft)
                binding.tvAccountVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_error))
            }
            profile?.ktpStatus == DocumentVerificationStatus.PENDING ||
                profile?.simStatus == DocumentVerificationStatus.PENDING -> {
                binding.tvAccountVerificationBadge.setBackgroundResource(R.drawable.bg_badge_warning_soft)
                binding.tvAccountVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_warning))
            }
            else -> {
                binding.tvAccountVerificationBadge.setBackgroundResource(R.drawable.bg_badge_neutral_soft)
                binding.tvAccountVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_text_secondary))
            }
        }

        val ktpLabel = DocumentVerificationStatus.toIndonesianLabel(
            profile?.ktpStatus ?: DocumentVerificationStatus.NOT_UPLOADED
        )
        val simLabel = DocumentVerificationStatus.toIndonesianLabel(
            profile?.simStatus ?: DocumentVerificationStatus.NOT_UPLOADED
        )
        binding.tvGuaranteeDocsSub.text = "KTP: $ktpLabel • SIM A: $simLabel"
        binding.tvBookingHistorySub.text = "$orderCount transaksi tercatat"
        binding.tvPersonalInfoSub.text = profile?.city?.ifBlank { "Lengkapi kota & kontak" }
            ?: "Lengkapi kota & kontak"

        suppressSwitchCallback = true
        binding.switchOrderNotifications.isChecked = profile?.notificationsEnabled ?: true
        suppressSwitchCallback = false
    }

    private fun showEditProfileDialog(
        profile: UserProfile?,
        onSave: (String, String, String) -> Unit
    ) {
        val dialogBinding = DialogEditProfileBinding.inflate(LayoutInflater.from(requireContext()))
        dialogBinding.etEditFullName.setText(profile?.fullName.orEmpty())
        dialogBinding.etEditPhone.setText(profile?.phone.orEmpty())
        dialogBinding.etEditCity.setText(profile?.city.orEmpty())

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = dialogBinding.etEditFullName.text?.toString().orEmpty().trim()
                val phone = dialogBinding.etEditPhone.text?.toString().orEmpty().trim()
                val city = dialogBinding.etEditCity.text?.toString().orEmpty().trim()

                val nameErr = ValidationUtils.validateFullName(name)
                val phoneErr = ValidationUtils.validatePhone(phone)
                val cityErr = if (city.isBlank()) "Kota wajib diisi." else null

                dialogBinding.tilEditFullName.error = nameErr
                dialogBinding.tilEditPhone.error = phoneErr
                dialogBinding.tilEditCity.error = cityErr

                if (nameErr == null && phoneErr == null && cityErr == null) {
                    onSave(name, phone, city)
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
