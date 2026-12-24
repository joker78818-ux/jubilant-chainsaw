package org.qembian.motoa1000;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ToggleButton;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Motorola A1000 (UIQ 2.1, Symbian 7.0 EKA1, OMAP1510) Android frontend for qembian.
 *
 * Screen: 208x320 TFT touchscreen (mapped as resistive pen input).
 * Hardware buttons match eka1/tools/ngage_phone.py A1000_BUTTONS / moto_paragon.c PAR_A1000_KEYS.
 */
public class MainActivity extends Activity {

    private static final String DEVICE_ID = "motoa1000";
    private static final int REQ_PICK_SHX = 1001;

    private static final String[][][] A1000_BUTTON_ROWS = new String[][][]{
        { {"Game A", "f1"}, {"Speakerphone", "f5"}, {"Game B", "f2"} },
        { {"Vol +", "pgup"}, {"Vol \u2212", "pgdn"}, {"Camera", "f6"} },
        { {"Send", "f3"}, {"\u25b2", "up"}, {"End", "f4"} },
        { {"\u25c0", "left"}, {"Select", "ret"}, {"\u25b6", "right"} },
        { {"Triangle (3)", "f7"}, {"\u25bc", "down"}, {"Power", "f12"} },
    };

    private SurfaceView screenView;
    private TextView statusView;
    private Button loadShxButton;
    private Thread qemuThread;
    private volatile boolean started = false;
    private volatile boolean buildingFirmware = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#111317"));
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(16, 24, 16, 24);

