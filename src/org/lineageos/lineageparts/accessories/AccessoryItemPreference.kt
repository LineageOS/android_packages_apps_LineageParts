/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.accessories

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.preference.Preference
import lineageos.accessories.AccessoryInfo
import lineageos.accessories.AccessoryType
import lineageos.accessories.BatteryInfo
import lineageos.accessories.DataLinkInfo
import lineageos.accessories.IAccessory
import lineageos.accessories.IAccessoryCallback
import org.lineageos.lineageparts.R

class AccessoryItemPreference(
    context: Context,
    val accessory: IAccessory,
    val accessoryId: String,
) : Preference(context) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val accessoryCallback = object : IAccessoryCallback.Stub() {
        override fun onAccessoryInfoUpdated(accessoryInfo: AccessoryInfo?) {
            accessoryInfo?.let {
                mainHandler.post {
                    title = it.displayName

                    setSummary(
                        when (it.type) {
                            AccessoryType.KEYBOARD -> R.string.accessories_accessory_type_keyboard
                            AccessoryType.ACTIVE_PEN -> R.string.accessories_accessory_type_active_pen
                            else -> R.string.accessories_accessory_type_unknown
                        }
                    )

                    setIcon(
                        when (it.type) {
                            AccessoryType.KEYBOARD -> R.drawable.ic_keyboard
                            AccessoryType.ACTIVE_PEN -> R.drawable.ic_ink_pen
                            else -> R.drawable.ic_question_mark
                        }
                    )
                }
            }
        }

        override fun onRequestDataLinkConnection(dataLinkInfo: DataLinkInfo?) {}
    }

    init {
        key = accessoryId
    }

    override fun onAttached() {
        super.onAttached()

        accessory.registerCallback(accessoryCallback)
    }

    override fun onDetached() {
        super.onDetached()

        accessory.unregisterCallback(accessoryCallback)
    }
}
