/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.lineageparts.camera.motor

import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ServiceSpecificException
import android.os.UserHandle
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import lineageos.app.LineageContextConstants
import lineageos.camera.motor.CameraMotorInterface
import lineageos.camera.motor.ICameraMotorCallback
import lineageos.camera.motor.MotorError
import org.lineageos.lineageparts.R

class CameraMotorService : Service() {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val cameraMotorInterface by lazy {
        CameraMotorInterface.getInstance(this)
    }

    private lateinit var windowContext: Context
    private var calibrationExecutor: ExecutorService? = null

    private var callbackRegistered = false
    private var destroyed = false
    private var isCalibrating = false

    private var activeDialog: AlertDialog? = null
    private var activeToast: Toast? = null

    private sealed interface CalibrationResult {
        object Success : CalibrationResult
        object Failed : CalibrationResult
        object IllegalState : CalibrationResult
        object Unsupported : CalibrationResult
    }

    private val cameraMotorCallback = object : ICameraMotorCallback.Stub() {
        override fun onError(error: Byte) {
            mainHandler.post { handleError(error) }
        }

        override fun onCalibrationNeeded() {
            mainHandler.post { handleCalibrationNeeded() }
        }
    }

    override fun onCreate() {
        super.onCreate()

        if (!packageManager.hasSystemFeature(LineageContextConstants.Features.CAMERA_MOTOR)) {
            Log.w(TAG, "Camera motor feature is not supported, stopping service")
            stopSelf()
            return
        }

        if (!cameraMotorInterface.checkService()) {
            Log.w(TAG, "CameraMotorInterfaceService is not available, stopping service")
            stopSelf()
            return
        }

        val display = getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
        windowContext = display?.let { display ->
            createWindowContext(
                display,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                null,
            )
        } ?: this

        cameraMotorInterface.registerCallback(cameraMotorCallback)
        callbackRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return if (callbackRegistered) START_STICKY else START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        destroyed = true

        if (callbackRegistered) {
            cameraMotorInterface.unregisterCallback(cameraMotorCallback)
            callbackRegistered = false
        }

        mainHandler.removeCallbacksAndMessages(null)
        dismissActiveDialog()
        activeToast?.cancel()
        activeToast = null

        calibrationExecutor?.shutdownNow()
        calibrationExecutor = null

        super.onDestroy()
    }

    private fun handleError(error: Byte) {
        if (destroyed) {
            return
        }

        if (error == MotorError.TOO_FREQUENT) {
            showToast(R.string.camera_motor_too_frequent)
            return
        }

        if (isCalibrating) {
            Log.d(TAG, "Ignoring motor error $error while calibration is in progress")
            return
        }

        when (error) {
            MotorError.POPUP_FAILED -> showErrorDialog(
                R.string.camera_motor_popup_failed_title,
                R.string.camera_motor_popup_failed_message,
                allowRetry = true,
            )

            MotorError.RETRACT_FAILED -> showErrorDialog(
                R.string.camera_motor_retract_failed_title,
                R.string.camera_motor_retract_failed_message,
                allowRetry = true,
            )

            MotorError.FALL_RETRACTED -> showRetractedDialog(
                R.string.camera_motor_fall_retracted_title,
                R.string.camera_motor_fall_retracted_message,
            )

            MotorError.FORCED_RETRACTED -> showRetractedDialog(
                R.string.camera_motor_forced_retraction_title,
                R.string.camera_motor_forced_retraction_message,
            )

            MotorError.CALIBRATION_FAILED -> showCalibrationFailedDialog()

            else -> showErrorDialog(
                R.string.camera_motor_error_title,
                R.string.camera_motor_error_unknown_message,
                allowRetry = false,
            )
        }
    }

    private fun handleCalibrationNeeded() {
        if (destroyed || isCalibrating) {
            return
        }

        showCalibrationNeededDialog()
    }

    private fun showErrorDialog(
        @StringRes titleRes: Int,
        @StringRes messageRes: Int,
        allowRetry: Boolean,
    ) {
        val builder = AlertDialog.Builder(createDialogContext())
            .setTitle(titleRes)
            .setMessage(messageRes)

        if (allowRetry) {
            builder
                .setPositiveButton(R.string.camera_motor_retry) { _, _ ->
                    cameraMotorInterface.retry()
                }
                .setNegativeButton(android.R.string.cancel, null)
        } else {
            builder.setPositiveButton(android.R.string.ok, null)
        }

        showDialog(builder.create())
    }

