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

    static {
        try {
            System.loadLibrary("qemu-motoa1000");
            loaded = true;
        } catch (UnsatisfiedLinkError ignored) {
            loaded = false;
        }
    }

    static native int start(String deviceDir, String[] qemuArgs);
    static native void stop();
    static native void surfaceCreated(Surface surface, int width, int height);
    static native void surfaceDestroyed();
    static native void touch(int x, int y, int state);
    static native void key(String keyName, boolean down);

    private Native() {}
}
