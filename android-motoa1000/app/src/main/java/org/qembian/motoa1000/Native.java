package org.qembian.motoa1000;

import android.view.Surface;

/**
 * Safe wrapper delegating to org.qembian.phone.Native (exact JNI signatures
 * exported by qembian's android/native/syborg_android.c).
 */
final class Native {
    static final int SCREEN_WIDTH = 208;
    static final int SCREEN_HEIGHT = 320;

    static final int TOUCH_UP = 0;
    static final int TOUCH_DOWN = 1;
    static final int TOUCH_CANCEL = 2;

    static boolean loaded = org.qembian.phone.Native.loaded;
    static String loadError = org.qembian.phone.Native.loadError;

    static void safeSurfaceCreated(Surface surface, int width, int height) {
        if (!loaded) return;
        try {
            org.qembian.phone.Native.setWindow(surface);
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    static void safeSurfaceDestroyed() {
        if (!loaded) return;
        try {
            org.qembian.phone.Native.setWindow(null);
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    static void safeTouch(int x, int y, int state) {
        if (!loaded) return;
        try {
            org.qembian.phone.Native.touch(0, x, y, state);
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    static void safeKey(String keyName, boolean down) {
        if (!loaded) return;
        try {
            org.qembian.phone.Native.key(keyName, down);
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    static int safeStart(String deviceDir, String[] qemuArgs) {
        if (!loaded) return -1;
        try {
            org.qembian.phone.Native.start(qemuArgs);
            return 0;
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
            return -1;
        }
    }

    static void safeStop() {
        if (!loaded) return;
        try {
            org.qembian.phone.Native.quit();
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = "JNI mismatch: " + e.getMessage();
        }
    }

    private Native() {}
}
