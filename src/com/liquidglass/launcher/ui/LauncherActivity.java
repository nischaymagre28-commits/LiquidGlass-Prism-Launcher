package com.liquidglass.launcher.ui;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.liquidglass.launcher.core.AppInfo;
import com.liquidglass.launcher.core.AppRepository;
import com.liquidglass.launcher.core.Prefs;
import com.liquidglass.launcher.core.WallpaperEngine;
import com.liquidglass.launcher.glass.GlassRenderer;
import com.liquidglass.launcher.glass.PrismaticClockRenderer;
import com.liquidglass.launcher.service.LiquidNotificationService;
import com.liquidglass.launcher.service.NotificationItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Main HOME Launcher Activity tying together:
 * - LauncherCanvasView (Widgets / Hero Depth Clock / Animated Glass App Grid / Dock / Ripples)
 * - DepthLockscreenView (Behind-subject prismatic lockscreen + PIN + Swipe-to-Unlock)
 * - NotificationCenterView (Swipe-down frosted Liquid Glass Notification Center & Quick Controls)
 * - SearchAndDrawerView (Spotlight Search + Categorized App Drawer)
 * - Gyroscope 3D Parallax Sensor + Torch + Package Change Listener + RoleManager Default Home Prompt
 */
public final class LauncherActivity extends Activity implements
        SensorEventListener,
        SharedPreferences.OnSharedPreferenceChangeListener,
        LiquidNotificationService.Listener {

    private Prefs prefs;
    private WallpaperEngine wallpaper;
    private GlassRenderer glass;
    private PrismaticClockRenderer clock;

    private LauncherCanvasView homeView;
    private DepthLockscreenView lockView;
    private NotificationCenterView notifCenterView;
    private SearchAndDrawerView searchDrawerView;

    private SensorManager sensorManager;
    private Sensor rotSensor;
    private float smoothPx = 0f, smoothPy = 0f, smoothTilt = 0f;
    private boolean torchOn = false;

    private final List<AppInfo> allApps = new ArrayList<>();
    private final List<AppInfo> dockApps = new ArrayList<>();
    private final List<AppInfo> gridApps = new ArrayList<>();

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupEdgeToEdge();

        prefs = Prefs.get(this);
        wallpaper = new WallpaperEngine(this);
        glass = new GlassRenderer();
        clock = new PrismaticClockRenderer();

        FrameLayout root = new FrameLayout(this);

        // 1. Main Hardware-Accelerated Liquid Glass Home Canvas
        homeView = new LauncherCanvasView(this, prefs, wallpaper, glass, clock, new LauncherCanvasView.Callbacks() {
            @Override public void onLaunchApp(AppInfo app, float ox, float oy) { launchApp(app); }
            @Override public void onAppLongPress(AppInfo app) { showAppContextMenu(app); }
            @Override public void onHomeLongPress() { showHomeMenu(); }
            @Override public void onOpenSearch() { searchDrawerView.open(true); }
            @Override public void onOpenWidgetPicker() {
                GlassSheetDialog.showWidgetPicker(LauncherActivity.this, () -> homeView.invalidate());
            }
            @Override public void onOpenNoteEditor() {
                GlassSheetDialog.showNoteEditor(LauncherActivity.this, prefs.customNoteText(), text -> {
                    prefs.setCustomNoteText(text.isEmpty() ? "Tap to edit your liquid glass note..." : text);
                    homeView.invalidate();
                });
            }
            @Override public void onOpenCalendarApp() { openCalendar(); }
            @Override public void onOpenClockApp() { openClock(); }
            @Override public void onOpenMediaBanner(NotificationItem item) {
                if (item != null && item.contentIntent != null) {
                    try { item.contentIntent.send(); return; } catch (Throwable ignored) {}
                }
                if (!LiquidNotificationService.isPermissionGranted(LauncherActivity.this)) {
                    LiquidNotificationService.openAccessSettings(LauncherActivity.this);
                } else {
                    openNotifCenter();
                }
            }
            @Override public void onToggleTorch() { toggleTorch(); }
            @Override public void onOpenWifi() { openSystemIntent(Settings.ACTION_WIFI_SETTINGS); }
            @Override public void onOpenBluetooth() { openSystemIntent(Settings.ACTION_BLUETOOTH_SETTINGS); }
            @Override public void onShowLockscreen() { showLockscreen(); }
            @Override public void onGestureAction(int act) { performGesture(act); }
            @Override public boolean isTorchOn() { return torchOn; }
        });
        root.addView(homeView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // 2. Swipe-down Liquid Glass Notification Center
        notifCenterView = new NotificationCenterView(this, new NotificationCenterView.Callbacks() {
            @Override public void onClose() { notifCenterView.setVisibility(View.GONE); }
            @Override public void onToggleTorch() { toggleTorch(); }
            @Override public void onOpenSettings() {
                notifCenterView.setVisibility(View.GONE);
                openSettings();
            }
            @Override public void onShowLockscreen() {
                notifCenterView.setVisibility(View.GONE);
                showLockscreen();
            }
            @Override public void onOpenWifi() { openSystemIntent(Settings.ACTION_WIFI_SETTINGS); }
            @Override public void onOpenBluetooth() { openSystemIntent(Settings.ACTION_BLUETOOTH_SETTINGS); }
        });
        notifCenterView.setVisibility(View.GONE);
        root.addView(notifCenterView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // 3. Spotlight Search & Categorized App Drawer
        searchDrawerView = new SearchAndDrawerView(this, new SearchAndDrawerView.Callbacks() {
            @Override public void onClose() { searchDrawerView.setVisibility(View.GONE); }
            @Override public void onLaunchApp(AppInfo app) { launchApp(app); }
            @Override public void onAppLongPress(AppInfo app) { showAppContextMenu(app); }
        });
        searchDrawerView.setVisibility(View.GONE);
        root.addView(searchDrawerView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // 4. Interactive Depth Lockscreen Overlay
        lockView = new DepthLockscreenView(this, wallpaper, prefs, glass, clock, new DepthLockscreenView.Callbacks() {
            @Override public void onUnlock() { lockView.setVisibility(View.GONE); }
            @Override public void onToggleTorch() { toggleTorch(); }
            @Override public void onOpenCamera() { openCamera(); }
            @Override public boolean isTorchOn() { return torchOn; }
        });
        lockView.setVisibility(View.GONE);
        root.addView(lockView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Apply safe system bar insets dynamically
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
                homeView.setInsets(sys.top, sys.bottom);
            } else {
                homeView.setInsets(insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });

        setContentView(root);

        // Setup gyroscope / accelerometer for real-time 3D Depth Parallax & chromatic tilt!
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            rotSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
            if (rotSensor == null) rotSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }

        // Listen for package installs/uninstalls
        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(pkgReceiver, pf, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(pkgReceiver, pf);
        }

        prefs.registerListener(this);
        LiquidNotificationService.addListener(this);
        reloadApps();
    }

    private void setupEdgeToEdge() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            w.setDecorFitsSystemWindows(false);
        }
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    protected void onResume() {
        super.onResume();
        homeView.setActive(true);
        homeView.invalidate();
        if (sensorManager != null && rotSensor != null && prefs.depthParallaxStrength() > 0.02f) {
            sensorManager.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        homeView.setActive(false);
        if (sensorManager != null) sensorManager.unregisterListener(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        prefs.unregisterListener(this);
        LiquidNotificationService.removeListener(this);
        try { unregisterReceiver(pkgReceiver); } catch (Throwable ignored) {}
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (searchDrawerView.getVisibility() == View.VISIBLE) searchDrawerView.setVisibility(View.GONE);
        if (notifCenterView.getVisibility() == View.VISIBLE) notifCenterView.setVisibility(View.GONE);
        homeView.goToHome();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (lockView.getVisibility() == View.VISIBLE) return; // Don't bypass lockscreen with Back
        if (searchDrawerView.getVisibility() == View.VISIBLE) {
            searchDrawerView.setVisibility(View.GONE);
            return;
        }
        if (notifCenterView.getVisibility() == View.VISIBLE) {
            notifCenterView.setVisibility(View.GONE);
            return;
        }
        homeView.goToHome();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (key != null && (key.startsWith("wallpaper_") || key.startsWith("depth_")
                || key.equals("use_custom_wallpaper") || key.equals("use_system_wallpaper")
                || key.equals("widgets_backdrop_blur"))) {
            wallpaper.forceReload();
        }
        if ("dock_packages".equals(key) || "dock_slot_count".equals(key) || "hidden_packages".equals(key)) {
            reloadApps();
        }
        homeView.invalidate();
    }

    @Override
    public void onNotificationsChanged(List<NotificationItem> items, Map<String, Integer> badges, NotificationItem latestBanner) {
        homeView.setBadges(badges);
        if (latestBanner != null) homeView.showBanner(latestBanner);
        if (notifCenterView.getVisibility() == View.VISIBLE) notifCenterView.refresh();
        if (lockView.getVisibility() == View.VISIBLE) lockView.invalidate();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float strength = prefs.depthParallaxStrength();
        if (strength <= 0.01f) {
            homeView.setParallax(0f, 0f, 0f);
            lockView.setParallax(0f, 0f, 0f);
            return;
        }
        float rawX = 0f, rawY = 0f;
        if (event.sensor.getType() == Sensor.TYPE_GAME_ROTATION_VECTOR) {
            rawX = event.values[1] * 2.2f;
            rawY = event.values[0] * 1.8f;
        } else {
            rawX = -event.values[0] / 9.8f;
            rawY = (event.values[1] - 4.5f) / 9.8f;
        }
        rawX = Math.max(-1f, Math.min(1f, rawX));
        rawY = Math.max(-1f, Math.min(1f, rawY));

        float maxPx = Math.max(12f, wallpaper.getPadX() * 0.85f) * strength;
        float maxPy = Math.max(12f, wallpaper.getPadY() * 0.85f) * strength;
        smoothPx += (rawX * maxPx - smoothPx) * 0.14f;
        smoothPy += (rawY * maxPy - smoothPy) * 0.14f;
        smoothTilt += (rawX * 48f * strength - smoothTilt) * 0.14f;

        homeView.setParallax(smoothPx, smoothPy, smoothTilt);
        lockView.setParallax(smoothPx, smoothPy, smoothTilt);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void reloadApps() {
        AppRepository.loadAsync(this, (all, dock, grid) -> {
            allApps.clear(); allApps.addAll(all);
            dockApps.clear(); dockApps.addAll(dock);
            gridApps.clear(); gridApps.addAll(grid);
            homeView.setApps(dockApps, gridApps);
            searchDrawerView.setApps(allApps);
        });
    }

    private void launchApp(AppInfo app) {
        try {
            if (app.isInternal) {
                openSettings();
                return;
            }
            prefs.recordLaunch(app.packageName);
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(app.component);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, "Could not launch " + app.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void performGesture(int action) {
        switch (action) {
            case Prefs.GESTURE_APP_DRAWER: searchDrawerView.open(false); break;
            case Prefs.GESTURE_SEARCH: searchDrawerView.open(true); break;
            case Prefs.GESTURE_NOTIF_CENTER: openNotifCenter(); break;
            case Prefs.GESTURE_LOCKSCREEN: showLockscreen(); break;
            case Prefs.GESTURE_SETTINGS: openSettings(); break;
            case Prefs.GESTURE_WIDGETS: homeView.goToWidgets(); break;
            case Prefs.GESTURE_SYSTEM_SHADE: expandSystemShade(); break;
            default: break;
        }
    }

    private void openNotifCenter() {
        if (!prefs.notifCenterEnabled()) {
            expandSystemShade();
            return;
        }
        notifCenterView.refresh();
        notifCenterView.setVisibility(View.VISIBLE);
    }

    private void showLockscreen() {
        if (!prefs.lockscreenEnabled()) return;
        lockView.resetState();
        lockView.setVisibility(View.VISIBLE);
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void showHomeMenu() {
        GlassSheetDialog.showActions(this, "LiquidGlass Studio", new GlassSheetDialog.Action[]{
                new GlassSheetDialog.Action("All Customization Settings", "65+ glass, icon, animation & lag-fix options", true, this::openSettings),
                new GlassSheetDialog.Action("Depth Wallpaper & Cutout", "Presets, gallery photo & brush mask editor", false,
                        () -> startActivity(new Intent(this, MaskEditorActivity.class))),
                new GlassSheetDialog.Action("Customize Widgets", "Toggle Analog Clock, Calendar, Media Pill & more", false,
                        () -> GlassSheetDialog.showWidgetPicker(this, () -> homeView.invalidate())),
                new GlassSheetDialog.Action("Preview Depth Lockscreen", "Test behind-subject clock & swipe unlock", false, this::showLockscreen),
                new GlassSheetDialog.Action("Test Glass Notification", "Preview floating translucent alert banner", false,
                        () -> LiquidNotificationService.postSampleNotification(this)),
                new GlassSheetDialog.Action("Set as Default Launcher", "Use LiquidGlass as your Home Screen", false, this::requestDefaultLauncher)
        });
    }

    private void showAppContextMenu(AppInfo app) {
        boolean inDock = dockApps.contains(app);
        GlassSheetDialog.showActions(this, app.label, new GlassSheetDialog.Action[]{
                new GlassSheetDialog.Action("Open " + app.label, null, true, () -> launchApp(app)),
                new GlassSheetDialog.Action(inDock ? "Remove from Dock" : "Pin to Dock",
                        "Customize bottom Liquid Glass capsule", false, () -> toggleDock(app, inDock)),
                new GlassSheetDialog.Action("App Info", "Storage, permissions & battery", false, () -> {
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.packageName));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try { startActivity(i); } catch (Throwable ignored) {}
                }),
                new GlassSheetDialog.Action("Hide from Home Grid", "Restore anytime in Settings", false, () -> {
                    prefs.setHidden(app.packageName, true);
                    reloadApps();
                }),
                new GlassSheetDialog.Action("Uninstall", "Remove app from device", false, () -> {
                    if (app.isInternal) return;
                    Intent i = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.packageName));
                    try { startActivity(i); } catch (Throwable ignored) {}
                })
        });
    }

    private void toggleDock(AppInfo app, boolean remove) {
        List<String> pkgs = prefs.getDockPackages();
        if (pkgs.isEmpty()) {
            for (AppInfo a : dockApps) pkgs.add(a.packageName);
        }
        if (remove) {
            pkgs.remove(app.packageName);
        } else {
            pkgs.remove(app.packageName);
            pkgs.add(0, app.packageName);
            while (pkgs.size() > prefs.dockSlotCount()) pkgs.remove(pkgs.size() - 1);
        }
        prefs.setDockPackages(pkgs);
        reloadApps();
    }

    private void requestDefaultLauncher() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                RoleManager rm = getSystemService(RoleManager.class);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    if (!rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                        startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 1001);
                        return;
                    }
                    Toast.makeText(this, "LiquidGlass is already your Default Launcher!", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Throwable t) {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        }
    }

    private void toggleTorch() {
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (cm == null) return;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics ch = cm.getCameraCharacteristics(id);
                Boolean hasFlash = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(hasFlash)) {
                    torchOn = !torchOn;
                    cm.setTorchMode(id, torchOn);
                    homeView.invalidate();
                    lockView.invalidate();
                    return;
                }
            }
        } catch (Throwable t) {
            Toast.makeText(this, "Flashlight unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private void openCamera() {
        openSystemIntent("android.media.action.STILL_IMAGE_CAMERA");
    }

    private void openCalendar() {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_APP_CALENDAR);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build());
                startActivity(i);
            } catch (Throwable ignored) {}
        }
    }

    private void openClock() {
        try {
            Intent i = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable ignored) {}
    }

    private void openSystemIntent(String action) {
        try {
            Intent i = new Intent(action);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable ignored) {}
    }

    private void expandSystemShade() {
        try {
            Object sb = getSystemService("statusbar");
            if (sb != null) sb.getClass().getMethod("expandNotificationsPanel").invoke(sb);
        } catch (Throwable ignored) {}
    }
}
