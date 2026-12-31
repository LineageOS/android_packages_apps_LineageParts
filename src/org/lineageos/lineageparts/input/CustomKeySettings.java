/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.os.Bundle;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

/**
 * Settings shown by {@link CustomKeySetupActivity}.
 */
public class CustomKeySettings extends SettingsBasePreferenceFragment {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferenceScreen(getPreferenceManager().createPreferenceScreen(
                getPreferenceManager().getContext()));
        CustomKeyPreferences.addTo(getPreferenceScreen());
    }

    @Override
    public void onResume() {
        super.onResume();
        InputActionPreference.refreshAll(getPreferenceScreen());
    }
}
