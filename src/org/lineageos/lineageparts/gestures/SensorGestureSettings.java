/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.os.Bundle;
import android.util.ArraySet;

import org.lineageos.internal.input.InputAction;
import org.lineageos.internal.input.InputTrigger;
import org.lineageos.internal.input.SensorGestureTrigger;
import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.input.InputActionPreference;
import org.lineageos.lineageparts.input.InputActionSettings;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;
import org.lineageos.lineageparts.utils.GenericUtils;
import org.lineageos.lineageparts.utils.ResourceUtils;

import java.util.Set;

public class SensorGestureSettings extends SettingsPreferenceFragment implements Searchable {

    private static final String KEY_SENSOR_GESTURE_SETTINGS = "sensor_gesture_settings";
    private static final String KEY_SENSOR_GESTURE_FOOTER = "sensor_gesture_footer";
    private static final String SENSOR_GESTURE_TITLE = "sensor_gesture_%s_title";

    private static final Set<String> UNSUITABLE_ACTIONS = Set.of(
            InputAction.PAGE_UP,
            InputAction.PAGE_DOWN);

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.sensor_gesture_settings);

        final Context context = requireContext();
        for (SensorGestureTrigger gesture : SensorGestureTrigger.getSupported(context)) {
            final InputActionPreference preference = new InputActionPreference(context);
            preference.setTitle(ResourceUtils.getLocalizedString(
                    getResources(), gesture.getName(), SENSOR_GESTURE_TITLE));
            preference.setTrigger(gesture, ActionSettings.class);
            getPreferenceScreen().addPreference(preference);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        InputActionPreference.refreshAll(getPreferenceScreen());
    }

    public static class ActionSettings extends InputActionSettings {

        @Override
        protected InputTrigger findTrigger(final Context context, final String setting) {
            for (SensorGestureTrigger gesture : SensorGestureTrigger.getSupported(context)) {
                if (gesture.getSetting().equals(setting)) {
                    return gesture;
                }
            }
            return null;
        }

        @Override
        protected int getSwitchTitle() {
            return R.string.input_action_use_gesture;
        }

        @Override
        protected boolean isSuitable(final String action) {
            return !UNSUITABLE_ACTIONS.contains(action);
        }

        @Override
        protected int getIllustration(final InputTrigger trigger) {
            final String name = ((SensorGestureTrigger) trigger).getName();
            return getResources().getIdentifier("lottie_sensor_gesture_" + name, "raw",
                    requireContext().getPackageName());
        }
    }

    public static void restoreSensorGestures(final Context context) {
        GenericUtils.setComponentEnabled(context, SensorGestureSettings.class.getName(),
                !SensorGestureTrigger.getSupported(context).isEmpty());
    }

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_SENSOR_GESTURE_FOOTER);

            if (SensorGestureTrigger.getSupported(context).isEmpty()) {
                result.add(KEY_SENSOR_GESTURE_SETTINGS);
            }
            return result;
        }
    };
}
