package com.liquidglass.launcher.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Centralized preferences store for all 65+ Liquid Glass customization options.
 * Thread-safe singleton backed by SharedPreferences with JSON backup/restore.
 */
public final class Prefs {
    public static final String PREF_NAME = "liquid_glass_prefs";

    // Scroll transition constants
    public static final int SCROLL_LIQUID_FLOW = 0;
    public static final int SCROLL_WATER_WAVE = 1;
    public static final int SCROLL_DEPTH_ZOOM = 2;
    public static final int SCROLL_CUBE_GLASS = 3;
    public static final int SCROLL_ACCORDION = 4;
    public static final int SCROLL_PARALLAX = 5;
    public static final int SCROLL_CARD_STACK = 6;
    public static final int SCROLL_CLASSIC = 7;

    // Clock styles
    public static final int CLOCK_PRISMATIC_TALL = 0;   // Photo 1 exact style!
    public static final int CLOCK_FROSTED_BOLD = 1;
    public static final int CLOCK_LIQUID_OUTLINE = 2;
    public static final int CLOCK_NEON_CHROMATIC = 3;
    public static final int CLOCK_MINIMAL_THIN = 4;
    public static final int CLOCK_ANALOG_FLOATING = 5;

    // Depth layer modes
    public static final int DEPTH_SPLIT = 0;            // Subject overlaps bottom of clock (Photo 1!)
    public static final int DEPTH_BEHIND = 1;           // Clock fully behind foreground mask
    public static final int DEPTH_FRONT = 2;            // Clock always in front

    // Cutout mask modes
    public static final int MASK_AUTO_SUBJECT = 0;
    public static final int MASK_HORIZON_SPLIT = 1;
    public static final int MASK_CUSTOM_BRUSH = 2;
    public static final int MASK_OFF = 3;

    // Icon shapes
    public static final int SHAPE_CIRCLE = 0;           // Photo 2 exact style!
    public static final int SHAPE_SQUIRCLE = 1;
    public static final int SHAPE_WATER_DROP = 2;
    public static final int SHAPE_ROUNDED_SQ = 3;
    public static final int SHAPE_HEXAGON = 4;

    // Icon styles
    public static final int ICON_STYLE_MONO_GLASS = 0;  // Photo 2 exact style!
    public static final int ICON_STYLE_TINTED_GLASS = 1;
    public static final int ICON_STYLE_ORIGINAL_GLASS = 2;

    // Gesture actions
    public static final int GESTURE_NONE = 0;
    public static final int GESTURE_APP_DRAWER = 1;
    public static final int GESTURE_SEARCH = 2;
    public static final int GESTURE_NOTIF_CENTER = 3;
    public static final int GESTURE_LOCKSCREEN = 4;
    public static final int GESTURE_SETTINGS = 5;
    public static final int GESTURE_WIDGETS = 6;
    public static final int GESTURE_SYSTEM_SHADE = 7;

    // Performance modes
    public static final int PERF_AUTO_120 = 0;
    public static final int PERF_SMOOTH_60 = 1;
    public static final int PERF_BATTERY_30 = 2;

    // Glass quality modes
    public static final int QUALITY_ULTRA = 0;          // AGSL shader on API 33+, layered refraction fallback
    public static final int QUALITY_BALANCED = 1;
    public static final int QUALITY_FAST = 2;

    private static Prefs sInstance;
    private final SharedPreferences sp;

