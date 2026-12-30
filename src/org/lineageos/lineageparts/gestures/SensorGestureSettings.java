/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.ContentResolver;
import android.content.Context;
import android.os.Bundle;
import android.util.ArraySet;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import lineageos.providers.LineageSettings;

import org.lineageos.internal.util.GestureActionExecutor;
import org.lineageos.internal.util.SensorGesture;
import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;
import org.lineageos.lineageparts.utils.GenericUtils;
import org.lineageos.lineageparts.utils.ResourceUtils;

import java.util.Set;

public class SensorGestureSettings extends SettingsPreferenceFragment implements Searchable {

    private static final String KEY_SENSOR_GESTURE_SETTINGS = "sensor_gesture_settings";
    private static final String KEY_SENSOR_GESTURE_FOOTER = "sensor_gesture_footer";
    private static final String SENSOR_GESTURE_TITLE = "sensor_gesture_%s_title";

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.sensor_gesture_settings);

        for (SensorGesture gesture : SensorGesture.getSupported(requireContext())) {
            getPreferenceScreen().addPreference(createPreference(gesture));
        }
    }

    private Preference createPreference(SensorGesture gesture) {
        final ContentResolver resolver = requireContext().getContentResolver();
        final ListPreference preference = new ListPreference(requireContext());
        preference.setKey(gesture.getSetting());
        preference.setPersistent(false);
        preference.setTitle(ResourceUtils.getLocalizedString(
                getResources(), gesture.getName(), SENSOR_GESTURE_TITLE));
        preference.setDialogTitle(R.string.touchscreen_gesture_action_dialog_title);
        preference.setEntries(R.array.sensor_gesture_action_entries);
        preference.setEntryValues(R.array.sensor_gesture_action_values);
        preference.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        preference.setValue(String.valueOf(LineageSettings.Secure.getInt(resolver,
                gesture.getSetting(), GestureActionExecutor.ACTION_NONE)));
        preference.setOnPreferenceChangeListener((pref, value) ->
                LineageSettings.Secure.putString(resolver, pref.getKey(), (String) value));
        return preference;
    }

    public static void restoreSensorGestures(final Context context) {
        GenericUtils.setComponentEnabled(context, SensorGestureSettings.class.getName(),
                !SensorGesture.getSupported(context).isEmpty());
    }

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_SENSOR_GESTURE_FOOTER);

            if (SensorGesture.getSupported(context).isEmpty()) {
                result.add(KEY_SENSOR_GESTURE_SETTINGS);
            }
            return result;
        }
    };
}
