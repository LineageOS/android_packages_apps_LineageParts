/*
 * SPDX-FileCopyrightText: 2016 The CyanogenMod project
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.UserHandle;
import android.util.ArraySet;

import lineageos.hardware.LineageHardwareManager;
import lineageos.hardware.TouchscreenGesture;

import org.lineageos.internal.input.InputAction;
import org.lineageos.internal.input.InputTrigger;
import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.input.InputActionPreference;
import org.lineageos.lineageparts.input.InputActionSettings;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;
import org.lineageos.lineageparts.utils.GenericUtils;
import org.lineageos.lineageparts.utils.ResourceUtils;

import java.util.Set;

public class TouchscreenGestureSettings extends SettingsPreferenceFragment
        implements Searchable {

    private static final String KEY_TOUCHSCREEN_GESTURE = "touchscreen_gesture";
    private static final String KEY_TOUCHSCREEN_GESTURE_SETTINGS =
            "touchscreen_gesture_settings";
    private static final String KEY_TOUCHSCREEN_GESTURE_HAPTIC_FEEDBACK =
            "touchscreen_gesture_haptic_feedback";
    private static final String TOUCHSCREEN_GESTURE_TITLE = KEY_TOUCHSCREEN_GESTURE + "_%s_title";

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.touchscreen_gesture_settings);

        if (isTouchscreenGesturesSupported(getContext())) {
            initTouchscreenGestures();
        }
    }

    private void initTouchscreenGestures() {
        final Context context = requireContext();
        for (final TouchscreenGesture gesture :
                LineageHardwareManager.getInstance(context).getTouchscreenGestures()) {
            getPreferenceScreen().addPreference(new GesturePreference(context, gesture));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        InputActionPreference.refreshAll(getPreferenceScreen());
    }

    private static class GesturePreference extends InputActionPreference {

        GesturePreference(final Context context, final TouchscreenGesture gesture) {
            super(context);
            setTitle(ResourceUtils.getLocalizedString(
                    context.getResources(), gesture.name, TOUCHSCREEN_GESTURE_TITLE));
            setTrigger(new TouchscreenGestureTrigger(context, gesture), ActionSettings.class);
        }

        @Override
        protected void refresh() {
            super.refresh();
            setIcon(getIconForAction(getAction()));
        }
    }

    public static class ActionSettings extends InputActionSettings {

        private TouchscreenGesture mGesture;

        @Override
        protected InputTrigger findTrigger(final Context context, final String setting) {
            for (final TouchscreenGesture gesture :
                    LineageHardwareManager.getInstance(context).getTouchscreenGestures()) {
                final InputTrigger trigger = new TouchscreenGestureTrigger(context, gesture);
                if (trigger.getSetting().equals(setting)) {
                    mGesture = gesture;
                    return trigger;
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
            // The gestures only work while the screen is off
            return InputAction.isAllowed(action, false /*screenOn*/, true /*keyguardOn*/);
        }

        @Override
        protected boolean saveAction(final InputTrigger trigger, final String action) {
            final LineageHardwareManager manager =
                    LineageHardwareManager.getInstance(requireContext());
            if (!manager.setTouchscreenGestureEnabled(mGesture, !InputAction.NONE.equals(action))
                    || !super.saveAction(trigger, action)) {
                return false;
            }
            sendUpdateBroadcast(requireContext(), manager.getTouchscreenGestures());
            return true;
        }
    }

    private static int getIconForAction(final String action) {
        switch (action) {
            case InputAction.CAMERA:
                return R.drawable.ic_gesture_action_camera;
            case InputAction.TORCH:
                return R.drawable.ic_gesture_action_flashlight;
            case InputAction.BROWSER:
                return R.drawable.ic_gesture_action_browser;
            case InputAction.DIALER:
                return R.drawable.ic_gesture_action_dialer;
            case InputAction.EMAIL:
                return R.drawable.ic_gesture_action_email;
            case InputAction.MESSAGES:
                return R.drawable.ic_gesture_action_messages;
            case InputAction.PLAY_PAUSE:
                return R.drawable.ic_gesture_action_play_pause;
            case InputAction.PREVIOUS_TRACK:
                return R.drawable.ic_gesture_action_previous_track;
            case InputAction.NEXT_TRACK:
                return R.drawable.ic_gesture_action_next_track;
            case InputAction.VOLUME_DOWN:
                return R.drawable.ic_gesture_action_volume_down;
            case InputAction.VOLUME_UP:
                return R.drawable.ic_gesture_action_volume_up;
            case InputAction.AMBIENT_DISPLAY:
                return R.drawable.ic_gesture_action_ambient_display;
            default:
                return R.drawable.ic_gesture_action_none;
        }
    }

    public static void restoreTouchscreenGestures(final Context context) {
        GenericUtils.setComponentEnabled(context, TouchscreenGestureSettings.class.getName(),
                isTouchscreenGesturesSupported(context));
    }

    public static void restoreTouchscreenGestureStates(final Context context) {
        if (!isTouchscreenGesturesSupported(context)) {
            return;
        }

        final LineageHardwareManager manager = LineageHardwareManager.getInstance(context);
        final TouchscreenGesture[] gestures = manager.getTouchscreenGestures();
        for (final TouchscreenGesture gesture : gestures) {
            manager.setTouchscreenGestureEnabled(gesture, !InputAction.NONE.equals(
                    new TouchscreenGestureTrigger(context, gesture).getAction(context)));
        }

        sendUpdateBroadcast(context, gestures);
    }

    private static boolean isTouchscreenGesturesSupported(final Context context) {
        final LineageHardwareManager manager = LineageHardwareManager.getInstance(context);
        return manager.isSupported(LineageHardwareManager.FEATURE_TOUCHSCREEN_GESTURES);
    }

    private static void sendUpdateBroadcast(final Context context,
            final TouchscreenGesture[] gestures) {
        final Intent intent = new Intent(TouchscreenGestureConstants.UPDATE_PREFS_ACTION);
        final int[] keycodes = new int[gestures.length];
        final String[] actions = new String[gestures.length];
        for (final TouchscreenGesture gesture : gestures) {
            keycodes[gesture.id] = gesture.keycode;
            actions[gesture.id] =
                    new TouchscreenGestureTrigger(context, gesture).getAction(context);
        }
        intent.putExtra(TouchscreenGestureConstants.UPDATE_EXTRA_KEYCODE_MAPPING, keycodes);
        intent.putExtra(TouchscreenGestureConstants.UPDATE_EXTRA_ACTION_MAPPING, actions);
        intent.setFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY);
        context.sendBroadcastAsUser(intent, UserHandle.CURRENT);
    }

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();

            if (!isTouchscreenGesturesSupported(context)) {
                result.add(KEY_TOUCHSCREEN_GESTURE_SETTINGS);
                result.add(KEY_TOUCHSCREEN_GESTURE_HAPTIC_FEEDBACK);
            }
            return result;
        }
    };
}