    private Prefs(Context ctx) {
        sp = ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static synchronized Prefs get(Context ctx) {
        if (sInstance == null) {
            sInstance = new Prefs(ctx);
        }
        return sInstance;
    }

    public SharedPreferences raw() {
        return sp;
    }

    public void registerListener(SharedPreferences.OnSharedPreferenceChangeListener l) {
        sp.registerOnSharedPreferenceChangeListener(l);
    }

    public void unregisterListener(SharedPreferences.OnSharedPreferenceChangeListener l) {
        sp.unregisterOnSharedPreferenceChangeListener(l);
    }

    // ---- 1. LIQUID GLASS ENGINE ----
    public float glassOpacity() { return sp.getFloat("glass_opacity", 0.22f); }
    public void setGlassOpacity(float v) { sp.edit().putFloat("glass_opacity", v).apply(); }

    public float glassBlur() { return sp.getFloat("glass_blur", 18f); }
    public void setGlassBlur(float v) { sp.edit().putFloat("glass_blur", v).apply(); }

    public float refractionStrength() { return sp.getFloat("refraction_strength", 0.85f); }
    public void setRefractionStrength(float v) { sp.edit().putFloat("refraction_strength", v).apply(); }

    public float chromaticAberration() { return sp.getFloat("chromatic_aberration", 0.88f); }
    public void setChromaticAberration(float v) { sp.edit().putFloat("chromatic_aberration", v).apply(); }

    public float bevelWidth() { return sp.getFloat("bevel_width", 0.72f); }
    public void setBevelWidth(float v) { sp.edit().putFloat("bevel_width", v).apply(); }

    public float specularSheen() { return sp.getFloat("specular_sheen", 0.80f); }
    public void setSpecularSheen(float v) { sp.edit().putFloat("specular_sheen", v).apply(); }

    public float rimBrightness() { return sp.getFloat("rim_brightness", 0.85f); }
    public void setRimBrightness(float v) { sp.edit().putFloat("rim_brightness", v).apply(); }

    public int glassTintColor() { return sp.getInt("glass_tint_color", Color.argb(40, 235, 245, 255)); }
    public void setGlassTintColor(int c) { sp.edit().putInt("glass_tint_color", c).apply(); }

    public int accentColor() { return sp.getInt("accent_color", Color.parseColor("#6B8E23")); }
    public void setAccentColor(int c) { sp.edit().putInt("accent_color", c).apply(); }

    public boolean adaptiveEdgeContrast() { return sp.getBoolean("adaptive_edge_contrast", true); }
    public void setAdaptiveEdgeContrast(boolean v) { sp.edit().putBoolean("adaptive_edge_contrast", v).apply(); }

    // ---- 2. ICONS & ANIMATIONS ----
    public int iconSizeDp() { return sp.getInt("icon_size_dp", 64); }
    public void setIconSizeDp(int v) { sp.edit().putInt("icon_size_dp", v).apply(); }

    public int iconShape() { return sp.getInt("icon_shape", SHAPE_CIRCLE); }
    public void setIconShape(int v) { sp.edit().putInt("icon_shape", v).apply(); }

    public int iconStyle() { return sp.getInt("icon_style", ICON_STYLE_MONO_GLASS); }
    public void setIconStyle(int v) { sp.edit().putInt("icon_style", v).apply(); }

    public int gridCols() { return sp.getInt("grid_cols", 4); }
    public void setGridCols(int v) { sp.edit().putInt("grid_cols", v).apply(); }

    public int gridRows() { return sp.getInt("grid_rows", 5); }
    public void setGridRows(int v) { sp.edit().putInt("grid_rows", v).apply(); }

    public boolean showLabels() { return sp.getBoolean("show_labels", true); }
    public void setShowLabels(boolean v) { sp.edit().putBoolean("show_labels", v).apply(); }

    public int labelSizeSp() { return sp.getInt("label_size_sp", 12); }
    public void setLabelSizeSp(int v) { sp.edit().putInt("label_size_sp", v).apply(); }

    public boolean animateIcons() { return sp.getBoolean("animate_icons", true); }
    public void setAnimateIcons(boolean v) { sp.edit().putBoolean("animate_icons", v).apply(); }

    public boolean iconSheenSweep() { return sp.getBoolean("icon_sheen_sweep", true); }
    public void setIconSheenSweep(boolean v) { sp.edit().putBoolean("icon_sheen_sweep", v).apply(); }

    public boolean iconTiltShimmer() { return sp.getBoolean("icon_tilt_shimmer", true); }
    public void setIconTiltShimmer(boolean v) { sp.edit().putBoolean("icon_tilt_shimmer", v).apply(); }

    public boolean liveDynamicIcons() { return sp.getBoolean("live_dynamic_icons", true); }
    public void setLiveDynamicIcons(boolean v) { sp.edit().putBoolean("live_dynamic_icons", v).apply(); }

    public boolean iconTapBounce() { return sp.getBoolean("icon_tap_bounce", true); }
    public void setIconTapBounce(boolean v) { sp.edit().putBoolean("icon_tap_bounce", v).apply(); }

    public boolean hapticFeedback() { return sp.getBoolean("haptic_feedback", true); }
    public void setHapticFeedback(boolean v) { sp.edit().putBoolean("haptic_feedback", v).apply(); }

    // ---- 3. DEPTH CLOCK ----
    public int clockStyle() { return sp.getInt("clock_style", CLOCK_PRISMATIC_TALL); }
    public void setClockStyle(int v) { sp.edit().putInt("clock_style", v).apply(); }

    public int clockSizePct() { return sp.getInt("clock_size_pct", 100); }
    public void setClockSizePct(int v) { sp.edit().putInt("clock_size_pct", v).apply(); }

    public float clockStretchY() { return sp.getFloat("clock_stretch_y", 1.38f); }
    public void setClockStretchY(float v) { sp.edit().putFloat("clock_stretch_y", v).apply(); }

    public float clockTransparency() { return sp.getFloat("clock_transparency", 0.72f); }
    public void setClockTransparency(float v) { sp.edit().putFloat("clock_transparency", v).apply(); }

    public float clockChromatic() { return sp.getFloat("clock_chromatic", 0.92f); }
    public void setClockChromatic(float v) { sp.edit().putFloat("clock_chromatic", v).apply(); }

    public int clockDepthMode() { return sp.getInt("clock_depth_mode", DEPTH_SPLIT); }
    public void setClockDepthMode(int v) { sp.edit().putInt("clock_depth_mode", v).apply(); }

    public float clockVerticalPos() { return sp.getFloat("clock_vertical_pos", 0.145f); }
    public void setClockVerticalPos(float v) { sp.edit().putFloat("clock_vertical_pos", v).apply(); }

    public boolean clock24Hour() { return sp.getBoolean("clock_24h", false); }
    public void setClock24Hour(boolean v) { sp.edit().putBoolean("clock_24h", v).apply(); }

    public boolean clockShowDate() { return sp.getBoolean("clock_show_date", false); }
    public void setClockShowDate(boolean v) { sp.edit().putBoolean("clock_show_date", v).apply(); }

    public boolean clockShowCaption() { return sp.getBoolean("clock_show_caption", true); }
    public void setClockShowCaption(boolean v) { sp.edit().putBoolean("clock_show_caption", v).apply(); }

    public boolean clockShowSeconds() { return sp.getBoolean("clock_show_seconds", false); }
    public void setClockShowSeconds(boolean v) { sp.edit().putBoolean("clock_show_seconds", v).apply(); }

    // ---- 4. DEPTH WALLPAPER ----
    public int wallpaperPreset() { return sp.getInt("wallpaper_preset", 0); }
    public void setWallpaperPreset(int v) { sp.edit().putInt("wallpaper_preset", v).apply(); }

    public boolean useCustomWallpaper() { return sp.getBoolean("use_custom_wallpaper", false); }
    public void setUseCustomWallpaper(boolean v) { sp.edit().putBoolean("use_custom_wallpaper", v).apply(); }

    public boolean useSystemWallpaper() { return sp.getBoolean("use_system_wallpaper", false); }
    public void setUseSystemWallpaper(boolean v) { sp.edit().putBoolean("use_system_wallpaper", v).apply(); }

    public int depthMaskMode() { return sp.getInt("depth_mask_mode", MASK_AUTO_SUBJECT); }
    public void setDepthMaskMode(int v) { sp.edit().putInt("depth_mask_mode", v).apply(); }

    public float depthHorizonY() { return sp.getFloat("depth_horizon_y", 0.34f); }
    public void setDepthHorizonY(float v) { sp.edit().putFloat("depth_horizon_y", v).apply(); }

    public float depthParallaxStrength() { return sp.getFloat("depth_parallax", 0.72f); }
    public void setDepthParallaxStrength(float v) { sp.edit().putFloat("depth_parallax", v).apply(); }

    public float wallpaperBrightness() { return sp.getFloat("wallpaper_brightness", 1.0f); }
    public void setWallpaperBrightness(float v) { sp.edit().putFloat("wallpaper_brightness", v).apply(); }

    public float wallpaperBlurHome() { return sp.getFloat("wallpaper_blur_home", 0f); }
    public void setWallpaperBlurHome(float v) { sp.edit().putFloat("wallpaper_blur_home", v).apply(); }

    public float widgetsBackdropBlur() { return sp.getFloat("widgets_backdrop_blur", 24f); }
    public void setWidgetsBackdropBlur(float v) { sp.edit().putFloat("widgets_backdrop_blur", v).apply(); }

    public float depthVignette() { return sp.getFloat("depth_vignette", 0.14f); }
    public void setDepthVignette(float v) { sp.edit().putFloat("depth_vignette", v).apply(); }

    // ---- 5. SCROLLING & WATER DROP FX ----
    public int scrollEffect() { return sp.getInt("scroll_effect", SCROLL_LIQUID_FLOW); }
    public void setScrollEffect(int v) { sp.edit().putInt("scroll_effect", v).apply(); }

    public boolean waterDropRipple() { return sp.getBoolean("water_drop_ripple", true); }
    public void setWaterDropRipple(boolean v) { sp.edit().putBoolean("water_drop_ripple", v).apply(); }

    public float rippleIntensity() { return sp.getFloat("ripple_intensity", 0.85f); }
    public void setRippleIntensity(float v) { sp.edit().putFloat("ripple_intensity", v).apply(); }

    public float rippleSize() { return sp.getFloat("ripple_size", 1.0f); }
    public void setRippleSize(float v) { sp.edit().putFloat("ripple_size", v).apply(); }

    public boolean ambientRaindrops() { return sp.getBoolean("ambient_raindrops", false); }
    public void setAmbientRaindrops(boolean v) { sp.edit().putBoolean("ambient_raindrops", v).apply(); }

    public boolean elasticOverscroll() { return sp.getBoolean("elastic_overscroll", true); }
    public void setElasticOverscroll(boolean v) { sp.edit().putBoolean("elastic_overscroll", v).apply(); }

    // ---- 6. WIDGETS & DOCK ----
    public boolean showSearchPill() { return sp.getBoolean("show_search_pill", true); }
    public void setShowSearchPill(boolean v) { sp.edit().putBoolean("show_search_pill", v).apply(); }

    public boolean showDock() { return sp.getBoolean("show_dock", true); }
    public void setShowDock(boolean v) { sp.edit().putBoolean("show_dock", v).apply(); }

    public int dockSlotCount() { return sp.getInt("dock_slot_count", 4); }
    public void setDockSlotCount(int v) { sp.edit().putInt("dock_slot_count", Math.max(3, Math.min(5, v))).apply(); }

    public float dockOpacity() { return sp.getFloat("dock_opacity", 0.25f); }
    public void setDockOpacity(float v) { sp.edit().putFloat("dock_opacity", v).apply(); }

    public boolean showWidgetMedia() { return sp.getBoolean("w_media", true); }
    public void setShowWidgetMedia(boolean v) { sp.edit().putBoolean("w_media", v).apply(); }

    public boolean showWidgetClock() { return sp.getBoolean("w_clock", true); }
    public void setShowWidgetClock(boolean v) { sp.edit().putBoolean("w_clock", v).apply(); }

    public boolean showWidgetCalendar() { return sp.getBoolean("w_calendar", true); }
    public void setShowWidgetCalendar(boolean v) { sp.edit().putBoolean("w_calendar", v).apply(); }

    public boolean showWidgetBattery() { return sp.getBoolean("w_battery", false); }
    public void setShowWidgetBattery(boolean v) { sp.edit().putBoolean("w_battery", v).apply(); }

    public boolean showWidgetToggles() { return sp.getBoolean("w_toggles", false); }
    public void setShowWidgetToggles(boolean v) { sp.edit().putBoolean("w_toggles", v).apply(); }

    public boolean showWidgetNote() { return sp.getBoolean("w_note", false); }
    public void setShowWidgetNote(boolean v) { sp.edit().putBoolean("w_note", v).apply(); }

    public String customNoteText() {
        return sp.getString("w_note_text", "Tap to edit your liquid glass note...");
    }
    public void setCustomNoteText(String s) { sp.edit().putString("w_note_text", s).apply(); }

    public boolean smoothSweepSecondHand() { return sp.getBoolean("smooth_sweep_sec", true); }
    public void setSmoothSweepSecondHand(boolean v) { sp.edit().putBoolean("smooth_sweep_sec", v).apply(); }

    public boolean showWidgetsPage() { return sp.getBoolean("show_widgets_page", true); }
    public void setShowWidgetsPage(boolean v) { sp.edit().putBoolean("show_widgets_page", v).apply(); }

    public boolean showHeroClockPage() { return sp.getBoolean("show_hero_clock_page", true); }
    public void setShowHeroClockPage(boolean v) { sp.edit().putBoolean("show_hero_clock_page", v).apply(); }

    // ---- 7. NOTIFICATIONS ----
    public boolean notifGlassBanners() { return sp.getBoolean("notif_glass_banners", true); }
    public void setNotifGlassBanners(boolean v) { sp.edit().putBoolean("notif_glass_banners", v).apply(); }

    public boolean notifCenterEnabled() { return sp.getBoolean("notif_center_enabled", true); }
    public void setNotifCenterEnabled(boolean v) { sp.edit().putBoolean("notif_center_enabled", v).apply(); }

    public boolean notifBadges() { return sp.getBoolean("notif_badges", true); }
    public void setNotifBadges(boolean v) { sp.edit().putBoolean("notif_badges", v).apply(); }

    public boolean notifBadgeCount() { return sp.getBoolean("notif_badge_count", true); }
    public void setNotifBadgeCount(boolean v) { sp.edit().putBoolean("notif_badge_count", v).apply(); }

    public int notifBannerSeconds() { return sp.getInt("notif_banner_sec", 4); }
    public void setNotifBannerSeconds(int v) { sp.edit().putInt("notif_banner_sec", v).apply(); }

    // ---- 8. DEPTH LOCKSCREEN ----
    public boolean lockscreenEnabled() { return sp.getBoolean("lockscreen_enabled", true); }
    public void setLockscreenEnabled(boolean v) { sp.edit().putBoolean("lockscreen_enabled", v).apply(); }

    public boolean lockscreenNotifs() { return sp.getBoolean("lockscreen_notifs", true); }
    public void setLockscreenNotifs(boolean v) { sp.edit().putBoolean("lockscreen_notifs", v).apply(); }

    public boolean lockscreenShortcuts() { return sp.getBoolean("lockscreen_shortcuts", true); }
    public void setLockscreenShortcuts(boolean v) { sp.edit().putBoolean("lockscreen_shortcuts", v).apply(); }

    public boolean lockscreenPinEnabled() { return sp.getBoolean("lockscreen_pin_enabled", false); }
    public void setLockscreenPinEnabled(boolean v) { sp.edit().putBoolean("lockscreen_pin_enabled", v).apply(); }

    public String lockscreenPin() { return sp.getString("lockscreen_pin", "1234"); }
    public void setLockscreenPin(String p) { sp.edit().putString("lockscreen_pin", p).apply(); }

    public int lockscreenClockStyle() { return sp.getInt("lockscreen_clock_style", CLOCK_PRISMATIC_TALL); }
    public void setLockscreenClockStyle(int v) { sp.edit().putInt("lockscreen_clock_style", v).apply(); }

    // ---- 9. GESTURES ----
    public int gestureSwipeUp() { return sp.getInt("g_swipe_up", GESTURE_APP_DRAWER); }
    public void setGestureSwipeUp(int v) { sp.edit().putInt("g_swipe_up", v).apply(); }

    public int gestureSwipeDown() { return sp.getInt("g_swipe_down", GESTURE_NOTIF_CENTER); }
    public void setGestureSwipeDown(int v) { sp.edit().putInt("g_swipe_down", v).apply(); }

    public int gestureDoubleTap() { return sp.getInt("g_double_tap", GESTURE_LOCKSCREEN); }
    public void setGestureDoubleTap(int v) { sp.edit().putInt("g_double_tap", v).apply(); }

    public int gesturePinchIn() { return sp.getInt("g_pinch_in", GESTURE_SETTINGS); }
    public void setGesturePinchIn(int v) { sp.edit().putInt("g_pinch_in", v).apply(); }

    // ---- 10. PERFORMANCE & LAG-FIX ----
    public int perfMode() { return sp.getInt("perf_mode", PERF_AUTO_120); }
    public void setPerfMode(int v) { sp.edit().putInt("perf_mode", v).apply(); }

    public int glassQuality() { return sp.getInt("glass_quality", QUALITY_ULTRA); }
    public void setGlassQuality(int v) { sp.edit().putInt("glass_quality", v).apply(); }

    public boolean showStatusBar() { return sp.getBoolean("show_status_bar", true); }
    public void setShowStatusBar(boolean v) { sp.edit().putBoolean("show_status_bar", v).apply(); }

    public boolean showPageIndicator() { return sp.getBoolean("show_page_indicator", true); }
    public void setShowPageIndicator(boolean v) { sp.edit().putBoolean("show_page_indicator", v).apply(); }

    // ---- 11. DOCK & HIDDEN APPS ----
    public List<String> getDockPackages() {
        String raw = sp.getString("dock_packages", "");
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(raw.split(",")));
    }

