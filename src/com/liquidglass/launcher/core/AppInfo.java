package com.liquidglass.launcher.core;

import android.content.ComponentName;
import android.graphics.Bitmap;

/**
 * Lightweight model for an installed launchable application.
 */
public final class AppInfo {
    public final String label;
    public final String packageName;
    public final String className;
    public final ComponentName component;
    public final String glyphKey;      // Matched animated vector glyph or "auto"
    public final String category;      // Social, Media, Tools, Google, System, Games, Finance
    public final boolean isInternal;   // e.g. LiquidGlass Settings shortcut
    public Bitmap origIcon;            // Cached small original bitmap
    public Bitmap monoIcon;            // Cached extracted white monochrome silhouette bitmap
    public int badgeCount;

    public AppInfo(String label, String packageName, String className,
                   String glyphKey, String category, boolean isInternal) {
        this.label = label;
        this.packageName = packageName;
        this.className = className;
        this.component = new ComponentName(packageName, className);
        this.glyphKey = glyphKey;
        this.category = category;
        this.isInternal = isInternal;
    }

    public String key() {
        return packageName + "/" + className;
    }
}
