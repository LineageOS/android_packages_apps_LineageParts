/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.content.Context;
import android.content.pm.PackageManager;

import androidx.annotation.StringRes;

import org.lineageos.internal.input.InputAction;
import org.lineageos.lineageparts.R;

import java.util.List;

/**
 * Titles and categories of the {@link InputAction}s.
 */
enum InputActionCategory {

    GENERAL(0,
            new Entry(InputAction.SAME_AS_PRESS, R.string.input_action_same_as_press)),
    APPS(R.string.input_action_category_apps,
            new Entry(InputActionCategory.OPEN_APP, R.string.input_action_choose_app),
            new Entry(InputAction.CAMERA, R.string.input_action_camera),
            new Entry(InputAction.ASSISTANT, R.string.input_action_assistant),
            new Entry(InputAction.BROWSER, R.string.input_action_browser),
            new Entry(InputAction.DIALER, R.string.input_action_dialer),
            new Entry(InputAction.EMAIL, R.string.input_action_email),
            new Entry(InputAction.MESSAGES, R.string.input_action_messages)),
    DEVICE(R.string.input_action_category_device,
            new Entry(InputAction.TORCH, R.string.input_action_torch),
            new Entry(InputAction.SCREENSHOT, R.string.power_menu_screenshot_title),
            new Entry(InputAction.AMBIENT_DISPLAY, R.string.input_action_ambient_display)),
    MEDIA(R.string.input_action_category_media,
            new Entry(InputAction.PLAY_PAUSE, R.string.input_action_play_pause),
            new Entry(InputAction.PREVIOUS_TRACK, R.string.input_action_previous_track),
            new Entry(InputAction.NEXT_TRACK, R.string.input_action_next_track),
            new Entry(InputAction.VOLUME_DOWN, R.string.input_action_volume_down),
            new Entry(InputAction.VOLUME_UP, R.string.input_action_volume_up)),
    NAVIGATION(R.string.input_action_category_navigation,
            new Entry(InputAction.HOME, R.string.input_action_home),
            new Entry(InputAction.BACK, R.string.input_action_back),
            new Entry(InputAction.RECENTS, R.string.input_action_recents),
            new Entry(InputAction.PAGE_UP, R.string.input_action_page_up),
            new Entry(InputAction.PAGE_DOWN, R.string.input_action_page_down));

    /** Not an action, stands for opening any app. */
    static final String OPEN_APP = "open_app";

    @StringRes
    final int titleResId;
    final List<Entry> entries;

    InputActionCategory(@StringRes int titleResId, Entry... entries) {
        this.titleResId = titleResId;
        this.entries = List.of(entries);
    }

    record Entry(String action, @StringRes int titleResId) {
    }

    static CharSequence getTitle(Context context, String action) {
        if (InputAction.NONE.equals(action)) {
            return context.getText(R.string.off);
        }
        final String packageName = InputAction.getPackageName(action);
        if (packageName != null) {
            final CharSequence label = getAppLabel(context, packageName);
            return label != null ? label
                    : context.getText(R.string.input_action_app_not_installed);
        }
        for (InputActionCategory category : values()) {
            for (Entry entry : category.entries) {
                if (entry.action.equals(action)) {
                    return context.getText(entry.titleResId);
                }
            }
        }
        return context.getText(R.string.input_action_unknown);
    }

    /**
     * @return the name of the app, or null if it is not installed
     */
    static CharSequence getAppLabel(Context context, String packageName) {
        final PackageManager pm = context.getPackageManager();
        try {
            return pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
                    .loadLabel(pm);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }
}
