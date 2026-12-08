package org.vita3k.emulator;

import android.content.Context;
import android.os.Build;
import android.util.Log;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.View;

import org.libsdl.app.SDLSurface;
import org.vita3k.emulator.overlay.InputOverlay;

public class EmuSurface extends SDLSurface {

    private InputOverlay mOverlay;
    private float preferredRefreshRate = 0.0f;

    public InputOverlay getmOverlay() {
        return mOverlay;
    }

    public EmuSurface(Context context){
        super(context);
        mOverlay = new InputOverlay(context);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        setSurfaceStatus(true);
        super.surfaceCreated(holder);
        applyPreferredRefreshRate();
    }

    /**
     * Requests a display refresh rate for this game surface. Android treats this
     * as a display-mode hint; Vulkan FIFO / OpenGL VSync provide frame pacing.
     * A value of 0 restores the system's default selection.
     */
    public void setPreferredRefreshRate(float refreshRate) {
        preferredRefreshRate = Math.max(0.0f, refreshRate);
        applyPreferredRefreshRate();
    }

    private void applyPreferredRefreshRate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return;
        }

        Surface surface = getHolder() != null ? getHolder().getSurface() : null;
        if (surface == null || !surface.isValid()) {
            return;
        }

        try {
            surface.setFrameRate(
                    preferredRefreshRate,
                    Surface.FRAME_RATE_COMPATIBILITY_DEFAULT
            );
        } catch (IllegalArgumentException error) {
            Log.w("Vita3K", "Could not request display refresh rate", error);
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        setSurfaceStatus(false);
        super.surfaceDestroyed(holder);
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        if(mOverlay.onTouch(v, event)){
            // priority is given to the overlay
            return true;
        }

        return super.onTouch(v, event);
    }

    public native void setSurfaceStatus(boolean surface_present);
}