    private fun showRetractedDialog(
        @StringRes titleRes: Int,
        @StringRes messageRes: Int,
    ) {
        val dialog = AlertDialog.Builder(createDialogContext())
            .setTitle(titleRes)
            .setMessage(messageRes)
            .setPositiveButton(R.string.camera_motor_open_camera) { _, _ ->
                cameraMotorInterface.retry()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        showDialog(dialog)
    }

    private fun showCalibrationNeededDialog() {
        val dialog = AlertDialog.Builder(createDialogContext())
            .setTitle(R.string.camera_motor_calibration_needed_title)
            .setMessage(R.string.camera_motor_calibration_needed_message)
            .setPositiveButton(R.string.camera_motor_calibrate) { _, _ ->
                startCalibration()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        showDialog(dialog)
    }

    private fun showCalibratingDialog() {
        val dialogContext = createDialogContext()
        val view = LayoutInflater.from(dialogContext)
            .inflate(R.layout.camera_motor_calibrating_dialog, null)

        val dialog = AlertDialog.Builder(dialogContext)
            .setTitle(R.string.camera_motor_calibrating_title)
            .setView(view)
            .setCancelable(false)
            .create()

        showDialog(dialog)
    }

    private fun showCalibrationFailedDialog() {
        val dialog = AlertDialog.Builder(createDialogContext())
            .setTitle(R.string.camera_motor_calibration_failed_title)
            .setMessage(R.string.camera_motor_calibration_failed_message)
            .setPositiveButton(R.string.camera_motor_retry) { _, _ ->
                startCalibration()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        showDialog(dialog)
    }

    private fun showCalibrationIllegalStateDialog() {
        val dialog = AlertDialog.Builder(createDialogContext())
            .setTitle(R.string.camera_motor_calibration_failed_title)
            .setMessage(R.string.camera_motor_calibration_illegal_state_message)
            .setPositiveButton(R.string.camera_motor_retry) { _, _ ->
                startCalibration()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        showDialog(dialog)
    }

    private fun startCalibration() {
        if (destroyed || isCalibrating) {
            return
        }

        isCalibrating = true
        showCalibratingDialog()

        val executor = calibrationExecutor ?: Executors.newSingleThreadExecutor().also {
            calibrationExecutor = it
        }
        executor.execute {
            val result = try {
                cameraMotorInterface.calibrate()
                CalibrationResult.Success
            } catch (e: ServiceSpecificException) {
                Log.e(TAG, "Camera motor calibration failed with error ${e.errorCode}", e)
                CalibrationResult.Failed
            } catch (e: IllegalStateException) {
                Log.e(TAG, "Camera motor cannot be calibrated in current state", e)
                CalibrationResult.IllegalState
            } catch (e: UnsupportedOperationException) {
                Log.w(TAG, "Camera motor does not support calibration", e)
                CalibrationResult.Unsupported
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during camera motor calibration", e)
                CalibrationResult.Failed
            }

            mainHandler.post { handleCalibrationResult(result) }
        }
    }

    private fun handleCalibrationResult(result: CalibrationResult) {
        isCalibrating = false
        dismissActiveDialog()

        if (destroyed) {
            return
        }

        when (result) {
            is CalibrationResult.Success -> showToast(R.string.camera_motor_calibration_success)
            is CalibrationResult.Failed -> showCalibrationFailedDialog()
            is CalibrationResult.IllegalState -> showCalibrationIllegalStateDialog()
            is CalibrationResult.Unsupported ->
                showToast(R.string.camera_motor_calibration_unsupported)
        }
    }

    private fun createDialogContext(): Context {
        val themeResId = applicationInfo.theme.takeIf { it != 0 }
            ?: androidx.appcompat.R.style.Theme_AppCompat_DayNight
        return ContextThemeWrapper(windowContext, themeResId)
    }

    private fun showDialog(dialog: AlertDialog) {
        if (destroyed) {
            return
        }

        dismissActiveDialog()

        dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        dialog.setOnDismissListener {
            if (activeDialog === dialog) {
                activeDialog = null
            }
        }

        activeDialog = dialog
        try {
            dialog.show()
        } catch (e: WindowManager.BadTokenException) {
            Log.e(TAG, "Failed to show camera motor dialog", e)
            if (activeDialog === dialog) {
                activeDialog = null
            }
        }
    }

    private fun dismissActiveDialog() {
        activeDialog?.let { dialog ->
            if (dialog.isShowing) {
                dialog.dismiss()
            }
        }
        activeDialog = null
    }

    private fun showToast(@StringRes messageRes: Int) {
        if (destroyed) {
            return
        }

        activeToast?.cancel()
        activeToast = Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).also {
            it.show()
        }
    }

    companion object {
        private const val TAG = "CameraMotorService"

        @JvmStatic
        fun startIfSupported(context: Context) {
            if (!context.packageManager.hasSystemFeature(
                    LineageContextConstants.Features.CAMERA_MOTOR
                )
            ) {
                return
            }

            if (!CameraMotorInterface.getInstance(context).checkService()) {
                Log.w(TAG, "CameraMotorInterfaceService is not available, not starting service")
                return
            }

            context.startServiceAsUser(
                Intent(context, CameraMotorService::class.java),
                UserHandle.SYSTEM,
            )
        }
    }
}
