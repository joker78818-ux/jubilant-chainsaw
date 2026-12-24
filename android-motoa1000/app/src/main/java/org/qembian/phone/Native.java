package org.qembian.phone;

import android.view.Surface;

/**
 * Exact JNI binding matching Florin9doi/qembian's android/native/syborg_android.c
 * (libqemu-syborg.so packaged as libqemu-motoa1000.so).
 */
public final class Native {
    public static boolean loaded = false;
    public static String loadError = null;

    static {
        try {
            System.loadLibrary("qemu-motoa1000");
            loaded = true;
        } catch (UnsatisfiedLinkError e) {
            loaded = false;
            loadError = e.getMessage();
        }
    }

    public static native void start(String[] args);
    public static native void touch(int id, int x, int y, int state);
    public static native void key(String qcode, boolean down);
    public static native void quit();
    public static native void setWindow(Surface surface);

    private Native() {}
}
