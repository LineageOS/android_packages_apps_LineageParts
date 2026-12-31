/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.graphics.drawable.Drawable;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.android.settingslib.Utils;

import com.google.android.setupcompat.template.FooterBarMixin;
import com.google.android.setupcompat.template.FooterButton;
import com.google.android.setupdesign.GlifLayout;

import org.lineageos.lineageparts.R;

public class CustomKeySetupActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.custom_key_setup);

        final GlifLayout layout = requireViewById(R.id.setup_wizard_layout);
        final Drawable icon = getDrawable(R.drawable.ic_settings_buttons).mutate();
        icon.setTintList(Utils.getColorAccent(layout.getContext()));
        layout.setIcon(icon);
        layout.getMixin(FooterBarMixin.class).setPrimaryButton(new FooterButton.Builder(this)
                .setText(R.string.custom_key_setup_next)
                .setListener(view -> finishSetup())
                .setButtonType(FooterButton.ButtonType.NEXT)
                .build());

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.custom_key_settings, new CustomKeySettings())
                    .commit();
        }
    }

    private void finishSetup() {
        setResult(RESULT_OK);
        finish();
    }
}
