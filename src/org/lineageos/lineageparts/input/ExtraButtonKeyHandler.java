/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.ArraySet;
import android.util.Log;
import android.util.SparseArray;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.ViewConfiguration;

import com.android.internal.os.DeviceKeyHandler;

import java.util.Set;

public class ExtraButtonKeyHandler implements DeviceKeyHandler {

    private static final String TAG = "ExtraButtonKeyHandler";

    private final Context mContext;
    private final InputManager mInputManager;
    private final PowerManager mPowerManager;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final SparseArray<ExtraButton> mButtons = new SparseArray<>();
    private final Set<ExtraButton> mPendingButtons = new ArraySet<>();

    public ExtraButtonKeyHandler(Context context) {
        mContext = context;
        mInputManager = context.getSystemService(InputManager.class);
        mPowerManager = context.getSystemService(PowerManager.class);
        for (ExtraButton button : ExtraButton.getAll(context)) {
            mButtons.put(button.scanCode, button);
        }
    }

    @Override
    public KeyEvent handleKeyEvent(KeyEvent event) {
        final ExtraButton button = mButtons.get(event.getScanCode());
        if (button == null || !isBuiltIn(event.getDevice()) || !isSetupComplete()) {
            return event;
        }

        if (event.getAction() == KeyEvent.ACTION_UP) {
            final boolean canceled = event.isCanceled();
            mHandler.post(() -> onButtonUp(button, canceled));
        } else if (event.getRepeatCount() == 0 && mPowerManager.isInteractive()) {
            mHandler.post(() -> onButtonDown(button));
        }
        return null;
    }

    private void onButtonDown(ExtraButton button) {
        mPendingButtons.add(button);
        mHandler.postDelayed(() -> onHold(button), button,
                ViewConfiguration.getLongPressTimeout());
    }

    private void onButtonUp(ExtraButton button, boolean canceled) {
        mHandler.removeCallbacksAndMessages(button);
        if (mPendingButtons.remove(button) && !canceled) {
            perform(ExtraButtonActions.get(mContext, button, ExtraButtonPress.PRESS));
        }
    }

    private void onHold(ExtraButton button) {
        mPendingButtons.remove(button);
        final String action = ExtraButtonActions.get(mContext, button, ExtraButtonPress.HOLD);
        perform(ExtraButtonActions.NONE.equals(action)
                ? ExtraButtonActions.get(mContext, button, ExtraButtonPress.PRESS) : action);
    }

    private void perform(String action) {
        final ComponentName app = ExtraButtonActions.getApp(action);
        if (app != null) {
            launchApp(app);
            return;
        }
        final int keyCode = ExtraButtonActions.getKeyCode(action);
        if (keyCode != KeyEvent.KEYCODE_UNKNOWN) {
            final long downTime = SystemClock.uptimeMillis();
            injectKeyEvent(keyCode, KeyEvent.ACTION_DOWN, downTime);
            injectKeyEvent(keyCode, KeyEvent.ACTION_UP, downTime);
        }
    }

    private void launchApp(ComponentName app) {
        final Intent intent = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(app)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            mContext.startActivityAsUser(intent, UserHandle.CURRENT);
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.w(TAG, "Cannot launch " + app, e);
        }
    }

    private void injectKeyEvent(int keyCode, int action, long downTime) {
        final KeyEvent event = new KeyEvent(downTime, SystemClock.uptimeMillis(), action, keyCode,
                0 /* repeat */, 0 /* metaState */, KeyCharacterMap.VIRTUAL_KEYBOARD,
                0 /* scancode */, KeyEvent.FLAG_FROM_SYSTEM, InputDevice.SOURCE_KEYBOARD);
        mInputManager.injectInputEvent(event, InputManager.INJECT_INPUT_EVENT_MODE_ASYNC);
    }

    private static boolean isBuiltIn(InputDevice device) {
        return device != null && !device.isVirtual() && !device.isExternal();
    }

    private boolean isSetupComplete() {
        return Settings.Secure.getIntForUser(mContext.getContentResolver(),
                Settings.Secure.USER_SETUP_COMPLETE, 0, UserHandle.USER_CURRENT) != 0;
    }
}
