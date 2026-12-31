/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;

import androidx.preference.PreferenceManager;

import lineageos.hardware.TouchscreenGesture;
import lineageos.providers.LineageSettings;

import org.lineageos.internal.input.InputAction;
import org.lineageos.internal.input.InputTrigger;
import org.lineageos.lineageparts.R;

/**
 * Gesture that is detected by the touchscreen while the screen is off.
 *
 * The gestures are enabled for all users, so this uses the settings of the calling user.
 */
class TouchscreenGestureTrigger extends InputTrigger {

    // Indexed by the numbers in config_defaultTouchscreenGestureActions
    private static final String[] NUMBERED_ACTIONS = {
            InputAction.NONE,
            InputAction.TORCH,
            InputAction.CAMERA,
            InputAction.BROWSER,
            InputAction.DIALER,
            InputAction.EMAIL,
            InputAction.MESSAGES,
            InputAction.PLAY_PAUSE,
            InputAction.PREVIOUS_TRACK,
            InputAction.NEXT_TRACK,
            InputAction.VOLUME_DOWN,
            InputAction.VOLUME_UP,
            InputAction.AMBIENT_DISPLAY,
    };

    private final String mOldPreference;

    TouchscreenGestureTrigger(Context context, TouchscreenGesture gesture) {
        super(SETTING_PREFIX + "touchscreen_gesture_" + gesture.id,
                loadDefaultAction(context, gesture));
        mOldPreference = "touchscreen_gesture_" + gesture.id;
    }

    private static String loadDefaultAction(Context context, TouchscreenGesture gesture) {
        final int[] actions = context.getResources().getIntArray(
                R.array.config_defaultTouchscreenGestureActions);
        return gesture.id < actions.length ? fromNumber(actions[gesture.id]) : InputAction.NONE;
    }

    private static String fromNumber(int number) {
        return number >= 0 && number < NUMBERED_ACTIONS.length
                ? NUMBERED_ACTIONS[number] : InputAction.NONE;
    }

    @Override
    protected String getStoredAction(Context context) {
        final String action = LineageSettings.Secure.getString(
                context.getContentResolver(), getSetting());
        if (action != null) {
            return action;
        }

        // Older versions stored the number of the action in the preferences
        final String number = PreferenceManager.getDefaultSharedPreferences(context)
                .getString(mOldPreference, null);
        try {
            return number == null ? null : fromNumber(Integer.parseInt(number));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public boolean setAction(Context context, String action) {
        return LineageSettings.Secure.putString(
                context.getContentResolver(), getSetting(), action);
    }
}
