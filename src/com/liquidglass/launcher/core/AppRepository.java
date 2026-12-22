package com.liquidglass.launcher.core;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Loads installed apps off the UI thread, maps popular apps to crisp animated
 * monochrome glass glyphs, and extracts clean white silhouettes for any other app.
 */
public final class AppRepository {
    public interface Callback {
        void onAppsLoaded(List<AppInfo> allApps, List<AppInfo> dockApps, List<AppInfo> gridApps);
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<String, String> GLYPH_MAP = new HashMap<>();

    static {
        // Communication / Dock
        GLYPH_MAP.put("whatsapp", "whatsapp");
        GLYPH_MAP.put("dialer", "phone");
        GLYPH_MAP.put("phone", "phone");
        GLYPH_MAP.put("telecom", "phone");
        GLYPH_MAP.put("contacts", "contacts");
        GLYPH_MAP.put("messaging", "messages");
        GLYPH_MAP.put("mms", "messages");
        GLYPH_MAP.put("sms", "messages");
        GLYPH_MAP.put("telegram", "telegram");
        GLYPH_MAP.put("messenger", "messages");
        GLYPH_MAP.put("discord", "chat");
        GLYPH_MAP.put("signal", "messages");

        // Social & Media
        GLYPH_MAP.put("instagram", "instagram");
        GLYPH_MAP.put("youtube", "youtube");
        GLYPH_MAP.put("music", "music");
        GLYPH_MAP.put("spotify", "music");
        GLYPH_MAP.put("mxtech", "play");
        GLYPH_MAP.put("vlc", "play");
        GLYPH_MAP.put("video", "play");
        GLYPH_MAP.put("netflix", "play");
        GLYPH_MAP.put("hotstar", "play");

        // Google & Core Apps
        GLYPH_MAP.put("photos", "photos");
        GLYPH_MAP.put("gallery", "photos");
        GLYPH_MAP.put("maps", "maps");
        GLYPH_MAP.put("camera", "camera");
        GLYPH_MAP.put("chrome", "chrome");
        GLYPH_MAP.put("browser", "chrome");
        GLYPH_MAP.put("calendar", "calendar");
        GLYPH_MAP.put("calculator", "calculator");
        GLYPH_MAP.put("vending", "playstore");
        GLYPH_MAP.put("playstore", "playstore");
        GLYPH_MAP.put("deskclock", "clock");
        GLYPH_MAP.put("clock", "clock");
        GLYPH_MAP.put("alarm", "clock");
        GLYPH_MAP.put("gmail", "mail");
        GLYPH_MAP.put("mail", "mail");
        GLYPH_MAP.put("settings", "settings");
        GLYPH_MAP.put("bard", "gemini");
        GLYPH_MAP.put("gemini", "gemini");
        GLYPH_MAP.put("openai", "gemini");

        // Files & Finance
        GLYPH_MAP.put("zarchiver", "archive");
        GLYPH_MAP.put("files", "files");
        GLYPH_MAP.put("documentsui", "files");
        GLYPH_MAP.put("filemanager", "files");
        GLYPH_MAP.put("phonepe", "rupee");
        GLYPH_MAP.put("paytm", "rupee");
        GLYPH_MAP.put("paisa", "rupee");
        GLYPH_MAP.put("gpay", "rupee");
        GLYPH_MAP.put("upi", "rupee");
        GLYPH_MAP.put("notes", "notes");
        GLYPH_MAP.put("keep", "notes");
        GLYPH_MAP.put("weather", "weather");
        GLYPH_MAP.put("antigravity", "antigravity");
        GLYPH_MAP.put("liquidglass", "liquidglass");
    }

    private AppRepository() {}