        statusView = new TextView(this);
        statusView.setTextColor(Color.parseColor("#A7B0BE"));
        statusView.setTextSize(12f);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(0, 0, 0, 6);
        root.addView(statusView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        loadShxButton = new Button(this);
        loadShxButton.setText("Load .SHX & Build Firmware");
        loadShxButton.setAllCaps(false);
        loadShxButton.setTextSize(12f);
        loadShxButton.setTypeface(Typeface.DEFAULT_BOLD);
        loadShxButton.setTextColor(Color.WHITE);
        loadShxButton.setBackgroundColor(Color.parseColor("#2E4A7D"));
        loadShxButton.setOnClickListener(v -> openShxPicker());
        LinearLayout.LayoutParams shxLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        shxLp.setMargins(6, 0, 6, 10);
        root.addView(loadShxButton, shxLp);

        // Aspect-locked 208x320 screen container
        screenView = new SurfaceView(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int w = MeasureSpec.getSize(widthMeasureSpec);
                int h = (int) (w * ((float) Native.SCREEN_HEIGHT / Native.SCREEN_WIDTH));
                int maxH = MeasureSpec.getSize(heightMeasureSpec);
                if (maxH > 0 && h > maxH) {
                    h = maxH;
                    w = (int) (h * ((float) Native.SCREEN_WIDTH / Native.SCREEN_HEIGHT));
                }
                setMeasuredDimension(w, h);
            }
        };
        screenView.setOnTouchListener(this::handleScreenTouch);
        screenView.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                updateStatus();
                maybeStartQemu();
                if (started) {
                    Native.safeSurfaceCreated(holder.getSurface(),
                            screenView.getWidth(), screenView.getHeight());
                }
            }

            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
                if (started) {
                    Native.safeSurfaceCreated(holder.getSurface(), width, height);
                }
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                if (started) {
                    Native.safeSurfaceDestroyed();
                }
            }
        });

        LinearLayout.LayoutParams screenLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f);
        screenLp.gravity = Gravity.CENTER;
        root.addView(screenView, screenLp);

        // Hardware button pad
        LinearLayout keypad = new LinearLayout(this);
        keypad.setOrientation(LinearLayout.VERTICAL);
        keypad.setPadding(0, 16, 0, 0);

        for (String[][] row : A1000_BUTTON_ROWS) {
            LinearLayout rowLayout = new LinearLayout(this);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            rowLayout.setGravity(Gravity.CENTER);
            for (String[] spec : row) {
                Button btn = makeKeyButton(spec[0], spec[1]);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
                lp.setMargins(6, 4, 6, 4);
                rowLayout.addView(btn, lp);
            }
            keypad.addView(rowLayout, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        // Slide lock switch (F9, active while held / toggled)
        ToggleButton slideLock = new ToggleButton(this);
        slideLock.setTextOff("Slide lock: OFF (F9)");
        slideLock.setTextOn("Slide lock: ON (F9)");
        slideLock.setText("Slide lock: OFF (F9)");
        slideLock.setTextSize(12f);
        slideLock.setTextColor(Color.WHITE);
        slideLock.setBackgroundColor(Color.parseColor("#2A2F3A"));
        slideLock.setOnCheckedChangeListener((buttonView, isChecked) -> {
            buttonView.setText(isChecked ? "Slide lock: ON (F9)" : "Slide lock: OFF (F9)");
            Native.safeKey("f9", isChecked);
        });
        LinearLayout.LayoutParams lockLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lockLp.setMargins(6, 8, 6, 0);
        keypad.addView(slideLock, lockLp);

        root.addView(keypad, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        updateStatus();
    }

    private Button makeKeyButton(String label, String keyName) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.parseColor("#232833"));
        b.setOnTouchListener((v, event) -> {
            if (!Native.loaded) return false;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                Native.safeKey(keyName, true);
                v.setBackgroundColor(Color.parseColor("#3D4B66"));
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                Native.safeKey(keyName, false);
                v.setBackgroundColor(Color.parseColor("#232833"));
                return true;
            }
            return false;
        });
        return b;
    }

    private boolean handleScreenTouch(View v, MotionEvent event) {
        if (!Native.loaded) return false;
        int w = v.getWidth();
        int h = v.getHeight();
        if (w <= 0 || h <= 0) return false;

        int x = Math.max(0, Math.min(Native.SCREEN_WIDTH - 1,
                Math.round(event.getX() * Native.SCREEN_WIDTH / w)));
        int y = Math.max(0, Math.min(Native.SCREEN_HEIGHT - 1,
                Math.round(event.getY() * Native.SCREEN_HEIGHT / h)));

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                Native.safeTouch(x, y, Native.TOUCH_DOWN);
                return true;
            case MotionEvent.ACTION_UP:
                Native.safeTouch(x, y, Native.TOUCH_UP);
                return true;
            case MotionEvent.ACTION_CANCEL:
                Native.safeTouch(x, y, Native.TOUCH_CANCEL);
                return true;
            default:
                return false;
        }
    }

    private void openShxPicker() {
        if (buildingFirmware) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_PICK_SHX);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_SHX && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                buildFirmwareFromShx(uri);
            }
        }
    }

    private void buildFirmwareFromShx(Uri uri) {
        buildingFirmware = true;
        loadShxButton.setEnabled(false);
        statusView.setText("Opening .SHX file...");

        new Thread(() -> {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) {
                    throw new IOException("Could not open selected .SHX file");
                }
                ShxExtractor.Result result = ShxExtractor.extract(in, getDeviceDir(), msg ->
                        runOnUiThread(() -> statusView.setText(msg)));
                runOnUiThread(() -> {
                    buildingFirmware = false;
                    loadShxButton.setEnabled(true);
                    statusView.setText(String.format(
                            "Built flash.img (%.1f MB from %d records)",
                            result.bytesWritten / (1024.0 * 1024.0), result.records));
                    maybeStartQemu();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    buildingFirmware = false;
                    loadShxButton.setEnabled(true);
                    statusView.setText("SHX build failed: " + e.getMessage());
                });
            }
        }, "shx-builder").start();
    }

    private File getDeviceDir() {
        return new File(getFilesDir(), "devices/" + DEVICE_ID);
    }

    private void updateStatus() {
        File devDir = getDeviceDir();
        File flash = new File(devDir, "flash.img");
        if (!Native.loaded) {
            String msg = Native.loadError != null
                    ? Native.loadError
                    : "libqemu-motoa1000.so not bundled yet";
            statusView.setText(msg);
        } else if (!flash.exists()) {
            statusView.setText("Missing flash.img — run tools/push_bundle.sh");
        } else {
            statusView.setText("Motorola A1000 (motoa1000) — ready");
        }
    }

    private void maybeStartQemu() {
        if (started || !Native.loaded) return;
        File devDir = getDeviceDir();
        File flash = new File(devDir, "flash.img");
        if (!flash.exists()) return;

        started = true;
        String[] args = loadQemuArgs(devDir);
        statusView.setText("Booting Motorola A1000 (Symbian 7.0 / UIQ 2.1)...");

        qemuThread = new Thread(() -> {
            int rc = Native.safeStart(devDir.getAbsolutePath(), args);
            runOnUiThread(() -> statusView.setText(
                    Native.loadError != null ? Native.loadError : "QEMU exited (" + rc + ")"));
        }, "qemu-motoa1000");
        qemuThread.start();
    }

    private String[] loadQemuArgs(File devDir) {
        File argsFile = new File(devDir, "args.txt");
        List<String> args = new ArrayList<>();
        if (argsFile.exists()) {
            try (BufferedReader br = new BufferedReader(new FileReader(argsFile))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                        args.add(trimmed);
                    }
                }
            } catch (IOException ignored) {
            }
        }
        if (args.isEmpty()) {
            args.add("-M");
            args.add("motoa1000");
            args.add("-m");
            args.add("32M");
            args.add("-drive");
            args.add("if=pflash,format=raw,file=" + new File(devDir, "flash.img").getAbsolutePath());
            args.add("-display");
            args.add("none");
        }
        return args.toArray(new String[0]);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (Native.loaded) {
            int code = event.getKeyCode();
            boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
            if (code == KeyEvent.KEYCODE_VOLUME_UP) {
                Native.safeKey("pgup", down);
                return true;
            }
            if (code == KeyEvent.KEYCODE_VOLUME_DOWN) {
                Native.safeKey("pgdn", down);
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onDestroy() {
        if (started) {
            Native.safeStop();
        }
        super.onDestroy();
    }
}
