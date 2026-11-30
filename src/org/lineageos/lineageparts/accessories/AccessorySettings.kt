/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.accessories

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.CompoundButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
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
    private val idPreference
        get() = findPreference<FooterPreference>("id")!!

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
            accessoryInfo?.also {
                this@AccessorySettings.accessoryInfo = it

                view?.also { v ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        updateEnabledMainSwitchPreference()

                        namePreference.summary = it.displayName

                        typePreference.setSummary(
                            when (it.type) {
                                AccessoryType.KEYBOARD -> R.string.accessories_accessory_type_keyboard
                                AccessoryType.ACTIVE_PEN ->
                                    R.string.accessories_accessory_type_active_pen
                                else -> R.string.accessories_accessory_type_unknown
                            }
                        )
                        typePreference.setIcon(
                            when (it.type) {
                                AccessoryType.KEYBOARD -> R.drawable.ic_keyboard
                                AccessoryType.ACTIVE_PEN -> R.drawable.ic_ink_pen
                                else -> R.drawable.ic_question_mark
                            }
                        )

                        idPreference.isVisible = !it.displayId.isNullOrEmpty()
                        idPreference.summary = resources.getString(
                            R.string.accessories_accessory_id_title,
                            it.displayId,
                        )
                    }
                }
            } ?: throw IllegalStateException("AccessoryInfo is null")
        }

        override fun onAccessoryStatusUpdated(status: Byte) {
            this@AccessorySettings.accessoryStatus = status

            view?.also { v ->
                viewLifecycleOwner.lifecycleScope.launch {
                    updateEnabledMainSwitchPreference()

                    enabledMainSwitchPreference.removeOnSwitchChangeListener(
                        enabledOnCheckedChangeListener
                    )
                    enabledMainSwitchPreference.isChecked = status == AccessoryStatus.ENABLED
                    enabledMainSwitchPreference.addOnSwitchChangeListener(
                        enabledOnCheckedChangeListener
                    )

                    statusPreference.setSummary(
                        when (accessoryStatus) {
                            AccessoryStatus.DISCONNECTED ->
                                R.string.accessories_accessory_status_disconnected
                            AccessoryStatus.DISABLED -> R.string.accessories_accessory_status_disabled
                            AccessoryStatus.ENABLED -> R.string.accessories_accessory_status_enabled
                            else -> R.string.accessories_accessory_status_unknown
                        }
                    )
                }
            }
        }

        override fun onBatteryInfoUpdated(batteryInfo: BatteryInfo?) {
            this@AccessorySettings.batteryInfo = batteryInfo

            view?.also { v ->
                viewLifecycleOwner.lifecycleScope.launch {
                    batteryInfo?.also {
                        batteryInfoPreference.summary = BatteryUtils.formatBatteryInfo(
                            requireContext(), it
                        )
                        batteryInfoPreference.setIcon(BatteryUtils.getDrawableResIdForStatus(it))
                    }

                    batteryInfoPreference.isVisible = batteryInfo != null
                }
            }
        }
    }

    // Arguments
    private val accessoryId by lazy {
        requireArguments().getString(KEY_ACCESSORY_ID)!!
    }

    private lateinit var accessory: IAccessory

    private lateinit var accessoryInfo: AccessoryInfo
    private var accessoryStatus: Byte? = null
    private var batteryInfo: BatteryInfo? = null

    private val enabledOnCheckedChangeListener =
        CompoundButton.OnCheckedChangeListener { _, isChecked ->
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

    // Only allow toggling once both the info and the status are known
    private fun updateEnabledMainSwitchPreference() {
        enabledMainSwitchPreference.isEnabled = ::accessoryInfo.isInitialized &&
                accessoryInfo.supportsToggling && accessoryStatus in listOf(
                    AccessoryStatus.DISABLED,
                    AccessoryStatus.ENABLED,
                )
    }

    // A pen only reports its address once attached, so don't rely on the data link alone
    private fun usesBluetooth() = accessoryInfo.dataLink?.type == DataLinkType.BLUETOOTH ||
            accessoryInfo.type == AccessoryType.ACTIVE_PEN

    private val enableBluetoothLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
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

    private fun requestBluetoothEnable() {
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
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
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

        accessoriesInterface.registerCallback(accessoriesCallback)

        accessory.registerCallback(accessoryCallback)
    }

    override fun onDestroyView() {
        accessory.unregisterCallback(accessoryCallback)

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
