/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.os.Bundle;
import android.util.ArraySet;

import org.lineageos.internal.util.SensorGesture;
import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;
import org.lineageos.lineageparts.utils.GenericUtils;

import java.util.Set;

public class SensorGestureSettings extends SettingsPreferenceFragment implements Searchable {

    private static final String KEY_SENSOR_GESTURE_SETTINGS = "sensor_gesture_settings";
    private static final String KEY_SENSOR_GESTURE_FOOTER = "sensor_gesture_footer";

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.sensor_gesture_settings);

        for (SensorGesture gesture : SensorGesture.values()) {
            if (gesture.getSensor(requireContext()) == null) {
                removePreference(gesture.getSetting());
            }
        }
    }

    public static void restoreSensorGestures(final Context context) {
        GenericUtils.setComponentEnabled(context, SensorGestureSettings.class.getName(),
                SensorGesture.isAnySupported(context));
    }

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_SENSOR_GESTURE_FOOTER);

            if (!SensorGesture.isAnySupported(context)) {
                result.add(KEY_SENSOR_GESTURE_SETTINGS);
            }
            for (SensorGesture gesture : SensorGesture.values()) {
                if (gesture.getSensor(context) == null) {
                    result.add(gesture.getSetting());
                }
            }
            return result;
        }
    };
}
