package com.safeguard.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.safeguard.app.R
import com.safeguard.app.SafeguardService
import com.safeguard.app.StatusHub
import com.safeguard.app.databinding.FragmentSettingsBinding
import com.safeguard.app.util.FontScaler
import com.safeguard.app.util.Prefs

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    /** loadValues() 回填控件时抑制监听器，避免误触发服务启停或 recreate 循环 */
    private var syncing = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        FontScaler.apply(binding.root, if (Prefs.largeFont) 1f else 0.82f)

        binding.btnSaveName.setOnClickListener {
            val name = binding.editDeviceName.text?.toString()?.trim()
            if (name.isNullOrBlank()) {
                Toast.makeText(requireContext(), R.string.toast_name_empty, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            Prefs.deviceName = name
            binding.textDeviceNameCurrent.text =
                getString(R.string.set_device_name_current, name)
            StatusHub.notifyChanged()
            // 服务在运行时让它立即用新名字重新发布一次
            if (Prefs.serviceEnabled && Prefs.isPaired) {
                SafeguardService.start(requireContext())
            }
            Toast.makeText(requireContext(), R.string.toast_saved, Toast.LENGTH_SHORT).show()
        }

        binding.switchService.setOnCheckedChangeListener { _, checked ->
            if (syncing) return@setOnCheckedChangeListener
            Prefs.serviceEnabled = checked
            if (checked) SafeguardService.start(requireContext())
            else SafeguardService.stop(requireContext())
        }

        binding.seekBattery.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                Prefs.lowBatteryThreshold = progress
                binding.textBatteryValue.text = getString(
                    R.string.set_battery_threshold_value, progress
                )
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        binding.switchSafeZone.setOnCheckedChangeListener { _, checked ->
            if (syncing) return@setOnCheckedChangeListener
            Prefs.safeZoneEnabled = checked
            updateSafeZoneState()
        }

        binding.btnSetHere.setOnClickListener {
            val my = StatusHub.myStatus
            if (my?.hasLocation == true) {
                Prefs.safeZoneLat = my.lat
                Prefs.safeZoneLng = my.lng
                updateSafeZoneState()
                Toast.makeText(requireContext(), R.string.toast_zone_set, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), R.string.toast_no_loc, Toast.LENGTH_LONG).show()
            }
        }

        binding.seekRadius.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val r = radiusFromProgress(progress)
                Prefs.safeZoneRadius = r
                binding.textRadiusValue.text = getString(R.string.set_safe_zone_radius_value, r)
                if (fromUser) updateSafeZoneState()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        binding.btnAddBlacklist.setOnClickListener {
            val n = binding.editBlacklist.text?.toString()?.trim()
            if (!n.isNullOrBlank()) {
                Prefs.addBlacklist(n)
                binding.editBlacklist.setText("")
                renderBlacklist()
            }
        }

        binding.switchLargeFont.setOnCheckedChangeListener { _, checked ->
            if (syncing) return@setOnCheckedChangeListener
            Prefs.largeFont = checked
            activity?.recreate()
        }

        loadValues()
    }

    override fun onResume() {
        super.onResume()
        loadValues()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun loadValues() {
        syncing = true
        binding.editDeviceName.setText(Prefs.deviceName)
        binding.textDeviceNameCurrent.text =
            getString(R.string.set_device_name_current, Prefs.deviceName)
        binding.switchService.isChecked = Prefs.serviceEnabled
        binding.seekBattery.progress = Prefs.lowBatteryThreshold.coerceIn(10, 50)
        binding.textBatteryValue.text = getString(
            R.string.set_battery_threshold_value, Prefs.lowBatteryThreshold
        )
        binding.switchSafeZone.isChecked = Prefs.safeZoneEnabled
        val r = Prefs.safeZoneRadius.coerceIn(200, 5000)
        binding.seekRadius.progress = progressFromRadius(r)
        binding.textRadiusValue.text = getString(R.string.set_safe_zone_radius_value, r)
        binding.switchLargeFont.isChecked = Prefs.largeFont
        syncing = false
        updateSafeZoneState()
        renderBlacklist()
    }

    private fun radiusFromProgress(progress: Int): Int = 200 + progress.coerceIn(0, 48) * 100

    private fun progressFromRadius(radius: Int): Int = ((radius - 200) / 100).coerceIn(0, 48)

    private fun updateSafeZoneState() {
        binding.textSafeZoneState.text = when {
            !Prefs.safeZoneEnabled -> getString(R.string.set_safe_zone_off)
            Prefs.safeZoneLat == 0.0 && Prefs.safeZoneLng == 0.0 ->
                getString(R.string.set_safe_zone_none)
            else -> getString(
                R.string.set_safe_zone_center,
                Prefs.safeZoneLat,
                Prefs.safeZoneLng,
                Prefs.safeZoneRadius
            )
        }
    }

    private fun renderBlacklist() {
        binding.containerBlacklist.removeAllViews()
        val items = Prefs.blacklistList()
        if (items.isEmpty()) {
            val tv = TextView(requireContext()).apply {
                text = getString(R.string.set_blacklist_empty)
                textSize = 14f
                setTextColor(ContextCompat.getColor(requireContext(), R.color.text_tertiary))
                setPadding(4, 8, 4, 8)
            }
            binding.containerBlacklist.addView(tv)
            return
        }
        for (n in items) {
            val row = layoutInflater.inflate(
                R.layout.item_blacklist, binding.containerBlacklist, false
            ) as LinearLayout
            row.findViewById<TextView>(R.id.textBlacklistNumber).text = n
            row.findViewById<MaterialButton>(R.id.btnRemoveBlacklist).setOnClickListener {
                Prefs.removeBlacklist(n)
                renderBlacklist()
            }
            binding.containerBlacklist.addView(row)
        }
    }
}
