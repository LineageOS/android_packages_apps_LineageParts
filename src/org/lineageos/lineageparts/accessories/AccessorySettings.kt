/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.accessories

import android.bluetooth.BluetoothManager
import android.os.Bundle
import android.view.View
import android.widget.CompoundButton
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.MainSwitchPreference
import kotlinx.coroutines.launch
import lineageos.accessories.AccessoriesInterface
import lineageos.accessories.AccessoryInfo
import lineageos.accessories.AccessoryStatus
import lineageos.accessories.AccessoryType
import lineageos.accessories.BatteryInfo
import lineageos.accessories.DataLinkInfo
import lineageos.accessories.DataLinkType
import lineageos.accessories.IAccessoriesCallback
import lineageos.accessories.IAccessory
import lineageos.accessories.IAccessoryCallback
import org.lineageos.lineageparts.R
import org.lineageos.lineageparts.SettingsPreferenceFragment

class AccessorySettings : SettingsPreferenceFragment() {
    // Settings
    private val enabledMainSwitchPreference
        get() = findPreference<MainSwitchPreference>("enabled")!!
    private val namePreference
        get() = findPreference<Preference>("name")!!
    private val typePreference
        get() = findPreference<Preference>("type")!!
    private val statusPreference
        get() = findPreference<Preference>("status")!!
    private val batteryInfoPreference
        get() = findPreference<Preference>("battery_info")!!
    private val firmwareVersionPreference
        get() = findPreference<Preference>("firmware_version")!!
    private val dataLinkInfoIdPreference
        get() = findPreference<FooterPreference>("data_link_info_id")!!

    private val accessoriesInterface by lazy {
        AccessoriesInterface.getInstance(requireContext())
    }

    private val accessoriesCallback = object : IAccessoriesCallback.Stub() {
        override fun onAccessoryAdded(accessory: IAccessory?) {}

        override fun onAccessoryRemoved(accessory: IAccessory?) {
            accessory?.let {
                if (it == this@AccessorySettings.accessory) {
                    lifecycleScope.launch {
                        finishFragment()
                    }
                }
            }
        }
    }

