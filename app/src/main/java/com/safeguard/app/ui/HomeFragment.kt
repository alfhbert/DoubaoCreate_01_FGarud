package com.safeguard.app.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.safeguard.app.AntiFraudActivity
import com.safeguard.app.MainActivity
import com.safeguard.app.PairActivity
import com.safeguard.app.R
import com.safeguard.app.SafeguardService
import com.safeguard.app.StatusHub
import com.safeguard.app.databinding.FragmentHomeBinding
import com.safeguard.app.util.FontScaler
import com.safeguard.app.util.LocationUtils
import com.safeguard.app.util.Pairing
import com.safeguard.app.util.PermissionUtils
import com.safeguard.app.util.Prefs

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val refreshListener: () -> Unit = { refresh() }

    /** 防止 refresh() 同步开关状态时反向触发监听器 */
    private var syncingSwitch = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnPair.setOnClickListener {
            startActivity(Intent(requireContext(), PairActivity::class.java))
        }
        binding.btnUnpair.setOnClickListener { confirmUnpair() }
        binding.btnSos.setOnClickListener { confirmSos() }
        binding.btnMap.setOnClickListener { openTab(R.id.nav_map) }
        binding.btnEvents.setOnClickListener { openTab(R.id.nav_events) }
        binding.btnAntiFraud.setOnClickListener {
            startActivity(Intent(requireContext(), AntiFraudActivity::class.java))
        }
        binding.btnFixPermission.setOnClickListener {
            PermissionUtils.requestAll(requireActivity())
        }
        binding.switchService.setOnCheckedChangeListener { _, checked ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            Prefs.serviceEnabled = checked
            if (checked) SafeguardService.start(requireContext())
            else SafeguardService.stop(requireContext())
            binding.root.post { refresh() }
        }

        FontScaler.apply(binding.root, if (Prefs.largeFont) 1f else 0.82f)
    }

    override fun onStart() {
        super.onStart()
        StatusHub.addListener(refreshListener)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionCard()
    }

    override fun onStop() {
        StatusHub.removeListener(refreshListener)
        super.onStop()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun openTab(id: Int) {
        val act = activity as? MainActivity ?: return
        act.findViewById<BottomNavigationView>(R.id.bottomNav)?.selectedItemId = id
    }

    // ---------- 交互 ----------

    private fun confirmSos() {
        if (!Prefs.isPaired) {
            Toast.makeText(requireContext(), R.string.sos_unpaired, Toast.LENGTH_LONG).show()
            return
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.sos_confirm_title)
            .setMessage(R.string.sos_confirm_msg)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.sos_send) { _, _ ->
                SafeguardService.sendSos(requireContext())
                Toast.makeText(requireContext(), R.string.sos_sent, Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun confirmUnpair() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.unpair_confirm_title)
            .setMessage(R.string.unpair_confirm_msg)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.unpair_confirm_ok) { _, _ ->
                Pairing.unpair(requireContext())
                refresh()
            }
            .show()
    }

    // ---------- 渲染 ----------

    private fun refresh() {
        renderServiceCard()
        renderPairCard()
        renderMyDevice()
        renderRemoteDevice()
        refreshPermissionCard()
    }

    private fun renderServiceCard() {
        syncingSwitch = true
        binding.switchService.isChecked = Prefs.serviceEnabled
        syncingSwitch = false

        binding.textServiceState.text = when {
            !Prefs.isPaired -> getString(R.string.service_state_unpaired)
            !Prefs.serviceEnabled -> getString(R.string.service_state_stopped)
            StatusHub.connected -> getString(R.string.service_state_running, Prefs.deviceName)
            else -> getString(R.string.service_state_connecting)
        }
        binding.textBroker.text = when {
            !Prefs.isPaired -> getString(R.string.service_local_hint)
            !Prefs.serviceEnabled -> getString(R.string.service_state_stopped)
            StatusHub.connected -> getString(R.string.service_state_broker, brokerHost())
            else -> getString(R.string.service_connecting_short)
        }
    }

    private fun brokerHost(): String {
        val b = StatusHub.broker
        if (b.isBlank()) return "-"
        return b.removePrefix("tcp://").substringBefore(":")
    }

    private fun renderPairCard() {
        if (Prefs.isPaired) {
            binding.textPairState.text = getString(R.string.pair_state_ok, Prefs.pairCode)
            binding.textPairDesc.text = getString(R.string.pair_desc_short)
            binding.btnPair.setText(R.string.btn_pair_manage)
            binding.btnUnpair.visibility = View.VISIBLE
        } else {
            binding.textPairState.text = getString(R.string.pair_state_none)
            binding.textPairDesc.text = getString(R.string.pair_state_none_desc)
            binding.btnPair.setText(R.string.btn_pair_go)
            binding.btnUnpair.visibility = View.GONE
        }
    }

    private fun renderMyDevice() {
        val my = StatusHub.myStatus
        val battery = my?.battery ?: -1

        binding.textBattery.text = if (battery >= 0) {
            getString(R.string.battery_percent, battery)
        } else {
            getString(R.string.battery_unknown)
        }
        binding.progressBattery.progress = battery.coerceIn(0, 100)
        binding.progressBattery.progressTintList = ColorStateList.valueOf(batteryColor(battery))

        binding.textMyCharge.text = when {
            my == null || my.battery < 0 -> getString(R.string.charging_unknown)
            my.charging -> getString(R.string.charging_yes)
            else -> getString(R.string.charging_no)
        }
        binding.textMyCharge.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (my?.charging == true) R.color.green_dark else R.color.text_secondary
            )
        )

        binding.textMyCall.text = callText(my?.callState)
        binding.textMyLocation.text = if (my?.hasLocation == true) {
            getString(R.string.loc_short, my.accuracy.toInt())
        } else {
            getString(R.string.loc_none)
        }
    }

    private fun renderRemoteDevice() {
        val remote = StatusHub.remoteStatus
        val my = StatusHub.myStatus

        if (remote == null) {
            binding.textRemoteName.text = getString(R.string.card_remote)
            binding.textRemoteBattery.text = getString(R.string.battery_unknown)
            binding.progressRemoteBattery.progress = 0
            binding.textRemoteCall.text = getString(R.string.call_unknown)
            binding.textRemoteLocation.text = getString(R.string.loc_none)
            binding.textRemoteDistance.visibility = View.GONE
            binding.textRemoteOffline.visibility = View.GONE
            binding.badgeScam.visibility = View.GONE
            setRemoteOnline(false, getString(R.string.remote_offline_short))
            return
        }

        binding.textRemoteName.text = if (remote.deviceName.isBlank()) {
            getString(R.string.card_remote)
        } else {
            remote.deviceName
        }
        binding.textRemoteBattery.text = if (remote.battery >= 0) {
            getString(R.string.battery_percent, remote.battery)
        } else {
            getString(R.string.battery_unknown)
        }
        binding.progressRemoteBattery.progress = remote.battery.coerceIn(0, 100)
        binding.progressRemoteBattery.progressTintList =
            ColorStateList.valueOf(batteryColor(remote.battery))

        binding.textRemoteCall.text = callText(remote.callState)
        binding.textRemoteLocation.text = if (remote.hasLocation) {
            getString(R.string.loc_short, remote.accuracy.toInt())
        } else {
            getString(R.string.loc_none)
        }

        if (remote.hasLocation && my?.hasLocation == true) {
            val d = LocationUtils.distanceMeters(my.lat, my.lng, remote.lat, remote.lng)
            binding.textRemoteDistance.text =
                getString(R.string.remote_distance, LocationUtils.formatDistance(d))
            binding.textRemoteDistance.visibility = View.VISIBLE
        } else {
            binding.textRemoteDistance.visibility = View.GONE
        }

        val stale = System.currentTimeMillis() - remote.ts > 3 * 60 * 1000L
        setRemoteOnline(
            !stale,
            getString(if (stale) R.string.remote_offline_short else R.string.remote_online)
        )

        if (stale) {
            binding.textRemoteOffline.text = getString(
                R.string.remote_offline, LocationUtils.formatTime(remote.ts)
            )
            binding.textRemoteOffline.visibility = View.VISIBLE
        } else {
            binding.textRemoteOffline.visibility = View.GONE
        }

        if (remote.scamRisk > 0) {
            binding.badgeScam.text = getString(R.string.scam_badge, remote.scamReason)
            binding.badgeScam.visibility = View.VISIBLE
        } else {
            binding.badgeScam.visibility = View.GONE
        }
    }

    private fun setRemoteOnline(online: Boolean, label: String) {
        binding.textRemoteState.text = label
        binding.textRemoteState.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (online) R.color.green_dark else R.color.text_tertiary
            )
        )
        binding.viewRemoteDot.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                requireContext(),
                if (online) R.color.green else R.color.text_tertiary
            )
        )
    }

    private fun refreshPermissionCard() {
        val summary = PermissionUtils.summary(requireContext())
        if (summary.isBlank()) {
            binding.cardPermission.visibility = View.GONE
        } else {
            binding.cardPermission.visibility = View.VISIBLE
            binding.textPermissionState.text = summary
        }
    }

    private fun batteryColor(level: Int): Int {
        val res = when {
            level < 0 -> R.color.text_tertiary
            level <= 20 -> R.color.red
            level <= 50 -> R.color.amber_light
            else -> R.color.green
        }
        return ContextCompat.getColor(requireContext(), res)
    }

    private fun callText(state: String?): String = when (state) {
        "ringing" -> getString(R.string.call_ringing)
        "offhook" -> getString(R.string.call_offhook)
        "idle" -> getString(R.string.call_idle)
        else -> getString(R.string.call_unknown)
    }
}
