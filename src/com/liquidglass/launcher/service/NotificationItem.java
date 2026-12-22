package com.liquidglass.launcher.service;

import android.app.PendingIntent;
import android.graphics.Bitmap;

/**
 * Model representing a live Android notification or Now Playing media item
 * rendered inside Liquid Glass banners, Notification Center, Lockscreen & Widgets pill.
 */
public final class NotificationItem {
    public final String key;
    public final String packageName;
    public final String appName;
    public final String title;
    public final String text;
    public final long postTime;
    public final boolean isMedia;
    public final Bitmap icon;
    public final PendingIntent contentIntent;

    public NotificationItem(String key, String packageName, String appName,
                            String title, String text, long postTime,
                            boolean isMedia, Bitmap icon, PendingIntent contentIntent) {
        this.key = key;
        this.packageName = packageName;
        this.appName = appName;
        this.title = title;
        this.text = text;
        this.postTime = postTime;
        this.isMedia = isMedia;
        this.icon = icon;
        this.contentIntent = contentIntent;
    }

    public String ageLabel() {
        long diffMin = Math.max(0, (System.currentTimeMillis() - postTime) / 60000L);
        if (diffMin < 1) return "now";
        if (diffMin < 60) return diffMin + "m";
        long hrs = diffMin / 60;
        if (hrs < 24) return hrs + "h";
        return (hrs / 24) + "d";
    }
}
