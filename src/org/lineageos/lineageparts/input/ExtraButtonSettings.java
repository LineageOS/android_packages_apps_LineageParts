/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.KeyEvent;

import androidx.annotation.StringRes;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.lineageparts.R;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ExtraButtonSettings extends SettingsBasePreferenceFragment {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        final Context context = getPreferenceManager().getContext();
        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        final Map<String, CharSequence> choices = loadChoices(context);

        final List<ExtraButton> buttons = ExtraButton.getAll(context);
        for (int i = 0; i < buttons.size(); i++) {
            final ExtraButton button = buttons.get(i);
            final String name = TextUtils.isEmpty(button.name)
                    ? context.getString(R.string.extra_button_default_name, i + 1) : button.name;
            final PreferenceCategory category = new PreferenceCategory(context);
            category.setKey(String.valueOf(button.scanCode));
            category.setTitle(name);
            screen.addPreference(category);
            for (ExtraButtonPress press : ExtraButtonPress.values()) {
                category.addPreference(createPreference(context, button, name, press, choices));
            }
        }
        setPreferenceScreen(screen);
    }

    private static ListPreference createPreference(Context context, ExtraButton button,
            String name, ExtraButtonPress press, Map<String, CharSequence> choices) {
        final ListPreference preference = new ListPreference(context);
        preference.setKey(button.scanCode + ":" + press.key);
        preference.setPersistent(false);
        preference.setTitle(press.titleResId);
        preference.setDialogTitle(name);
        preference.setEntries(choices.values().toArray(new CharSequence[0]));
        preference.setEntryValues(choices.keySet().toArray(new CharSequence[0]));
        preference.setValue(ExtraButtonActions.get(context, button, press));
        preference.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        preference.setOnPreferenceChangeListener((changed, action) ->
                ExtraButtonActions.set(context, button, press, (String) action));
        return preference;
    }

    private static Map<String, CharSequence> loadChoices(Context context) {
        final Map<String, CharSequence> choices = new LinkedHashMap<>();
        choices.put(ExtraButtonActions.NONE, context.getText(R.string.extra_button_action_none));
        addKey(context, choices, KeyEvent.KEYCODE_VOICE_ASSIST,
                R.string.extra_button_action_assistant);
        addKey(context, choices, KeyEvent.KEYCODE_SYSRQ, R.string.extra_button_action_screenshot);
        addKey(context, choices, KeyEvent.KEYCODE_HOME, R.string.extra_button_action_home);
        addKey(context, choices, KeyEvent.KEYCODE_BACK, R.string.extra_button_action_back);
        addKey(context, choices, KeyEvent.KEYCODE_APP_SWITCH,
                R.string.extra_button_action_recents);
        addKey(context, choices, KeyEvent.KEYCODE_PAGE_UP, R.string.extra_button_action_page_up);
        addKey(context, choices, KeyEvent.KEYCODE_PAGE_DOWN,
                R.string.extra_button_action_page_down);
        addKey(context, choices, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                R.string.extra_button_action_play_pause);
        addApps(context, choices);
        return choices;
    }

    private static void addKey(Context context, Map<String, CharSequence> choices, int keyCode,
            @StringRes int titleResId) {
        choices.put(ExtraButtonActions.sendKey(keyCode), context.getText(titleResId));
    }

    private static void addApps(Context context, Map<String, CharSequence> choices) {
        final PackageManager packageManager = context.getPackageManager();
        final Intent launcherIntent =
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        final List<ResolveInfo> apps = new ArrayList<>(packageManager.queryIntentActivities(
                launcherIntent, PackageManager.ResolveInfoFlags.of(0)));
        apps.sort(new ResolveInfo.DisplayNameComparator(packageManager));
        for (ResolveInfo app : apps) {
            choices.put(ExtraButtonActions.openApp(app.activityInfo.getComponentName()),
                    context.getString(R.string.extra_button_action_open_app,
                            app.loadLabel(packageManager)));
        }
    }
}
