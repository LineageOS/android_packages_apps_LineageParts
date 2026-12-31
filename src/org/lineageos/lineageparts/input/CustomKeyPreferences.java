/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.content.Context;

import androidx.annotation.StringRes;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import org.lineageos.internal.input.CustomKey;
import org.lineageos.internal.input.InputTrigger;
import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.utils.ResourceUtils;

/**
 * Preferences for the actions of all {@link CustomKey}s.
 */
public final class CustomKeyPreferences {

    private static final String CUSTOM_KEY_TITLE = "custom_key_%s_title";

    private CustomKeyPreferences() {
    }

    static void addTo(PreferenceScreen screen) {
        final Context context = screen.getContext();
        for (CustomKey key : CustomKey.getAll(context)) {
            final PreferenceCategory category = new PreferenceCategory(context);
            category.setKey("custom_key_" + key.getName());
            category.setTitle(ResourceUtils.getLocalizedString(
                    context.getResources(), key.getName(), CUSTOM_KEY_TITLE));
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
