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
        if (uri != null && isAdded) {
            (activity as? MainActivity)?.viewModel?.uploadProfilePhoto(uri)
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

        binding.btnChangeAvatar.setOnClickListener {
            runCatching { pickAvatarLauncher.launch("image/*") }
        }

        binding.rowPersonalInfo.setOnClickListener {
            val ctx = context ?: return@setOnClickListener
            startActivity(Intent(ctx, com.example.otwin.ui.booking.InformasiPribadiActivity::class.java))
        }

        binding.rowGuaranteeDocs.setOnClickListener {
            val ctx = context ?: return@setOnClickListener
            startActivity(Intent(ctx, com.example.otwin.ui.booking.InformasiPribadiActivity::class.java))
        }

        binding.rowBookingHistory.setOnClickListener {
            (activity as? MainActivity)?.selectTab(R.id.nav_pesanan)
        }

        binding.switchOrderNotifications.setOnCheckedChangeListener { _, isChecked ->
            if (!suppressSwitchCallback) {
                (activity as? MainActivity)?.viewModel?.updateNotificationsEnabled(isChecked)
            }
        }

        binding.rowHelpCenter.setOnClickListener {
            val ctx = context ?: return@setOnClickListener
            MaterialAlertDialogBuilder(ctx)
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
            val ctx = context ?: return@setOnClickListener
            MaterialAlertDialogBuilder(ctx)
                .setTitle("Keluar dari Akun")
                .setMessage("Apakah Anda yakin ingin keluar dari sesi OTW.in?")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_sign_out) { _, _ ->
                    (activity as? MainActivity)?.performLogout()
                }
                .show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val main = activity as? MainActivity ?: return@repeatOnLifecycle
                val vm = main.viewModel

                combine(
                    vm.userProfileState,
                    vm.bookingsState,
                    vm.notificationsState
                ) { profileState, bookingsState, notifications ->
                    Triple(profileState, bookingsState, notifications)
                }.collect { (profileState, bookingsState, notifications) ->
                    val b = _binding ?: return@collect
                    if (!isAdded) return@collect

                    val profile = (profileState as? UiState.Success)?.data
                    val bookings = (bookingsState as? UiState.Success)?.data.orEmpty()
                    val hasUnread = (profile?.notificationsEnabled ?: true) &&
                        notifications.any { !it.isRead }

                    runCatching {
                        HeaderHelper.bindMainHeader(
                            binding = b.headerAkun,
                            firstName = profile?.firstName.orEmpty(),
                            city = profile?.city.orEmpty(),
                            hasUnreadNotifications = hasUnread,
                            onCityClick = { (activity as? MainActivity)?.openCityPicker() },
                            onNotificationsClick = { (activity as? MainActivity)?.openNotifications() }
                        )

                        bindProfile(profile, bookings.size)
                    }
                }
            }
        }
    }

    private fun bindProfile(profile: UserProfile?, orderCount: Int) {
        val ctx = context ?: return
        val b = _binding ?: return
        if (!isAdded) return

        val displayName = profile?.fullName?.ifBlank { "Pelanggan OTW.in" } ?: "Memuat..."
        b.tvAccountName.text = displayName
        b.tvAccountEmail.text = profile?.email.orEmpty().ifBlank { "-" }
        b.tvAccountPhone.text = profile?.phone.orEmpty().ifBlank { "Nomor HP belum diisi" }
        b.tvAccountInitials.text = FormatUtils.extractInitials(displayName)

        val photoUrl = profile?.profilePhotoUrl.orEmpty()
        if (photoUrl.isNotBlank()) {
            b.ivAccountAvatar.visibility = View.VISIBLE
            runCatching { b.ivAccountAvatar.load(photoUrl) { crossfade(true) } }
        } else {
            b.ivAccountAvatar.visibility = View.GONE
        }

        b.tvAccountVerificationBadge.text =
            profile?.overallVerificationLabel ?: "Belum Terverifikasi"
        when {
            profile?.isFullyVerified == true -> {
                b.tvAccountVerificationBadge.setBackgroundResource(R.drawable.bg_badge_success_soft)
                b.tvAccountVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_success))
            }
            profile?.hasRejectedDocument == true -> {
                b.tvAccountVerificationBadge.setBackgroundResource(R.drawable.bg_badge_error_soft)
                b.tvAccountVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_error))
            }
            profile?.ktpStatus == DocumentVerificationStatus.PENDING ||
                profile?.simStatus == DocumentVerificationStatus.PENDING -> {
                b.tvAccountVerificationBadge.setBackgroundResource(R.drawable.bg_badge_warning_soft)
                b.tvAccountVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_warning))
            }
            else -> {
                b.tvAccountVerificationBadge.setBackgroundResource(R.drawable.bg_badge_neutral_soft)
                b.tvAccountVerificationBadge.setTextColor(ContextCompat.getColor(ctx, R.color.otw_text_secondary))
            }
        }

        val ktpLabel = DocumentVerificationStatus.toIndonesianLabel(
            profile?.ktpStatus ?: DocumentVerificationStatus.NOT_UPLOADED
        )
        val simLabel = DocumentVerificationStatus.toIndonesianLabel(
            profile?.simStatus ?: DocumentVerificationStatus.NOT_UPLOADED
        )
        b.tvGuaranteeDocsSub.text = "KTP: $ktpLabel • SIM A: $simLabel"
        b.tvBookingHistorySub.text = "$orderCount transaksi tercatat"
        b.tvPersonalInfoSub.text = profile?.city?.ifBlank { "Lengkapi kota & kontak" }
            ?: "Lengkapi kota & kontak"

        suppressSwitchCallback = true
        b.switchOrderNotifications.isChecked = profile?.notificationsEnabled ?: true
        suppressSwitchCallback = false
    }

    private fun showEditProfileDialog(
        profile: UserProfile?,
        onSave: (String, String, String, String, String) -> Unit
    ) {
        val ctx = context ?: return
        val dialogBinding = DialogEditProfileBinding.inflate(LayoutInflater.from(ctx))
        dialogBinding.etEditFullName.setText(profile?.fullName.orEmpty())
        dialogBinding.etEditPhone.setText(profile?.phone.orEmpty())
        dialogBinding.etEditCity.setText(profile?.city.orEmpty())
        dialogBinding.etEditNik.setText(profile?.nik.orEmpty())
        dialogBinding.etEditSim.setText(profile?.simNumber.orEmpty())

        val dialog = MaterialAlertDialogBuilder(ctx)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save, null)
            .create()

        dialogBinding.btnOpenDocumentUpload.setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(ctx, VerifikasiJaminanActivity::class.java))
        }

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = dialogBinding.etEditFullName.text?.toString().orEmpty().trim()
                val phone = dialogBinding.etEditPhone.text?.toString().orEmpty().trim()
                val city = dialogBinding.etEditCity.text?.toString().orEmpty().trim()
                val nik = dialogBinding.etEditNik.text?.toString().orEmpty().trim()
                val sim = dialogBinding.etEditSim.text?.toString().orEmpty().trim()

                val nameErr = ValidationUtils.validateFullName(name)
                val phoneErr = ValidationUtils.validatePhone(phone)
                val cityErr = if (city.isBlank()) "Kota wajib diisi." else null

                dialogBinding.tilEditFullName.error = nameErr
                dialogBinding.tilEditPhone.error = phoneErr
                dialogBinding.tilEditCity.error = cityErr

                if (nameErr == null && phoneErr == null && cityErr == null) {
                    onSave(name, phone, city, nik, sim)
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
