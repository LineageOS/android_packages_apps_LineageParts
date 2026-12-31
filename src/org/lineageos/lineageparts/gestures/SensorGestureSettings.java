/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.os.Bundle;
import android.util.ArraySet;
import android.util.Log;

import androidx.annotation.RawRes;
import androidx.annotation.StringRes;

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

import java.util.List;
import java.util.Map;
import java.util.Set;

public class SensorGestureSettings extends SettingsPreferenceFragment implements Searchable {

    private static final String TAG = "SensorGestureSettings";

    private static final String KEY_SENSOR_GESTURE_SETTINGS = "sensor_gesture_settings";
    private static final String KEY_SENSOR_GESTURE_FOOTER = "sensor_gesture_footer";

    // By the names in config_sensorGestureNames
    private static final Map<String, GestureInfo> GESTURES = Map.of(
            "back_double_tap", new GestureInfo(
                    R.string.sensor_gesture_back_double_tap_title,
                    R.raw.lottie_sensor_gesture_back_double_tap),
            "back_triple_tap", new GestureInfo(
                    R.string.sensor_gesture_back_triple_tap_title,
                    R.raw.lottie_sensor_gesture_back_triple_tap));

    /**
     * @param illustration the animation that shows the gesture, or 0 if there is none
     */
    private record GestureInfo(@StringRes int title, @RawRes int illustration) {
    }

    private static final Set<String> UNSUITABLE_ACTIONS = Set.of(
            InputAction.PAGE_UP,
            InputAction.PAGE_DOWN);

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.sensor_gesture_settings);

        final Context context = requireContext();
        for (SensorGestureTrigger gesture : getGestures(context)) {
            final InputActionPreference preference = new InputActionPreference(context);
            preference.setTitle(GESTURES.get(gesture.getName()).title());
            preference.setTrigger(gesture, ActionSettings.class);
            getPreferenceScreen().addPreference(preference);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        InputActionPreference.refreshAll(getPreferenceScreen());
    }

    private static List<SensorGestureTrigger> getGestures(final Context context) {
        return SensorGestureTrigger.getSupported(context).stream().filter(gesture -> {
            if (!GESTURES.containsKey(gesture.getName())) {
                Log.e(TAG, "Unknown sensor gesture " + gesture.getName());
                return false;
            }
            return true;
        }).toList();
    }

    public static class ActionSettings extends InputActionSettings {

        @Override
        protected InputTrigger findTrigger(final Context context, final String setting) {
            for (SensorGestureTrigger gesture : getGestures(context)) {
                if (gesture.getSetting().equals(setting)) {
                    return gesture;
                }
            }
            return null;
        }

        @Override
        protected int getIllustration(final InputTrigger trigger) {
            return GESTURES.get(((SensorGestureTrigger) trigger).getName()).illustration();
        }

        @Override
        protected int getSwitchTitle() {
            return R.string.input_action_use_gesture;
        }

        @Override
        protected boolean isSuitable(final String action) {
            return !UNSUITABLE_ACTIONS.contains(action);
        }
    }

    public static void restoreSensorGestures(final Context context) {
        GenericUtils.setComponentEnabled(context, SensorGestureSettings.class.getName(),
                !getGestures(context).isEmpty());
    }

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_SENSOR_GESTURE_FOOTER);

            if (getGestures(context).isEmpty()) {
                result.add(KEY_SENSOR_GESTURE_SETTINGS);
            }
            return result;
        }
    };
}
