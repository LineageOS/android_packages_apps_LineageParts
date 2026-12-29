/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.content.Context;
import android.content.res.Resources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class ExtraButton {

    final int scanCode;
    final String name;
    final String defaultAction;

    private ExtraButton(int scanCode, String name, String defaultAction) {
        this.scanCode = scanCode;
        this.name = name;
        this.defaultAction = defaultAction;
    }

    static List<ExtraButton> getAll(Context context) {
        final Resources res = context.getResources();
        final int[] scanCodes = res.getIntArray(
                org.lineageos.platform.internal.R.array.config_extraButtonScanCodes);
        final String[] names = res.getStringArray(
                org.lineageos.platform.internal.R.array.config_extraButtonNames);
        final String[] defaultActions = res.getStringArray(
                org.lineageos.platform.internal.R.array.config_extraButtonDefaultActions);

        final List<ExtraButton> buttons = new ArrayList<>(scanCodes.length);
        for (int i = 0; i < scanCodes.length; i++) {
            buttons.add(new ExtraButton(scanCodes[i],
                    i < names.length ? names[i] : "",
                    i < defaultActions.length ? defaultActions[i] : ExtraButtonActions.NONE));
        }
        return Collections.unmodifiableList(buttons);
    }
}