    public static void loadAsync(final Context ctx, final Callback cb) {
        final Context appCtx = ctx.getApplicationContext();
        EXEC.execute(() -> {
            PackageManager pm = appCtx.getPackageManager();
            Prefs prefs = Prefs.get(appCtx);
            Set<String> hidden = prefs.getHiddenPackages();

            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);

            List<AppInfo> all = new ArrayList<>();
            Map<String, AppInfo> byPkg = new HashMap<>();
            String myPkg = appCtx.getPackageName();

            for (ResolveInfo ri : resolved) {
                String pkg = ri.activityInfo.packageName;
                String cls = ri.activityInfo.name;
                if (pkg.equals(myPkg)) continue; // Add our clean LiquidGlass Settings entry below

                String label = String.valueOf(ri.loadLabel(pm)).trim();
                String glyph = matchGlyph(pkg, label);
                String cat = classifyCategory(pkg, label, glyph);
                AppInfo info = new AppInfo(label, pkg, cls, glyph, cat, false);

                try {
                    Drawable d = ri.loadIcon(pm);
                    info.origIcon = renderIconBitmap(d, 128);
                    if ("auto".equals(glyph)) {
                        info.monoIcon = extractMonochromeGlassGlyph(d, info.origIcon, 128);
                    }
                } catch (Throwable ignored) {}

                all.add(info);
                if (!byPkg.containsKey(pkg)) byPkg.put(pkg, info);
            }

            // Always include LiquidGlass Settings tile (matches Photo 2's LiquidGlass icon!)
            AppInfo settingsTile = new AppInfo(
                    "LiquidGlass",
                    myPkg,
                    "com.liquidglass.launcher.ui.SettingsActivity",
                    "liquidglass",
                    "Tools",
                    true
            );
            all.add(settingsTile);

            // Sort alphabetically (natural locale order)
            final Collator collator = Collator.getInstance(Locale.getDefault());
            collator.setStrength(Collator.PRIMARY);
            Collections.sort(all, (a, b) -> {
                if (a.isInternal && !b.isInternal) return 1;
                if (!a.isInternal && b.isInternal) return -1;
                return collator.compare(a.label, b.label);
            });

            // Resolve Dock slots (4 by default: Phone, WhatsApp, Contacts, Messages)
            int dockCount = prefs.dockSlotCount();
            List<String> savedDock = prefs.getDockPackages();
            List<AppInfo> dock = new ArrayList<>();
            if (!savedDock.isEmpty()) {
                for (String pkg : savedDock) {
                    AppInfo a = byPkg.get(pkg);
                    if (a != null && dock.size() < dockCount) dock.add(a);
                }
            }
            if (dock.size() < dockCount) {
                String[] preferredGlyphs = {"phone", "whatsapp", "contacts", "messages", "chrome", "camera"};
                for (String pg : preferredGlyphs) {
                    if (dock.size() >= dockCount) break;
                    for (AppInfo a : all) {
                        if (pg.equals(a.glyphKey) && !dock.contains(a) && !hidden.contains(a.packageName)) {
                            dock.add(a);
                            break;
                        }
                    }
                }
            }
            for (AppInfo a : all) {
                if (dock.size() >= dockCount) break;
                if (!dock.contains(a) && !hidden.contains(a.packageName)) dock.add(a);
            }

            // Build Grid list (all non-hidden, non-dock apps)
            List<AppInfo> grid = new ArrayList<>();
            for (AppInfo a : all) {
                if (!hidden.contains(a.packageName) && !dock.contains(a)) {
                    grid.add(a);
                }
            }

            MAIN.post(() -> cb.onAppsLoaded(all, dock, grid));
        });
    }

    private static String matchGlyph(String pkg, String label) {
        String p = pkg.toLowerCase(Locale.ROOT);
        String l = label.toLowerCase(Locale.ROOT);
        // Priority exact matches first
        if (p.contains("whatsapp")) return "whatsapp";
        if (p.contains("telegram") || l.equals("telegram")) return "telegram";
        if (p.contains("instagram") || l.equals("instagram")) return "instagram";
        if (p.contains("youtube") || l.equals("youtube")) return "youtube";
        if (p.contains("phonepe") || l.contains("phonepe")) return "rupee";
        if (p.contains("zarchiver") || l.contains("zarchiver")) return "archive";
        if (p.contains("mxtech") || l.contains("mx player")) return "play";
        if (p.contains("bard") || l.contains("gemini")) return "gemini";
        if (p.contains("maps") || l.equals("maps")) return "maps";
        if (p.contains("photos") || l.equals("photos")) return "photos";
        if (p.contains("camera") || l.equals("camera")) return "camera";
        if (p.contains("chrome") || l.equals("chrome")) return "chrome";
        if (p.contains("vending") || l.contains("play store")) return "playstore";
        if (p.contains("calendar") || l.equals("calendar")) return "calendar";
        if (p.contains("calculator") || l.equals("calculator")) return "calculator";
        if (p.contains("deskclock") || l.equals("clock")) return "clock";
        if (p.contains("contacts") || l.equals("contacts")) return "contacts";
        if (p.contains("dialer") || l.equals("phone")) return "phone";
        if (p.contains("messaging") || l.equals("messages") || l.equals("messaging")) return "messages";
        if (p.contains("otomusic") || l.contains("music")) return "music";
        if (p.contains("antigravity")) return "antigravity";

        for (Map.Entry<String, String> e : GLYPH_MAP.entrySet()) {
            if (p.contains(e.getKey()) || l.contains(e.getKey())) return e.getValue();
        }
        return "auto";
    }

