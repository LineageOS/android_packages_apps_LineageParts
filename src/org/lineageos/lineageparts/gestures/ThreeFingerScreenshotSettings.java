/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.gestures;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.ArraySet;

import lineageos.providers.LineageSettings;

import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;
import org.lineageos.lineageparts.search.BaseSearchIndexProvider;
import org.lineageos.lineageparts.search.Searchable;
import org.lineageos.lineageparts.utils.GenericUtils;

import java.util.Set;

public class ThreeFingerScreenshotSettings extends SettingsPreferenceFragment
        implements Searchable {

    private static final String KEY_THREE_FINGER_SCREENSHOT_SETTINGS =
            "three_finger_screenshot_settings";
    private static final String KEY_THREE_FINGER_SCREENSHOT_FOOTER =
            "three_finger_screenshot_footer";

    @Override
    public void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.three_finger_screenshot_settings);
    }

    public static void restoreThreeFingerScreenshot(final Context context) {
        GenericUtils.setComponentEnabled(context, ThreeFingerScreenshotSettings.class.getName(),
                isSupported(context));
    }

    private static boolean isSupported(final Context context) {
        return context.getPackageManager().hasSystemFeature(
                PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_DISTINCT);
    }

    public static final Searchable.SearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

        @Override
        public Set<String> getNonIndexableKeys(Context context) {
            final Set<String> result = new ArraySet<>();
            result.add(KEY_THREE_FINGER_SCREENSHOT_FOOTER);

            if (!isSupported(context)) {
                result.add(KEY_THREE_FINGER_SCREENSHOT_SETTINGS);
                result.add(LineageSettings.System.THREE_FINGER_SCREENSHOT);
            }
            return result;
        }
    };
}
