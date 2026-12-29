/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.content.ComponentName;
import android.content.Context;
import android.os.UserHandle;
import android.text.TextUtils;
import android.view.KeyEvent;

import lineageos.providers.LineageSettings;

import java.util.StringJoiner;

final class ExtraButtonActions {

    static final String NONE = "none";

    private static final String KEY_PREFIX = "key:";
    private static final String APP_PREFIX = "app:";
    private static final String ENTRY_DELIMITER = ",";

    private ExtraButtonActions() {
    }

    static String get(Context context, ExtraButton button, ExtraButtonPress press) {
        final String prefix = getEntryPrefix(button, press);
        for (String entry : readEntries(context)) {
            if (entry.startsWith(prefix)) {
                return entry.substring(prefix.length());
            }
        }
        return press == ExtraButtonPress.PRESS ? button.defaultAction : NONE;
    }

    static boolean set(Context context, ExtraButton button, ExtraButtonPress press,
            String action) {
        final String prefix = getEntryPrefix(button, press);
        final StringJoiner entries = new StringJoiner(ENTRY_DELIMITER);
        for (String entry : readEntries(context)) {
            if (!entry.startsWith(prefix)) {
                entries.add(entry);
            }
        }
        entries.add(prefix + action);
        return LineageSettings.System.putStringForUser(context.getContentResolver(),
                LineageSettings.System.EXTRA_BUTTON_ACTIONS, entries.toString(),
                UserHandle.USER_CURRENT);
    }

    static String sendKey(int keyCode) {
        return KEY_PREFIX + keyCode;
    }

    static String openApp(ComponentName app) {
        return APP_PREFIX + app.flattenToString();
    }

    static int getKeyCode(String action) {
        if (!action.startsWith(KEY_PREFIX)) {
            return KeyEvent.KEYCODE_UNKNOWN;
        }
        try {
            return Integer.parseInt(action.substring(KEY_PREFIX.length()));
        } catch (NumberFormatException e) {
            return KeyEvent.KEYCODE_UNKNOWN;
        }
    }

    static ComponentName getApp(String action) {
        return action.startsWith(APP_PREFIX)
                ? ComponentName.unflattenFromString(action.substring(APP_PREFIX.length()))
                : null;
    }

    private static String getEntryPrefix(ExtraButton button, ExtraButtonPress press) {
        return button.scanCode + ":" + press.key + ":";
    }

    private static String[] readEntries(Context context) {
        final String entries = LineageSettings.System.getStringForUser(
                context.getContentResolver(), LineageSettings.System.EXTRA_BUTTON_ACTIONS,
                UserHandle.USER_CURRENT);
        return TextUtils.isEmpty(entries) ? new String[0] : entries.split(ENTRY_DELIMITER);
    }
}
