package com.liquidglass.launcher.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.liquidglass.launcher.core.Prefs;
import com.liquidglass.launcher.core.WallpaperEngine;
import com.liquidglass.launcher.service.LiquidNotificationService;

import java.util.HashSet;

/**
 * Comprehensive 11-Section Liquid Glass Customization Studio (65+ Settings!)
 * Styled completely in translucent frosted Liquid Glass cards.
 */
public final class SettingsActivity extends Activity {
    private static final int REQ_PICK_PHOTO = 2001;

    private Prefs prefs;
    private WallpaperEngine wp;
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = Prefs.get(this);
        wp = new WallpaperEngine(this);
        buildUi();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_PHOTO && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                boolean ok = wp.saveCustomWallpaperFromUri(uri);
                Toast.makeText(this,
                        ok ? "Custom Depth Wallpaper applied!" : "Could not load photo",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1A2842, 0xFF0F1626, 0xFF0A0F1A});
        root.setBackground(bg);

        // Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(18), dp(42), dp(18), dp(14));

        TextView title = new TextView(this);
        title.setText("LiquidGlass Studio");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topBar.addView(title);

        TextView doneBtn = makePill("Done", true);
        doneBtn.setOnClickListener(v -> finish());
        topBar.addView(doneBtn);
        root.addView(topBar);

        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(4), dp(14), dp(42));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ---- QUICK HERO ACTIONS ----
        LinearLayout quick = makeSectionCard("Quick Setup");
        addActionButton(quick, "Set as Default Launcher", "Make LiquidGlass your Android Home Screen", true, this::requestDefaultHome);
        addActionButton(quick, "Pick Custom Depth Photo", "Use any gallery portrait photo with refraction", false, this::pickPhoto);
        addActionButton(quick, "Open Depth Mask Brush Editor", "Paint which subject overlaps the Depth Clock", false,
                () -> startActivity(new Intent(this, MaskEditorActivity.class)));
        addActionButton(quick, "Test Liquid Glass Notification", "Preview floating glass alert banner right now", false,
                () -> {
                    LiquidNotificationService.postSampleNotification(this);
                    Toast.makeText(this, "Sample notification posted!", Toast.LENGTH_SHORT).show();
                });

        // ---- 1. LIQUID GLASS OPTICS ----
        LinearLayout sGlass = makeSectionCard("1 · Liquid Glass Optics");
        addSlider(sGlass, "Glass Opacity", Math.round(prefs.glassOpacity() * 100), 5, 70, "%",
                v -> prefs.setGlassOpacity(v / 100f));
        addSlider(sGlass, "Frosted Blur Radius", Math.round(prefs.glassBlur()), 4, 48, "px",
                v -> prefs.setGlassBlur(v));
        addSlider(sGlass, "Refraction / Lens Warp", Math.round(prefs.refractionStrength() * 100), 0, 100, "%",
                v -> prefs.setRefractionStrength(v / 100f));
        addSlider(sGlass, "Chromatic Rainbow Rim", Math.round(prefs.chromaticAberration() * 100), 0, 100, "%",
                v -> prefs.setChromaticAberration(v / 100f));
        addSlider(sGlass, "Bevel Thickness", Math.round(prefs.bevelWidth() * 100), 0, 100, "%",
                v -> prefs.setBevelWidth(v / 100f));
        addSlider(sGlass, "Specular Sheen", Math.round(prefs.specularSheen() * 100), 0, 100, "%",
                v -> prefs.setSpecularSheen(v / 100f));
        addSlider(sGlass, "Rim Brightness", Math.round(prefs.rimBrightness() * 100), 10, 100, "%",
                v -> prefs.setRimBrightness(v / 100f));
        addChoice(sGlass, "Glass Tint Color",
                new String[]{"Crystal Clear", "Ice Blue", "Rose Quartz", "Emerald Mist", "Warm Amber", "Smoke Dark"},
                0, idx -> {
                    int[] tints = {
                            Color.argb(40, 235, 245, 255),
                            Color.argb(56, 150, 218, 255),
                            Color.argb(52, 255, 190, 218),
                            Color.argb(52, 162, 245, 206),
                            Color.argb(52, 255, 224, 155),
                            Color.argb(72, 18, 24, 38)
                    };
                    prefs.setGlassTintColor(tints[idx]);
                });
        addToggle(sGlass, "Adaptive Edge Contrast", "Crisp dark rim for bright & dark wallpapers",
                prefs.adaptiveEdgeContrast(), prefs::setAdaptiveEdgeContrast);

        // ---- 2. ANIMATED ICONS & GRID ----
        LinearLayout sIcons = makeSectionCard("2 · Animated Icons & Grid");
        addSlider(sIcons, "Icon Size", prefs.iconSizeDp(), 46, 78, "dp", prefs::setIconSizeDp);
        addChoice(sIcons, "Icon Shape",
                new String[]{"Circle (Photo 2)", "Squircle", "Water Drop", "Rounded Square", "Hexagon"},
                prefs.iconShape(), prefs::setIconShape);
        addChoice(sIcons, "Icon Style",
                new String[]{"Monochrome Glass", "Tinted Glass", "Original in Glass"},
                prefs.iconStyle(), prefs::setIconStyle);
        addSlider(sIcons, "Grid Columns", prefs.gridCols(), 3, 5, "", prefs::setGridCols);
        addSlider(sIcons, "Grid Rows", prefs.gridRows(), 4, 6, "", prefs::setGridRows);
        addToggle(sIcons, "Show App Labels", "Display app names below icons", prefs.showLabels(), prefs::setShowLabels);
        addSlider(sIcons, "Label Size", prefs.labelSizeSp(), 9, 15, "sp", prefs::setLabelSizeSp);
        addToggle(sIcons, "Animated Liquid Icons", "Smooth idle breathing & float animation", prefs.animateIcons(), prefs::setAnimateIcons);
        addToggle(sIcons, "Specular Glint Sweep", "Light reflection sweeps across glass icons", prefs.iconSheenSweep(), prefs::setIconSheenSweep);
        addToggle(sIcons, "Tilt Rainbow Shimmer", "Gyro shifts chromatic rainbow on glass rims", prefs.iconTiltShimmer(), prefs::setIconTiltShimmer);
        addToggle(sIcons, "Live Dynamic Icons", "Ticking clock, live calendar date, rotating icons", prefs.liveDynamicIcons(), prefs::setLiveDynamicIcons);
        addToggle(sIcons, "Haptic Feedback", "Crisp tactile tap & long-press vibration", prefs.hapticFeedback(), prefs::setHapticFeedback);

        // ---- 3. DEPTH CLOCK STUDIO ----
        LinearLayout sClock = makeSectionCard("3 · Depth Clock Studio");
        addChoice(sClock, "Clock Style",
                new String[]{"Prismatic Tall (Photo 1)", "Frosted Bold", "Liquid Outline", "Neon Chromatic", "Minimal Thin", "Analog Floating"},
                prefs.clockStyle(), prefs::setClockStyle);
        addSlider(sClock, "Clock Size", prefs.clockSizePct(), 65, 130, "%", prefs::setClockSizePct);
        addSlider(sClock, "Digit Height Stretch", Math.round(prefs.clockStretchY() * 100), 95, 165, "%",
                v -> prefs.setClockStretchY(v / 100f));
        addSlider(sClock, "Clock Glass Transparency", Math.round(prefs.clockTransparency() * 100), 15, 100, "%",
                v -> prefs.setClockTransparency(v / 100f));
        addSlider(sClock, "Clock Rainbow Dispersion", Math.round(prefs.clockChromatic() * 100), 0, 100, "%",
                v -> prefs.setClockChromatic(v / 100f));
        addChoice(sClock, "Depth Layer Mode",
                new String[]{"Split Depth (Behind Subject)", "Fully Behind Cutout", "Always In Front"},
                prefs.clockDepthMode(), prefs::setClockDepthMode);
        addSlider(sClock, "Vertical Position", Math.round(prefs.clockVerticalPos() * 100), 8, 32, "%",
                v -> prefs.setClockVerticalPos(v / 100f));
        addToggle(sClock, "24-Hour Format", "Use 14:30 instead of 02:30", prefs.clock24Hour(), prefs::setClock24Hour);
        addToggle(sClock, "Show Date Under Clock", "Replace 'Clock' label with today's date", prefs.clockShowDate(), prefs::setClockShowDate);
        addToggle(sClock, "Show 'Clock' Caption", "Subtle label directly under Hero Clock", prefs.clockShowCaption(), prefs::setClockShowCaption);
        addToggle(sClock, "Show Seconds", "For digital clock styles", prefs.clockShowSeconds(), prefs::setClockShowSeconds);

        // ---- 4. DEPTH WALLPAPER & CUTOUT ----
        LinearLayout sWp = makeSectionCard("4 · Depth Wallpaper & Cutout");
        addChoice(sWp, "Built-in Depth Preset", WallpaperEngine.PRESET_NAMES, prefs.wallpaperPreset(), idx -> {
            prefs.setWallpaperPreset(idx);
            prefs.setUseCustomWallpaper(false);
            prefs.setUseSystemWallpaper(false);
        });
        addChoice(sWp, "Foreground Cutout Mode",
                new String[]{"Auto Subject Matting", "Horizon Depth Line", "Custom Brush Mask", "Off (Flat Wallpaper)"},
                prefs.depthMaskMode(), prefs::setDepthMaskMode);
        addSlider(sWp, "Horizon Split Height", Math.round(prefs.depthHorizonY() * 100), 20, 62, "%",
                v -> prefs.setDepthHorizonY(v / 100f));
        addSlider(sWp, "3D Gyroscope Parallax", Math.round(prefs.depthParallaxStrength() * 100), 0, 100, "%",
                v -> prefs.setDepthParallaxStrength(v / 100f));
        addSlider(sWp, "Widgets Backdrop Blur", Math.round(prefs.widgetsBackdropBlur()), 6, 48, "px",
                v -> prefs.setWidgetsBackdropBlur(v));
        addSlider(sWp, "Home Wallpaper Blur", Math.round(prefs.wallpaperBlurHome()), 0, 32, "px",
                v -> prefs.setWallpaperBlurHome(v));
        addSlider(sWp, "Wallpaper Brightness", Math.round(prefs.wallpaperBrightness() * 100), 40, 100, "%",
                v -> prefs.setWallpaperBrightness(v / 100f));
        addSlider(sWp, "Edge Vignette Depth", Math.round(prefs.depthVignette() * 100), 0, 80, "%",
                v -> prefs.setDepthVignette(v / 100f));
        addToggle(sWp, "Use System Wallpaper", "Attempt sampling Android system wallpaper",
                prefs.useSystemWallpaper(), v -> {
                    prefs.setUseSystemWallpaper(v);
                    if (v) prefs.setUseCustomWallpaper(false);
                });

        // ---- 5. SCROLLING & WATER DROP FX ----
        LinearLayout sFx = makeSectionCard("5 · Scrolling & Water Drop FX");
        addChoice(sFx, "Page Scroll Transition",
                new String[]{"Liquid Glass Flow", "Water Wave", "3D Depth Zoom", "Cube Glass", "Accordion", "Parallax Slide", "Card Stack", "Classic Smooth"},
                prefs.scrollEffect(), prefs::setScrollEffect);
        addToggle(sFx, "Water Drop Touch Ripples", "Concentric refractive ripples on every touch",
                prefs.waterDropRipple(), prefs::setWaterDropRipple);
        addSlider(sFx, "Ripple Intensity", Math.round(prefs.rippleIntensity() * 100), 20, 100, "%",
                v -> prefs.setRippleIntensity(v / 100f));
        addSlider(sFx, "Ripple Size", Math.round(prefs.rippleSize() * 100), 60, 160, "%",
                v -> prefs.setRippleSize(v / 100f));
        addToggle(sFx, "Ambient Raindrops", "Live falling glass water drops on screen",
                prefs.ambientRaindrops(), prefs::setAmbientRaindrops);
        addToggle(sFx, "Elastic Edge Overscroll", "Rubber-band liquid bounce on page edges",
                prefs.elasticOverscroll(), prefs::setElasticOverscroll);

        // ---- 6. WIDGETS & DOCK ----
        LinearLayout sWid = makeSectionCard("6 · Widgets & Dock");
        addToggle(sWid, "Show Widgets Page (Left)", "Swipe left for Photo-3 Widgets screen", prefs.showWidgetsPage(), prefs::setShowWidgetsPage);
        addToggle(sWid, "Show Hero Clock Page", "Dedicated Photo-1 Depth Clock home page", prefs.showHeroClockPage(), prefs::setShowHeroClockPage);
        addToggle(sWid, "Show Search Glass Pill", "Floating Search button above the dock", prefs.showSearchPill(), prefs::setShowSearchPill);
        addToggle(sWid, "Show Glass Capsule Dock", "Bottom pinned refractive dock capsule", prefs.showDock(), prefs::setShowDock);
        addSlider(sWid, "Dock Slots", prefs.dockSlotCount(), 3, 5, "", prefs::setDockSlotCount);
        addSlider(sWid, "Dock Glass Opacity", Math.round(prefs.dockOpacity() * 100), 5, 70, "%",
                v -> prefs.setDockOpacity(v / 100f));
        addToggle(sWid, "Smooth Sweep Second Hand", "60/120fps sweeping red hand on Analog Clock",
                prefs.smoothSweepSecondHand(), prefs::setSmoothSweepSecondHand);
        addActionButton(sWid, "Choose Active Widgets", "Toggle Media Pill, Clock, Calendar, Battery, Note", false,
                () -> GlassSheetDialog.showWidgetPicker(this, () -> {}));

        // ---- 7. NOTIFICATIONS ----
        LinearLayout sNotif = makeSectionCard("7 · Liquid Glass Notifications");
        addActionButton(sNotif, "Notification Access Permission",
                LiquidNotificationService.isPermissionGranted(this) ? "Granted · Live alerts enabled" : "Tap to enable real notifications & media pill",
                !LiquidNotificationService.isPermissionGranted(this),
                () -> LiquidNotificationService.openAccessSettings(this));
        addToggle(sNotif, "Heads-Up Glass Banners", "Floating translucent top banner on new alerts",
                prefs.notifGlassBanners(), prefs::setNotifGlassBanners);
        addToggle(sNotif, "Liquid Glass Notification Center", "Swipe down to open glass shade & toggles",
                prefs.notifCenterEnabled(), prefs::setNotifCenterEnabled);
        addToggle(sNotif, "Icon Notification Badges", "Refractive alert dots on icons",
                prefs.notifBadges(), prefs::setNotifBadges);
        addToggle(sNotif, "Show Badge Count", "Display unread count number inside dot",
                prefs.notifBadgeCount(), prefs::setNotifBadgeCount);
        addSlider(sNotif, "Banner Display Time", prefs.notifBannerSeconds(), 2, 10, "s", prefs::setNotifBannerSeconds);

        // ---- 8. DEPTH LOCKSCREEN ----
        LinearLayout sLock = makeSectionCard("8 · Depth Lockscreen");
        addToggle(sLock, "Enable Depth Lockscreen", "Use LiquidGlass built-in depth lockscreen",
                prefs.lockscreenEnabled(), prefs::setLockscreenEnabled);
        addChoice(sLock, "Lockscreen Clock Style",
                new String[]{"Prismatic Tall", "Frosted Bold", "Liquid Outline", "Neon Chromatic", "Minimal Thin", "Analog Floating"},
                prefs.lockscreenClockStyle(), prefs::setLockscreenClockStyle);
        addToggle(sLock, "Show Glass Notifications", "Display alert stack on lockscreen",
                prefs.lockscreenNotifs(), prefs::setLockscreenNotifs);
        addToggle(sLock, "Flashlight & Camera Bubbles", "Corner glass shortcuts on lockscreen",
                prefs.lockscreenShortcuts(), prefs::setLockscreenShortcuts);
        addToggle(sLock, "4-Digit Glass PIN Lock", "Require PIN after swiping up",
                prefs.lockscreenPinEnabled(), prefs::setLockscreenPinEnabled);
        addActionButton(sLock, "Set Lockscreen PIN", "Current length: 4 digits (default 1234)", false, this::showPinDialog);

        // ---- 9. GESTURES ----
        LinearLayout sGest = makeSectionCard("9 · Gestures & Shortcuts");
        String[] gNames = {"None", "App Drawer", "Spotlight Search", "Notification Center", "Depth Lockscreen", "Settings Studio", "Widgets Page", "System Shade"};
        addChoice(sGest, "Swipe Up", gNames, prefs.gestureSwipeUp(), prefs::setGestureSwipeUp);
        addChoice(sGest, "Swipe Down", gNames, prefs.gestureSwipeDown(), prefs::setGestureSwipeDown);
        addChoice(sGest, "Double Tap Empty Space", gNames, prefs.gestureDoubleTap(), prefs::setGestureDoubleTap);
        addChoice(sGest, "Pinch In", gNames, prefs.gesturePinchIn(), prefs::setGesturePinchIn);

        // ---- 10. PERFORMANCE & LAG-FIX ----
        LinearLayout sPerf = makeSectionCard("10 · Performance & Lag-Fix");
        addChoice(sPerf, "Frame Rate Target",
                new String[]{"Auto 120Hz Ultra Smooth", "60Hz Balanced", "30Hz Battery Saver"},
                prefs.perfMode(), prefs::setPerfMode);
        addChoice(sPerf, "Glass Render Quality",
                new String[]{"Ultra Optical Refraction", "Balanced Glass", "Fast Frost (Zero Lag)"},
                prefs.glassQuality(), prefs::setGlassQuality);
        addToggle(sPerf, "Show Page Indicator Dots", "Minimal dots above search pill",
                prefs.showPageIndicator(), prefs::setShowPageIndicator);

        // ---- 11. BACKUP & RESET ----
        LinearLayout sBack = makeSectionCard("11 · Backup, Restore & Reset");
        addActionButton(sBack, "Copy Settings Backup (JSON)", "Save all customizations to clipboard", false, () -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("LiquidGlassBackup", prefs.exportJson()));
                Toast.makeText(this, "Settings JSON copied to clipboard!", Toast.LENGTH_SHORT).show();
            }
        });
        addActionButton(sBack, "Restore Hidden Apps", "Show all apps previously hidden from home grid", false, () -> {
            prefs.raw().edit().putStringSet("hidden_packages", new HashSet<>()).apply();
            Toast.makeText(this, "All hidden apps restored!", Toast.LENGTH_SHORT).show();
        });
        addActionButton(sBack, "Reset All Settings to Default", "Restore fresh Photo-1/2/3 Liquid Glass theme", false, () -> {
            prefs.resetAll();
            wp.forceReload();
            Toast.makeText(this, "Reset complete! Reopen to apply.", Toast.LENGTH_SHORT).show();
            finish();
        });

        setContentView(root);
    }

    private void pickPhoto() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("image/*");
            startActivityForResult(i, REQ_PICK_PHOTO);
        } catch (Throwable t) {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            startActivityForResult(i, REQ_PICK_PHOTO);
        }
    }

    private void requestDefaultHome() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                RoleManager rm = getSystemService(RoleManager.class);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 1002);
                    return;
                }
            }
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Throwable t) {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        }
    }

    private void showPinDialog() {
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        et.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});
        et.setHint("4-digit PIN");
        et.setText(prefs.lockscreenPin());
        new AlertDialog.Builder(this)
                .setTitle("Set Glass Lockscreen PIN")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String p = et.getText().toString().trim();
                    if (p.length() == 4) {
                        prefs.setLockscreenPin(p);
                        prefs.setLockscreenPinEnabled(true);
                        Toast.makeText(this, "PIN saved & enabled!", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Please enter exactly 4 digits", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private LinearLayout makeSectionCard(String header) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(24));
        bg.setColor(Color.argb(46, 255, 255, 255));
        bg.setStroke(dp(1), Color.argb(95, 210, 232, 255));
        card.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        card.setLayoutParams(lp);

        TextView h = new TextView(this);
        h.setText(header);
        h.setTextColor(Color.argb(245, 165, 232, 255));
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        h.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.bottomMargin = dp(10);
        h.setLayoutParams(hp);
        card.addView(h);
        content.addView(card);
        return card;
    }

    private void addActionButton(LinearLayout parent, String title, String sub, boolean accent, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(14), dp(11), dp(14), dp(11));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(accent ? Color.argb(125, 92, 195, 235) : Color.argb(38, 255, 255, 255));
        bg.setStroke(dp(1), accent ? Color.argb(200, 255, 255, 255) : Color.argb(75, 255, 255, 255));
        row.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);

        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextColor(Color.WHITE);
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        t1.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        TextView t2 = new TextView(this);
        t2.setText(sub);
        t2.setTextColor(Color.argb(200, 225, 238, 255));
        t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.8f);
        row.addView(t1);
        row.addView(t2);
        row.setOnClickListener(v -> onClick.run());
        parent.addView(row);
    }

    private interface IntCb { void onVal(int v); }
    private interface BoolCb { void onVal(boolean v); }

    private void addSlider(LinearLayout parent, String label, int current, int min, int max, String unit, IntCb cb) {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(Color.WHITE);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView val = new TextView(this);
        val.setText(current + unit);
        val.setTextColor(Color.argb(220, 170, 235, 255));
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        head.addView(l);
        head.addView(val);
        parent.addView(head);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, current - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                int v = min + p;
                val.setText(v + unit);
                if (fromUser) cb.onVal(v);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.bottomMargin = dp(8);
        sb.setLayoutParams(sp);
        parent.addView(sb);
    }

    private void addToggle(LinearLayout parent, String title, String sub, boolean initial, BoolCb cb) {
        final boolean[] st = {initial};
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextColor(Color.WHITE);
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        TextView t2 = new TextView(this);
        t2.setText(sub);
        t2.setTextColor(Color.argb(175, 215, 228, 245));
        t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        texts.addView(t1);
        texts.addView(t2);
        row.addView(texts);

        TextView pill = makePill(st[0] ? "ON" : "OFF", st[0]);
        row.addView(pill);
        row.setOnClickListener(v -> {
            st[0] = !st[0];
            pill.setText(st[0] ? "ON" : "OFF");
            stylePill(pill, st[0]);
            cb.onVal(st[0]);
        });
        parent.addView(row);
    }

    private void addChoice(LinearLayout parent, String title, String[] options, int initialIdx, IntCb cb) {
        final int[] cur = {Math.max(0, Math.min(options.length - 1, initialIdx))};
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));

        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextColor(Color.WHITE);
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        t1.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(t1);

        TextView valPill = makePill(options[cur[0]], false);
        row.addView(valPill);
        row.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(options, cur[0], (d, which) -> {
                    cur[0] = which;
                    valPill.setText(options[which]);
                    cb.onVal(which);
                    d.dismiss();
                }).show());
        parent.addView(row);
    }

    private TextView makePill(String label, boolean accent) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setPadding(dp(12), dp(6), dp(12), dp(6));
        stylePill(tv, accent);
        return tv;
    }

    private void stylePill(TextView tv, boolean accent) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(999f);
        bg.setColor(accent ? Color.argb(200, 107, 142, 35) : Color.argb(60, 255, 255, 255));
        bg.setStroke(dp(1), Color.argb(120, 255, 255, 255));
        tv.setBackground(bg);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
