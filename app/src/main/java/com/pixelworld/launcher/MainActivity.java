package com.pixelworld.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity implements LauncherView.Callbacks {

    private LauncherPrefs prefs;
    private SoundEngine sound;
    private LauncherView launcherView;
    private final ExecutorService loader = Executors.newSingleThreadExecutor();

    private List<AppEntry> installedApps = new ArrayList<>();
    private final AppEntry[] pinnedApps = new AppEntry[4];

    private boolean torchOn = false;
    private String torchCameraId = null;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            if (level >= 0 && scale > 0) {
                launcherView.setBattery(Math.round((level * 100f) / scale), charging);
            }
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadInstalledApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = new LauncherPrefs(this);
        sound = new SoundEngine();
        sound.setEnabled(prefs.isSfxEnabled());

        launcherView = new LauncherView(this, prefs, sound, this);
        setContentView(launcherView);

        // Edge-to-edge layout + safe inset reporting for notches & gesture bar
        launcherView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
        launcherView.setOnApplyWindowInsetsListener((v, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
                top = sys.top;
                bottom = sys.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            launcherView.setSafeInsets(top, bottom);
            return insets;
        });

        findTorchCamera();
        loadInstalledApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        }
        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pkgFilter.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(packageReceiver, pkgFilter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(packageReceiver, pkgFilter);
        }
        launcherView.onResumeView();
    }

    @Override
    protected void onPause() {
        super.onPause();
        launcherView.onPauseView();
        try { unregisterReceiver(batteryReceiver); } catch (Throwable ignored) {}
        try { unregisterReceiver(packageReceiver); } catch (Throwable ignored) {}
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        loader.shutdownNow();
        sound.release();
    }

    @Override
    public void onBackPressed() {
        if (launcherView.isInDrawer()) {
            launcherView.closeDrawer();
        }
        // Real launchers do not close when Back is pressed on Home!
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Pressing system Home button while inside Drawer smoothly warps back Home
        if (launcherView.isInDrawer()) {
            launcherView.closeDrawer();
        }
    }

    private void findTorchCamera() {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Boolean hasFlash = cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer lens = cc.get(CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(hasFlash) && lens != null && lens == CameraCharacteristics.LENS_FACING_BACK) {
                    torchCameraId = id;
                    break;
                }
            }
        } catch (Throwable ignored) {}
    }

    private void loadInstalledApps() {
        final String selfPkg = getPackageName();
        loader.execute(() -> {
            PackageManager pm = getPackageManager();
            Intent query = new Intent(Intent.ACTION_MAIN);
            query.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(query, 0);

            List<AppEntry> list = new ArrayList<>();
            for (ResolveInfo ri : resolved) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (selfPkg.equals(pkg)) continue;
                String label = String.valueOf(ri.loadLabel(pm));
                list.add(new AppEntry(label, pkg, ri.activityInfo.name, ri.loadIcon(pm)));
            }
            Collections.sort(list, Comparator.comparing(a -> a.label.toUpperCase(Locale.US)));

            AppEntry[] pinned = resolvePinnedDefaults(list);
            runOnUiThread(() -> {
                installedApps = list;
                System.arraycopy(pinned, 0, pinnedApps, 0, 4);
                launcherView.setApps(installedApps, pinnedApps);
            });
        });
    }

    private AppEntry[] resolvePinnedDefaults(List<AppEntry> list) {
        AppEntry[] slots = new AppEntry[4];
        String[] hints = { "dialer", "messag", "camera", "chrom" };
        String[] altHints = { "phone", "sms", "cam", "browser" };

        for (int i = 0; i < 4; i++) {
            String saved = prefs.getDockSlot(i);
            if (saved != null) {
                for (AppEntry a : list) {
                    if (a.key.equals(saved)) { slots[i] = a; break; }
                }
            }
            if (slots[i] == null) {
                for (AppEntry a : list) {
                    String lp = a.packageName.toLowerCase(Locale.US);
                    if (lp.contains(hints[i]) || lp.contains(altHints[i])) {
                        slots[i] = a;
                        break;
                    }
                }
            }
            if (slots[i] == null && i < list.size()) {
                slots[i] = list.get(i);
            }
        }
        return slots;
    }

    @Override
    public void onLaunchApp(AppEntry app) {
        try {
            Intent launch = new Intent(Intent.ACTION_MAIN);
            launch.addCategory(Intent.CATEGORY_LAUNCHER);
            launch.setComponent(app.toComponentName());
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(launch);
        } catch (Throwable t) {
            Toast.makeText(this, "Cannot open " + app.label, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onAppLongPress(AppEntry app) {
        String[] items = new String[] {
                "Launch " + app.label,
                "Pin to Dock Slot 1",
                "Pin to Dock Slot 2",
                "Pin to Dock Slot 3",
                "Pin to Dock Slot 4",
                "App Info"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(app.label)
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        sound.playLaunch();
                        onLaunchApp(app);
                    } else if (which >= 1 && which <= 4) {
                        onPinAppToSlot(app, which - 1);
                        sound.playCoin();
                    } else if (which == 5) {
                        try {
                            Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                            info.setData(Uri.parse("package:" + app.packageName));
                            info.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(info);
                        } catch (Throwable ignored) {}
                    }
                })
                .show();
    }

    @Override
    public void onRequestSearch() {
        final EditText input = new EditText(this);
        input.setHint("Type app name...");
        input.setSingleLine(true);
        input.setText(launcherView.getSearchQuery());
        input.setSelection(input.getText().length());
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                launcherView.setSearchQuery(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("SEARCH BONUS STAGE")
                .setView(input)
                .setPositiveButton("OK", (d, w) -> launcherView.setSearchQuery(input.getText().toString()))
                .setNegativeButton("CLEAR", (d, w) -> launcherView.setSearchQuery(""))
                .show();
    }

    @Override
    public void onToggleTorch() {
        if (torchCameraId == null) {
            Toast.makeText(this, "No flashlight found", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm != null) {
                torchOn = !torchOn;
                cm.setTorchMode(torchCameraId, torchOn);
                launcherView.setTorchOn(torchOn);
            }
        } catch (Throwable t) {
            Toast.makeText(this, "Flashlight unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onCycleWorld() {
        int next = (prefs.getWorldIdx() + 1) % WorldTheme.WORLDS.length;
        prefs.setWorldIdx(next);
        sound.playThemeSwitch();
        launcherView.setWorldIdx(next);
        Toast.makeText(this, "World " + WorldTheme.get(next).code + " - " + WorldTheme.get(next).name, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onToggleSfx() {
        boolean next = !prefs.isSfxEnabled();
        prefs.setSfxEnabled(next);
        sound.setEnabled(next);
        if (next) sound.playCoin();
        Toast.makeText(this, "8-bit SFX: " + (next ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onOpenSettings() {
        String[] options = new String[] {
                "World Theme (Current: " + WorldTheme.get(prefs.getWorldIdx()).name + ")",
                "8-Bit Pixel Icons: " + (prefs.isPixelIcons() ? "ON" : "OFF"),
                "Sound Effects: " + (prefs.isSfxEnabled() ? "ON" : "OFF"),
                "Set as Default Home App",
                "Reset Score & Coins"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("PIXEL WORLD CONFIG")
                .setItems(options, (d, which) -> {
                    switch (which) {
                        case 0: showWorldPicker(); break;
                        case 1:
                            boolean pix = !prefs.isPixelIcons();
                            prefs.setPixelIcons(pix);
                            launcherView.setPixelIcons(pix);
                            sound.playClick();
                            break;
                        case 2: onToggleSfx(); break;
                        case 3:
                            try {
                                startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
                            } catch (Throwable t) {
                                Toast.makeText(this, "Open Android Settings > Default Apps > Home App", Toast.LENGTH_LONG).show();
                            }
                            break;
                        case 4:
                            prefs.resetStats();
                            launcherView.resetStats();
                            Toast.makeText(this, "Score & Coins reset!", Toast.LENGTH_SHORT).show();
                            break;
                    }
                })
                .show();
    }

    private void showWorldPicker() {
        String[] names = new String[WorldTheme.WORLDS.length];
        for (int i = 0; i < WorldTheme.WORLDS.length; i++) {
            names[i] = WorldTheme.WORLDS[i].code + "  " + WorldTheme.WORLDS[i].name;
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("SELECT WORLD")
                .setItems(names, (d, which) -> {
                    prefs.setWorldIdx(which);
                    sound.playThemeSwitch();
                    launcherView.setWorldIdx(which);
                })
                .show();
    }

    @Override
    public void onStatsChanged(int score, int coins, int oneUps) {
        prefs.setScore(score);
        prefs.setCoins(coins);
        prefs.setOneUps(oneUps);
    }

    @Override
    public void onPinAppToSlot(AppEntry app, int slot) {
        prefs.setDockSlot(slot, app.key);
        pinnedApps[slot] = app;
        launcherView.setPinnedSlot(slot, app);
        Toast.makeText(this, "Pinned " + app.label + " to Slot " + (slot + 1), Toast.LENGTH_SHORT).show();
    }
}
