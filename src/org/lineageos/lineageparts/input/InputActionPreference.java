/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.content.Context;
import android.util.AttributeSet;

import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;

import org.lineageos.internal.input.InputTrigger;

/**
 * Shows the action of an {@link InputTrigger} and opens the page to change it.
 */
public class InputActionPreference extends Preference {

    private InputTrigger mTrigger;

    public InputActionPreference(Context context) {
        super(context);
    }

    public InputActionPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setTrigger(InputTrigger trigger, Class<? extends InputActionSettings> settings) {
        mTrigger = trigger;
        if (getKey() == null) {
            setKey(trigger.getSetting());
        }
        setPersistent(false);
        setFragment(settings.getName());
        getExtras().putString(InputActionSettings.ARG_SETTING, trigger.getSetting());
        refresh();
    }

    protected void refresh() {
        setSummary(InputActionCategory.getTitle(getContext(), getAction()));
    }

    protected String getAction() {
        return mTrigger.getAction(getContext());
    }

    /**
     * Shows the current actions after they could have been changed on their pages.
     */
    public static void refreshAll(PreferenceGroup group) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            final Preference preference = group.getPreference(i);
            if (preference instanceof PreferenceGroup) {
                refreshAll((PreferenceGroup) preference);
            } else if (preference instanceof InputActionPreference) {
                ((InputActionPreference) preference).refresh();
            }
        }
    }
}
