/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.input;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.ArraySet;
import android.util.SparseArray;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.ViewConfiguration;

import com.android.internal.os.DeviceKeyHandler;

import org.lineageos.internal.input.CustomKey;
import org.lineageos.internal.input.InputAction;
import org.lineageos.internal.input.InputActionExecutor;

import java.util.Set;

/**
 * Runs the actions of the custom keys.
 *
 * Actions only run once the key is released or held. The system would mix up the events of the key
 * and of the one that an action sends otherwise.
 */
public class CustomKeyHandler implements DeviceKeyHandler {

    private static final int WAKELOCK_MARGIN_MS = 500;

    private static final Set<String> REPEATED_ACTIONS = Set.of(
            InputAction.PAGE_UP,
            InputAction.PAGE_DOWN,
            InputAction.VOLUME_UP,
            InputAction.VOLUME_DOWN);

    private final Context mContext;
    private final PowerManager.WakeLock mWakeLock;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final SparseArray<CustomKey> mKeys = new SparseArray<>();
    private final InputActionExecutor mExecutor;

    // Only used on the input thread
    private final ArraySet<CustomKey> mPressedKeys = new ArraySet<>();

    // Pressed keys that did not run an action yet, only used on the handler thread
    private final ArraySet<CustomKey> mPendingKeys = new ArraySet<>();

    public CustomKeyHandler(Context context) {
        mContext = context;
        mWakeLock = context.getSystemService(PowerManager.class).newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK, "LineageParts:CustomKeyWakeLock");
        mWakeLock.setReferenceCounted(false);
        for (CustomKey key : CustomKey.getAll(context)) {
            mKeys.put(key.getScanCode(), key);
        }
        mExecutor = mKeys.size() > 0 ? new InputActionExecutor(context, mHandler) : null;
    }

    @Override
    public KeyEvent handleKeyEvent(KeyEvent event) {
        final CustomKey key = mKeys.get(event.getScanCode());
        if (key == null) {
            return event;
        }

        if (event.getAction() == KeyEvent.ACTION_UP) {
            // Always handle this if the press was handled, or the action could repeat forever
            if (!mPressedKeys.remove(key)) {
                return event;
            }
            final boolean canceled = event.isCanceled();
            mHandler.post(() -> onKeyUp(key, canceled));
            return null;
        }

        if (event.getRepeatCount() > 0) {
            return mPressedKeys.contains(key) ? null : event;
        }

        if (!isBuiltIn(event.getDevice()) || !hasSetupCompleted()) {
            return event;
        }
        mPressedKeys.add(key);
        // Stay awake until the key is released or held
        final int holdTimeout = ViewConfiguration.getLongPressTimeout();
        mWakeLock.acquire(holdTimeout + WAKELOCK_MARGIN_MS);
        mHandler.post(() -> {
            mPendingKeys.add(key);
            mHandler.postDelayed(() -> onHold(key), key, holdTimeout);
        });
        return null;
    }

    private void onKeyUp(CustomKey key, boolean canceled) {
        mHandler.removeCallbacksAndMessages(key);
        if (mPendingKeys.remove(key) && !canceled) {
            mExecutor.execute(key.getPress().getAction(mContext), false /*haptic*/);
        }
    }

    private void onHold(CustomKey key) {
        mPendingKeys.remove(key);
        final String action = key.getHold().getAction(mContext);
        if (InputAction.SAME_AS_PRESS.equals(action)) {
            holdPressAction(key, key.getPress().getAction(mContext));
        } else {
            mExecutor.execute(action, false /*haptic*/);
        }
    }

    private void holdPressAction(CustomKey key, String action) {
        mExecutor.execute(action, false /*haptic*/);
        if (REPEATED_ACTIONS.contains(action)) {
            mHandler.postDelayed(() -> holdPressAction(key, action), key,
                    ViewConfiguration.getKeyRepeatDelay());
        }
    }

    private static boolean isBuiltIn(InputDevice device) {
        return device != null && !device.isVirtual() && !device.isExternal();
    }

    private boolean hasSetupCompleted() {
        return Settings.Secure.getIntForUser(mContext.getContentResolver(),
                Settings.Secure.USER_SETUP_COMPLETE, 0, UserHandle.USER_CURRENT) != 0;
    }
}
