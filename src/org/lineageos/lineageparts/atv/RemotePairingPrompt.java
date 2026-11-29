/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.atv;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;
import android.view.InputDevice;

/**
 * Opens the remote pairing screen when nothing can control the device anymore, e.g. after the
 * only remote was unpaired by accident, so users without adb are not locked out.
 *
 * Checked a few seconds after boot, Bluetooth being turned on or a device being unpaired, once
 * setup is complete: the screen is opened when no paired Bluetooth device is a HID device (remote,
 * keyboard, gamepad) and no external D-pad or keyboard is connected otherwise, e.g. over USB.
 */
class RemotePairingPrompt extends BroadcastReceiver {
    private static final String TAG = RemotePairingPrompt.class.getSimpleName();

    // TV Settings' pairing screen, as used by the setup wizard
    private static final String ACTION_CONNECT_INPUT =
            "com.google.android.intent.action.CONNECT_INPUT";
    private static final String EXTRA_NO_INPUT_MODE = "no_input_mode";

    private static final ParcelUuid HID = ParcelUuid.fromString(
            "00001124-0000-1000-8000-00805f9b34fb");
    private static final ParcelUuid HOGP = ParcelUuid.fromString(
            "00001812-0000-1000-8000-00805f9b34fb");

    // Lets a remote reconnect, and a re-pair replace its old bond, before checking
    private static final long CHECK_DELAY_MS = 5000;
    // Boot and Bluetooth turning on come seconds apart: open the screen once for both
    private static final long MIN_PROMPT_INTERVAL_MS = 30000;

    private final Context mContext;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mCheck = this::check;
    private long mLastPrompt;

    RemotePairingPrompt(Context context) {
        mContext = context;

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BOOT_COMPLETED);
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        filter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        // Exported: the Bluetooth broadcasts come from the Bluetooth app, not the system. They are
        // protected, so only it can send them.
        mContext.registerReceiver(this, filter, null, mHandler, Context.RECEIVER_EXPORTED);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        switch (intent.getAction()) {
            case BluetoothAdapter.ACTION_STATE_CHANGED:
                if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                        != BluetoothAdapter.STATE_ON) {
                    return;
                }
                break;
            case BluetoothDevice.ACTION_BOND_STATE_CHANGED:
                if (intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                        != BluetoothDevice.BOND_NONE) {
                    return;
                }
                break;
        }
        mHandler.removeCallbacks(mCheck);
        mHandler.postDelayed(mCheck, CHECK_DELAY_MS);
    }

    private void check() {
        if (Settings.Secure.getInt(mContext.getContentResolver(),
                Settings.Secure.TV_USER_SETUP_COMPLETE, 0) == 0) {
            // The setup wizard pairs a remote itself
            return;
        }
        BluetoothAdapter adapter = mContext.getSystemService(BluetoothManager.class).getAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            return;
        }
        if (hasPairedHidDevice(adapter) || hasExternalInputDevice()) {
            return;
        }

        long now = SystemClock.elapsedRealtime();
        if (mLastPrompt != 0 && now - mLastPrompt < MIN_PROMPT_INTERVAL_MS) {
            return;
        }

        Log.i(TAG, "No remote or keyboard left, opening the pairing screen");
        Intent intent = new Intent(ACTION_CONNECT_INPUT)
                .putExtra(EXTRA_NO_INPUT_MODE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (intent.resolveActivity(mContext.getPackageManager()) == null) {
            Log.w(TAG, "No pairing screen found");
            return;
        }
        mContext.startActivityAsUser(intent, UserHandle.CURRENT);
        mLastPrompt = now;
    }

    private static boolean hasPairedHidDevice(BluetoothAdapter adapter) {
        for (BluetoothDevice device : adapter.getBondedDevices()) {
            ParcelUuid[] uuids = device.getUuids();
            if (uuids == null) {
                continue;
            }
            for (ParcelUuid uuid : uuids) {
                if (HID.equals(uuid) || HOGP.equals(uuid)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasExternalInputDevice() {
        InputManager im = mContext.getSystemService(InputManager.class);
        for (int id : im.getInputDeviceIds()) {
            InputDevice device = im.getInputDevice(id);
            if (device != null && device.isExternal() && !device.isVirtual()
                    && (device.supportsSource(InputDevice.SOURCE_DPAD)
                    || device.getKeyboardType() == InputDevice.KEYBOARD_TYPE_ALPHABETIC)) {
                return true;
            }
        }
        return false;
    }
}