    private static String classifyCategory(String pkg, String label, String glyph) {
        String p = pkg.toLowerCase(Locale.ROOT);
        if (glyph.equals("whatsapp") || glyph.equals("telegram") || glyph.equals("instagram")
                || glyph.equals("messages") || glyph.equals("contacts") || glyph.equals("phone")
                || glyph.equals("chat") || glyph.equals("mail")) return "Social";
        if (glyph.equals("youtube") || glyph.equals("music") || glyph.equals("play")
                || glyph.equals("photos") || glyph.equals("camera")) return "Media";
        if (glyph.equals("rupee") || p.contains("bank") || p.contains("pay")) return "Finance";
        if (p.contains("game") || p.contains("unity") || p.contains("supercell")) return "Games";
        if (p.contains("google")) return "Google";
        return "Tools";
    }

    private static Bitmap renderIconBitmap(Drawable d, int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        d.setBounds(0, 0, size, size);
        d.draw(c);
        return bmp;
    }

    /**
     * Generates a crisp white frosted monochrome glyph for arbitrary installed apps
     * by extracting foreground shapes from AdaptiveIconDrawable or luminance-contrast edges.
     */
    private static Bitmap extractMonochromeGlassGlyph(Drawable d, Bitmap fallback, int size) {
        try {
            Bitmap source = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && d instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable ad = (AdaptiveIconDrawable) d;
                Drawable fg = null;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    fg = ad.getMonochrome();
                }
                boolean isMono = (fg != null);
                if (fg == null) fg = ad.getForeground();
                if (fg != null) {
                    source = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(source);
                    int pad = -size / 6;
                    fg.setBounds(pad, pad, size - pad, size - pad);
                    fg.draw(c);
                    if (isMono) {
                        // Already clean monochrome mask! Tint pure translucent white
                        int[] px = new int[size * size];
                        source.getPixels(px, 0, size, 0, 0, size, size);
                        for (int i = 0; i < px.length; i++) {
                            int a = (px[i] >>> 24) & 0xFF;
                            px[i] = (a << 24) | 0x00FFFFFF;
                        }
                        source.setPixels(px, 0, size, 0, 0, size, size);
                        return source;
                    }
                }
            }
            if (source == null) source = fallback;
            if (source == null) return null;

            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            int[] px = new int[size * size];
            int[] res = new int[size * size];
            source.getPixels(px, 0, size, 0, 0, size, size);

            // Detect background average luminance near edges
            long sumLum = 0; int count = 0;
            int step = Math.max(1, size / 16);
            for (int x = 0; x < size; x += step) {
                int p1 = px[x + step * size];
                int p2 = px[x + (size - 1 - step) * size];
                if ((p1 >>> 24) > 100) { sumLum += lum(p1); count++; }
                if ((p2 >>> 24) > 100) { sumLum += lum(p2); count++; }
            }
            float avgBgLum = count > 0 ? (float) sumLum / count : 128f;
            boolean hasTransparentEdges = count < 10;

            float cx = size * 0.5f, cy = size * 0.5f, maxR = size * 0.44f;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int idx = y * size + x;
                    int p = px[idx];
                    int a = (p >>> 24) & 0xFF;
                    float dx = x - cx, dy = y - cy;
                    if (dx * dx + dy * dy > maxR * maxR) {
                        res[idx] = 0;
                        continue;
                    }
                    if (hasTransparentEdges) {
                        // Keep alpha shape directly, crisp bright white
                        int outA = (int) Math.min(255, a * (0.65f + 0.35f * (lum(p) / 255f)));
                        res[idx] = (outA << 24) | 0x00FFFFFF;
                    } else {
                        // Contrast distance from background color -> crisp silhouette glyph
                        float diff = Math.abs(lum(p) - avgBgLum);
                        if (diff > 34f && a > 80) {
                            int outA = (int) Math.min(245, (diff - 26f) * 3.1f);
                            res[idx] = (outA << 24) | 0x00FFFFFF;
                        } else {
                            // Subtle Sobel-like edge contour
                            int pR = x + 1 < size ? px[idx + 1] : p;
                            int pD = y + 1 < size ? px[idx + size] : p;
                            float edge = Math.abs(lum(p) - lum(pR)) + Math.abs(lum(p) - lum(pD));
                            if (edge > 38f && a > 80) {
                                int outA = (int) Math.min(230, edge * 2.2f);
                                res[idx] = (outA << 24) | 0x00FFFFFF;
                            } else {
                                res[idx] = 0;
                            }
                        }
                    }
                }
            }
            out.setPixels(res, 0, size, 0, 0, size, size);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private static float lum(int p) {
        int r = (p >> 16) & 0xFF;
        int g = (p >> 8) & 0xFF;
        int b = p & 0xFF;
        return 0.299f * r + 0.587f * g + 0.114f * b;
    }
}