    private val accessoryCallback = object : IAccessoryCallback.Stub() {
        override fun onAccessoryInfoUpdated(accessoryInfo: AccessoryInfo?) {
            this@AccessorySettings.accessoryInfo = accessoryInfo

            accessoryInfo?.also {
                view?.also { v ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        enabledMainSwitchPreference.removeOnSwitchChangeListener(
                            enabledOnCheckedChangeListener
                        )

                        enabledMainSwitchPreference.isChecked = it.status == AccessoryStatus.ENABLED
                        enabledMainSwitchPreference.isEnabled =
                            it.supportsToggling && it.status in listOf(
                                AccessoryStatus.DISABLED,
                                AccessoryStatus.ENABLED,
                            )

                        enabledMainSwitchPreference.addOnSwitchChangeListener(
                            enabledOnCheckedChangeListener
                        )

                        statusPreference.setSummary(
                            when (it.status) {
                                AccessoryStatus.DISCONNECTED ->
                                    R.string.accessories_accessory_status_disconnected
                                AccessoryStatus.DISABLED -> R.string.accessories_accessory_status_disabled
                                AccessoryStatus.ENABLED -> R.string.accessories_accessory_status_enabled
                                else -> R.string.accessories_accessory_status_unknown
                            }
                        )

                        namePreference.summary = it.displayName

                        typePreference.setSummary(
                            when (it.type) {
                                AccessoryType.KEYBOARD -> R.string.accessories_accessory_type_keyboard
                                AccessoryType.ACTIVE_PEN ->
                                    R.string.accessories_accessory_type_active_pen
                                else -> R.string.accessories_accessory_type_unknown
                            }
                        )

                        it.batteryInfo?.also {
                            batteryInfoPreference.summary = BatteryUtils.formatBatteryInfo(
                                requireContext(), it
                            )
                        }
                        batteryInfoPreference.isVisible = it.batteryInfo != null

                        firmwareVersionPreference.summary = it.firmwareVersion
                        firmwareVersionPreference.isVisible = !it.firmwareVersion.isNullOrEmpty()

                        it.dataLinkInfo?.let { dataLinkInfo ->
                            dataLinkInfoIdPreference.summary = when (dataLinkInfo.type) {
                                DataLinkType.BLUETOOTH_LE -> getString(
                                    R.string.accessories_accessory_data_link_info_id_bluetooth_le,
                                    dataLinkInfo.id,
                                )

                                DataLinkType.USB -> getString(
                                    R.string.accessories_accessory_data_link_info_id_usb,
                                    dataLinkInfo.id,
                                )

                                else -> null
                            }
                        }
                        dataLinkInfoIdPreference.isVisible = !it.dataLinkInfo?.id.isNullOrEmpty()
                    }
                }
            } ?: throw IllegalStateException("AccessoryInfo is null")
        }
    }

    // Arguments
    private val accessoryId by lazy {
        requireArguments().getString(KEY_ACCESSORY_ID)!!
    }

    private var accessory: IAccessory? = null

    private var accessoryInfo: AccessoryInfo? = null

    private val enabledOnCheckedChangeListener =
        CompoundButton.OnCheckedChangeListener { _, isChecked ->
            val accessory = accessory ?: return@OnCheckedChangeListener

            // Disable the switch, the AIDL will re-enable it with onAccessoryStatusUpdated()
            enabledMainSwitchPreference.isEnabled = false

            try {
                accessory.setEnabled(isChecked)
            } catch (e: Exception) {
                Toast.makeText(
                    requireContext(),
                    R.string.accessories_accessory_set_enabled_error,
                    Toast.LENGTH_SHORT
                ).show()

                enabledMainSwitchPreference.isEnabled = true
                return@OnCheckedChangeListener
            }

            if (isChecked && usesBluetooth()) {
                requestBluetoothEnable()
            }
        }

    // A pen only reports its address once attached, so don't rely on the data link alone
    private fun usesBluetooth() = accessoryInfo?.dataLinkInfo?.type == DataLinkType.BLUETOOTH_LE

    private fun requestBluetoothEnable() {
        val accessoryInfo = accessoryInfo ?: return

        val adapter = requireContext().getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null || adapter.isEnabled) {
            return
        }

        AlertDialog.Builder(requireContext())
            .setTitle(R.string.accessories_bluetooth_required_title)
            .setMessage(
                getString(
                    R.string.accessories_bluetooth_required_message,
                    accessoryInfo.displayName,
                )
            )
            .setPositiveButton(R.string.accessories_bluetooth_required_turn_on) { _, _ ->
                if (!adapter.enable()) {
                    AlertDialog.Builder(requireContext())
                        .setTitle(R.string.accessories_bluetooth_off_title)
                        .setMessage(
                            getString(
                                R.string.accessories_bluetooth_off_message,
                                accessoryInfo.displayName,
                            )
                        )
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)

        addPreferencesFromResource(R.xml.accessory_settings)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val accessories = accessoriesInterface.getAccessories()
        accessory = accessories.firstOrNull { it -> it.accessoryInfo.id == accessoryId } ?: run {
            finishFragment()
            return
        }

        enabledMainSwitchPreference.addOnSwitchChangeListener(enabledOnCheckedChangeListener)

        // Hide the battery info preference until we get the first update
        batteryInfoPreference.isVisible = false

        // Hide the firmware version preference until we get the first update
        firmwareVersionPreference.isVisible = false

        accessoriesInterface.registerCallback(accessoriesCallback)

        accessory?.registerCallback(accessoryCallback)
    }

    override fun onDestroyView() {
        accessory?.unregisterCallback(accessoryCallback)

        accessoriesInterface.unregisterCallback(accessoriesCallback)

        super.onDestroyView()
    }

    companion object {
        private val KEY_ACCESSORY_ID = "accessoryId"

        /**
         * Create a [Bundle] to use as the arguments for this fragment.
         * @param accessoryId The [IAccessory] to display's ID
         */
        fun createArgs(
            accessoryId: String,
        ) = bundleOf(
            KEY_ACCESSORY_ID to accessoryId,
        )
    }
}