    public void setDockPackages(List<String> pkgs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pkgs.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(pkgs.get(i));
        }
        sp.edit().putString("dock_packages", sb.toString()).apply();
    }

    public Set<String> getHiddenPackages() {
        return new HashSet<>(sp.getStringSet("hidden_packages", new HashSet<>()));
    }

    public void setHidden(String pkg, boolean hidden) {
        Set<String> set = getHiddenPackages();
        if (hidden) set.add(pkg); else set.remove(pkg);
        sp.edit().putStringSet("hidden_packages", set).apply();
    }

    public void recordLaunch(String pkg) {
        String recent = sp.getString("recent_packages", "");
        List<String> list = new ArrayList<>();
        list.add(pkg);
        if (recent != null && !recent.isEmpty()) {
            for (String p : recent.split(",")) {
                if (!p.equals(pkg) && !p.isEmpty() && list.size() < 12) list.add(p);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(list.get(i));
        }
        sp.edit().putString("recent_packages", sb.toString()).apply();
    }

    public List<String> getRecentPackages() {
        String recent = sp.getString("recent_packages", "");
        if (recent == null || recent.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(recent.split(",")));
    }

    // ---- BACKUP & RESTORE ----
    public String exportJson() {
        try {
            JSONObject obj = new JSONObject();
            Map<String, ?> all = sp.getAll();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                Object v = e.getValue();
                if (v instanceof Set) {
                    JSONArray arr = new JSONArray();
                    for (Object item : (Set<?>) v) arr.put(String.valueOf(item));
                    obj.put(e.getKey(), arr);
                } else {
                    obj.put(e.getKey(), v);
                }
            }
            return obj.toString(2);
        } catch (Exception ex) {
            return "{}";
        }
    }

    public boolean importJson(String json) {
        try {
            JSONObject obj = new JSONObject(json);
            SharedPreferences.Editor ed = sp.edit();
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                Object v = obj.get(k);
                if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
                else if (v instanceof Integer) ed.putInt(k, (Integer) v);
                else if (v instanceof Long) ed.putLong(k, (Long) v);
                else if (v instanceof Double) ed.putFloat(k, ((Double) v).floatValue());
                else if (v instanceof String) ed.putString(k, (String) v);
                else if (v instanceof JSONArray) {
                    JSONArray arr = (JSONArray) v;
                    Set<String> s = new HashSet<>();
                    for (int i = 0; i < arr.length(); i++) s.add(arr.optString(i));
                    ed.putStringSet(k, s);
                }
            }
            ed.apply();
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    public void resetAll() {
        sp.edit().clear().apply();
    }
}
