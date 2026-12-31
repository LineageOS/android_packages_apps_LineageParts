/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.content.Context;
import android.util.Log;

import androidx.annotation.StringRes;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import org.lineageos.internal.input.CustomKey;
import org.lineageos.internal.input.InputTrigger;
import org.lineageos.lineageparts.R;

import java.util.Map;

/**
 * Preferences for the actions of all {@link CustomKey}s.
 */
public final class CustomKeyPreferences {

    private static final String TAG = "CustomKeyPreferences";

    // By the names in config_customKeyNames
    private static final Map<String, Integer> CUSTOM_KEY_TITLES = Map.of(
            "assistant", R.string.custom_key_assistant_title,
            "top", R.string.custom_key_top_title);

    private CustomKeyPreferences() {
    }

    static void addTo(PreferenceScreen screen) {
        final Context context = screen.getContext();
        for (CustomKey key : CustomKey.getAll(context)) {
            final Integer titleResId = CUSTOM_KEY_TITLES.get(key.getName());
            if (titleResId == null) {
                Log.e(TAG, "Unknown custom key " + key.getName());
                continue;
            }
            final PreferenceCategory category = new PreferenceCategory(context);
            category.setKey("custom_key_" + key.getName());
            category.setTitle(titleResId);
            screen.addPreference(category);
            addAction(category, key.getPress(), R.string.hardware_keys_short_press_title);
            addAction(category, key.getHold(), R.string.hardware_keys_long_press_title);
        }
    }

    private static void addAction(PreferenceCategory category, InputTrigger trigger,
            @StringRes int titleResId) {
        final InputActionPreference preference = new InputActionPreference(category.getContext());
        preference.setTitle(titleResId);
        preference.setTrigger(trigger, ActionSettings.class);
        category.addPreference(preference);
    }

    public static class ActionSettings extends InputActionSettings {

        @Override
        protected InputTrigger findTrigger(Context context, String setting) {
            for (CustomKey key : CustomKey.getAll(context)) {
                if (key.getPress().getSetting().equals(setting)) {
                    return key.getPress();
                } else if (key.getHold().getSetting().equals(setting)) {
                    return key.getHold();
                }
            }
            return null;
        }
    }
}
