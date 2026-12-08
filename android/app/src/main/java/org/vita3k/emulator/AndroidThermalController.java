package org.vita3k.emulator;

import android.content.Context;
import android.os.Build;
import android.os.PowerManager;

/**
 * Applies a conservative display frame-pacing target while a Vita game is active.
 *
 * Thermal status is supplied by Android's public PowerManager API. The refresh-rate
 * request is a hint to the display compositor; frame pacing itself relies on the
 * renderer's synchronized presentation path.
 */
final class AndroidThermalController {
    private static final float NORMAL_REFRESH_RATE = 60.0f;
    private static final float MODERATE_REFRESH_RATE = 45.0f;
    private static final float SEVERE_REFRESH_RATE = 30.0f;

    private PowerManager powerManager;
    private EmuSurface surface;
    private boolean listenerRegistered;
    private int lastThermalStatus = -1;
    private float lastRequestedRefreshRate = -1.0f;

    private final PowerManager.OnThermalStatusChangedListener thermalListener =
            this::applyThermalStatus;

    void setSurface(EmuSurface surface) {
        this.surface = surface;
        // A recreated Surface has no inherited frame-rate hint.
        lastRequestedRefreshRate = -1.0f;
        if (lastThermalStatus >= 0) {
            applyRefreshRate(targetRefreshRate(lastThermalStatus));
        }
    }

    void onResume(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (powerManager != null) {
                if (!listenerRegistered) {
                    powerManager.addThermalStatusListener(
                            context.getMainExecutor(),
                            thermalListener
                    );
                    listenerRegistered = true;
                }
                applyThermalStatus(powerManager.getCurrentThermalStatus());
                return;
            }
        }

        // Older Android releases have no public thermal status callback.
        applyRefreshRate(NORMAL_REFRESH_RATE);
    }

    void onPause() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && powerManager != null
                && listenerRegistered) {
            powerManager.removeThermalStatusListener(thermalListener);
        }
        listenerRegistered = false;

        if (surface != null) {
            surface.setPreferredRefreshRate(0.0f);
        }
        lastRequestedRefreshRate = 0.0f;
    }

    void release() {
        onPause();
        surface = null;
        powerManager = null;
    }

    private void applyThermalStatus(int status) {
        lastThermalStatus = status;
        applyRefreshRate(targetRefreshRate(status));
        AndroidDiagnostics.record(
                "THERMAL_GUARD status=" + status
                        + " preferred_display_hz=" + targetRefreshRate(status)
        );
    }

    private float targetRefreshRate(int status) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && status >= PowerManager.THERMAL_STATUS_SEVERE) {
            return SEVERE_REFRESH_RATE;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && status >= PowerManager.THERMAL_STATUS_MODERATE) {
            return MODERATE_REFRESH_RATE;
        }
        return NORMAL_REFRESH_RATE;
    }

    private void applyRefreshRate(float refreshRate) {
        if (lastRequestedRefreshRate == refreshRate) {
            return;
        }
        lastRequestedRefreshRate = refreshRate;
        if (surface != null) {
            surface.setPreferredRefreshRate(refreshRate);
        }
    }
}
