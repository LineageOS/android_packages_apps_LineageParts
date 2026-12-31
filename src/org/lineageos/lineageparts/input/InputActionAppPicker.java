/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;

import com.android.settingslib.utils.ThreadUtils;
import com.android.settingslib.widget.SelectorWithWidgetPreference;

import org.lineageos.lineageparts.SettingsPreferenceFragment;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lets the user choose an app and returns its package name to the caller.
 */
public class InputActionAppPicker extends SettingsPreferenceFragment
        implements SelectorWithWidgetPreference.OnClickListener {

    static final String EXTRA_PACKAGE_NAME = "package_name";

    private record App(String packageName, CharSequence label, Drawable icon) {
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setPreferenceScreen(getPreferenceManager().createPreferenceScreen(
                getPreferenceManager().getContext()));

        final PackageManager pm = requireContext().getPackageManager();
        ThreadUtils.postOnBackgroundThread(() -> {
            final List<App> apps = loadApps(pm);
            ThreadUtils.postOnMainThread(() -> showApps(apps));
        });
    }

    private static List<App> loadApps(PackageManager pm) {
        final Intent intent =
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        final List<App> apps = new ArrayList<>();
        final Set<String> packageNames = new HashSet<>();
        for (ResolveInfo info : pm.queryIntentActivities(intent,
                PackageManager.ResolveInfoFlags.of(0))) {
            final ApplicationInfo app = info.activityInfo.applicationInfo;
            if (packageNames.add(app.packageName)) {
                apps.add(new App(app.packageName, app.loadLabel(pm), app.loadIcon(pm)));
            }
        }
        final Collator collator = Collator.getInstance();
        apps.sort(Comparator.comparing(app -> app.label().toString(), collator));
        return apps;
    }

    private void showApps(List<App> apps) {
        if (!isAdded()) {
            return;
        }

        final Context context = getPreferenceScreen().getContext();
        final String selected = requireArguments().getString(EXTRA_PACKAGE_NAME);
        for (App app : apps) {
            final SelectorWithWidgetPreference preference =
                    new SelectorWithWidgetPreference(context);
            preference.setKey(app.packageName());
            preference.setPersistent(false);
            preference.setTitle(app.label());
            preference.setIcon(app.icon());
            preference.setChecked(app.packageName().equals(selected));
            preference.setOnClickListener(this);
            getPreferenceScreen().addPreference(preference);
        }
    }

    @Override
    public void onRadioButtonClicked(SelectorWithWidgetPreference preference) {
        requireActivity().setResult(Activity.RESULT_OK,
                new Intent().putExtra(EXTRA_PACKAGE_NAME, preference.getKey()));
        requireActivity().finish();
    }
}
