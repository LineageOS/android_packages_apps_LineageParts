/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import androidx.annotation.StringRes;

import org.lineageos.lineageparts.R;

enum ExtraButtonPress {
    PRESS("press", R.string.extra_button_press_title),
    HOLD("hold", R.string.extra_button_hold_title);

    final String key;
    @StringRes
    final int titleResId;

    ExtraButtonPress(String key, @StringRes int titleResId) {
        this.key = key;
        this.titleResId = titleResId;
    }
}
