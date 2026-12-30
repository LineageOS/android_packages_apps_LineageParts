/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.os.Bundle;
import android.util.ArraySet;

import lineageos.providers.LineageSettings;

import org.lineageos.internal.util.BackTapUtils;
import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;
import org.lineageos.lineageparts.utils.GenericUtils;

import java.util.Set;

public class BackTapSettings extends SettingsPreferenceFragment implements Searchable {

    private static final String KEY_BACK_TAP_SETTINGS = "back_tap_settings";
    private static final String KEY_BACK_TAP_FOOTER = "back_tap_footer";

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.back_tap_settings);

        if (BackTapUtils.getDoubleTapSensor(requireContext()) == null) {
            removePreference(LineageSettings.System.BACK_TAP_DOUBLE_ACTION);
        }
        if (BackTapUtils.getTripleTapSensor(requireContext()) == null) {
            removePreference(LineageSettings.System.BACK_TAP_TRIPLE_ACTION);
        }
    }

    public static void restoreBackTap(final Context context) {
        GenericUtils.setComponentEnabled(context, BackTapSettings.class.getName(),
                BackTapUtils.isSupported(context));
    }

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_BACK_TAP_FOOTER);

            if (!BackTapUtils.isSupported(context)) {
                result.add(KEY_BACK_TAP_SETTINGS);
            }
            if (BackTapUtils.getDoubleTapSensor(context) == null) {
                result.add(LineageSettings.System.BACK_TAP_DOUBLE_ACTION);
            }
            if (BackTapUtils.getTripleTapSensor(context) == null) {
                result.add(LineageSettings.System.BACK_TAP_TRIPLE_ACTION);
            }
            return result;
        }
    };
}
