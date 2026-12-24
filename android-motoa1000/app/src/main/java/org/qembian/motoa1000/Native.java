package org.qembian.motoa1000;

import android.view.Surface;

/**
 * JNI bridge to libqemu-motoa1000.so (QEMU OMAP1510 motoa1000 / moto_paragon.c board).
 */
final class Native {
    static final int SCREEN_WIDTH = 208;
    static final int SCREEN_HEIGHT = 320;

    static final int TOUCH_UP = 0;
    static final int TOUCH_DOWN = 1;
    static final int TOUCH_CANCEL = 2;

    static boolean loaded = false;
    static String loadError = null;

    static {
        try {
            System.loadLibrary("qemu-motoa1000");
            loaded = true;
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = e.getMessage();
        }
    }

    static native int start(String deviceDir, String[] qemuArgs);
    static native void stop();
    static native void surfaceCreated(Surface surface, int width, int height);
    static native void surfaceDestroyed();
    static native void touch(int x, int y, int state);
    static native void key(String keyName, boolean down);

    static void safeSurfaceCreated(Surface surface, int width, int height) {
        if (!loaded) return;
        try {
            surfaceCreated(surface, width, height);
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    static void safeSurfaceDestroyed() {
        if (!loaded) return;
        try {
            surfaceDestroyed();
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    static void safeTouch(int x, int y, int state) {
        if (!loaded) return;
        try {
            touch(x, y, state);
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    static void safeKey(String keyName, boolean down) {
        if (!loaded) return;
        try {
            key(keyName, down);
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    static int safeStart(String deviceDir, String[] qemuArgs) {
        if (!loaded) return -1;
        try {
            return start(deviceDir, qemuArgs);
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
            return -1;
        }
    }

    static void safeStop() {
        if (!loaded) return;
        try {
            stop();
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    private Native() {}
}
