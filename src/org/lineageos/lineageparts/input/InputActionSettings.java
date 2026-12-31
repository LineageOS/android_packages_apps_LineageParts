/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.RawRes;
import androidx.annotation.StringRes;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.IllustrationPreference;
import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SelectorWithWidgetPreference;

import lineageos.preference.PartsList;

import org.lineageos.internal.input.InputAction;
import org.lineageos.internal.input.InputTrigger;
import org.lineageos.lineageparts.PartsActivity;
import org.lineageos.lineageparts.R;
import org.lineageos.lineageparts.SettingsPreferenceFragment;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Lets the user choose the action of an {@link InputTrigger}.
 */
public abstract class InputActionSettings extends SettingsPreferenceFragment
        implements SelectorWithWidgetPreference.OnClickListener {

    static final String ARG_SETTING = "setting";

    private static final String LAST_ACTIONS = "last_input_actions";

    // Any app can be opened, so only show these if they are in use
    private static final Set<String> REPLACED_ACTIONS = Set.of(
            InputAction.BROWSER,
            InputAction.DIALER,
            InputAction.EMAIL,
            InputAction.MESSAGES);

    private final ActivityResultLauncher<Intent> mAppPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    changeAction(InputAction.forApp(result.getData().getStringExtra(
                            InputActionAppPicker.EXTRA_PACKAGE_NAME)));
                }
            });

    private final List<SelectorWithWidgetPreference> mActionPreferences = new ArrayList<>();

    private InputTrigger mTrigger;
    private MainSwitchPreference mSwitch;

    /**
     * @return the trigger with the given setting, or null if there is none
     */
    protected abstract InputTrigger findTrigger(Context context, String setting);

    /**
     * @return whether to offer the action
     */
    protected boolean isSuitable(String action) {
        return true;
    }

    /**
     * @return the title of the switch that turns the trigger on and off
     */
    @StringRes
    protected int getSwitchTitle() {
        return R.string.input_action_use_shortcut;
    }

    /**
     * @return the animation that shows how to use the trigger, or 0 if there is none
     */
    @RawRes
    protected int getIllustration(InputTrigger trigger) {
        return 0;
    }

    protected boolean saveAction(InputTrigger trigger, String action) {
        return trigger.setAction(requireContext(), action);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(
                getPreferenceManager().getContext());
        setPreferenceScreen(screen);

        mTrigger = findTrigger(requireContext(), requireArguments().getString(ARG_SETTING));
        if (mTrigger == null) {
            requireActivity().finish();
            return;
        }

        final int illustration = getIllustration(mTrigger);
        if (illustration != 0) {
            final IllustrationPreference preference =
                    new IllustrationPreference(screen.getContext());
            preference.setLottieAnimationResId(illustration);
            screen.addPreference(preference);
        }

        mSwitch = new MainSwitchPreference(screen.getContext());
        mSwitch.setPersistent(false);
        mSwitch.setTitle(getSwitchTitle());
        mSwitch.setOnPreferenceChangeListener((preference, newValue) ->
                changeAction((Boolean) newValue ? getLastAction() : InputAction.NONE));
        screen.addPreference(mSwitch);

        final String selectedAction = getSelectedAction();
        for (InputActionCategory category : InputActionCategory.values()) {
            final List<InputActionCategory.Entry> entries = category.entries.stream()
                    .filter(entry -> isOffered(entry.action(), selectedAction))
                    .toList();
            if (entries.isEmpty()) {
                continue;
            }

            PreferenceGroup group = screen;
            if (category.titleResId != 0) {
                group = new PreferenceCategory(screen.getContext());
                group.setTitle(category.titleResId);
                screen.addPreference(group);
            }
            for (InputActionCategory.Entry entry : entries) {
                final SelectorWithWidgetPreference preference =
                        new SelectorWithWidgetPreference(screen.getContext());
                preference.setKey(entry.action());
                preference.setPersistent(false);
                preference.setTitle(entry.titleResId());
                preference.setOnClickListener(this);
                group.addPreference(preference);
                mActionPreferences.add(preference);
            }
        }
        updateSelection();
    }

    private boolean isOffered(String action, String selectedAction) {
        if (action.equals(selectedAction)) {
            return true;
        }
        if (InputAction.SAME_AS_PRESS.equals(action)) {
            return action.equals(mTrigger.getDefaultAction());
        }
        return !REPLACED_ACTIONS.contains(action) && isSuitable(action);
    }

    @Override
    public void onRadioButtonClicked(SelectorWithWidgetPreference preference) {
        if (InputActionCategory.OPEN_APP.equals(preference.getKey())) {
            chooseApp();
        } else {
            changeAction(preference.getKey());
        }
    }

    private void chooseApp() {
        final Bundle args = new Bundle();
        args.putString(InputActionAppPicker.EXTRA_PACKAGE_NAME,
                InputAction.getPackageName(getSelectedAction()));
        mAppPicker.launch(new Intent()
                .setComponent(PartsList.LINEAGEPARTS_ACTIVITY)
                .putExtra(PartsActivity.EXTRA_SHOW_FRAGMENT, InputActionAppPicker.class.getName())
                .putExtra(PartsActivity.EXTRA_SHOW_FRAGMENT_ARGUMENTS, args)
                .putExtra(PartsActivity.EXTRA_SHOW_FRAGMENT_TITLE_RESID, R.string.choose_app));
    }

    private boolean changeAction(String action) {
        final String previousAction = mTrigger.getAction(requireContext());
        if (!saveAction(mTrigger, action)) {
            return false;
        }
        if (InputAction.NONE.equals(action) && !InputAction.NONE.equals(previousAction)) {
            getLastActions().edit().putString(mTrigger.getSetting(), previousAction).apply();
        }
        updateSelection();
        return true;
    }

    private SharedPreferences getLastActions() {
        return requireContext().getSharedPreferences(LAST_ACTIONS, Context.MODE_PRIVATE);
    }

    /**
     * @return the action to use when the trigger is turned on
     */
    private String getLastAction() {
        final String defaultAction = mTrigger.getDefaultAction();
        return getLastActions().getString(mTrigger.getSetting(),
                InputAction.NONE.equals(defaultAction) ? InputAction.TORCH : defaultAction);
    }

    private String getSelectedAction() {
        final String action = mTrigger.getAction(requireContext());
        return InputAction.NONE.equals(action) ? getLastAction() : action;
    }

    private void updateSelection() {
        final boolean enabled =
                !InputAction.NONE.equals(mTrigger.getAction(requireContext()));
        mSwitch.setChecked(enabled);

        final String action = getSelectedAction();
        final String packageName = InputAction.getPackageName(action);
        for (SelectorWithWidgetPreference preference : mActionPreferences) {
            preference.setEnabled(enabled);
            if (InputActionCategory.OPEN_APP.equals(preference.getKey())) {
                preference.setChecked(packageName != null);
                preference.setSummary(packageName == null ? null
                        : InputActionCategory.getTitle(requireContext(), action));
                preference.setExtraWidgetContentDescription(getString(R.string.choose_app));
                preference.setExtraWidgetOnClickListener(
                        packageName == null || !enabled ? null : view -> chooseApp());
            } else {
                preference.setChecked(preference.getKey().equals(action));
            }
        }
    }
}
