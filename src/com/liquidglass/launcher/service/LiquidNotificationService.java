package com.liquidglass.launcher.service;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Real NotificationListenerService powering:
 * - Floating Liquid Glass Heads-Up Notification Banner
 * - Swipe-down Liquid Glass Notification Center
 * - Lockscreen Glass Notification Stack
 * - Widgets Page Media / Notification Pill
 * - App Icon Notification Badges & Counts
 */
public final class LiquidNotificationService extends NotificationListenerService {
    public interface Listener {
        void onNotificationsChanged(List<NotificationItem> items, Map<String, Integer> badges, NotificationItem latestBanner);
    }

    private static final List<NotificationItem> ITEMS = new ArrayList<>();
    private static final Map<String, Integer> BADGES = new HashMap<>();
    private static final List<Listener> LISTENERS = new ArrayList<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static LiquidNotificationService sInstance;

    public static void addListener(Listener l) {
        if (!LISTENERS.contains(l)) LISTENERS.add(l);
        l.onNotificationsChanged(getItems(), getBadges(), null);
    }

    public static void removeListener(Listener l) {
        LISTENERS.remove(l);
    }

    public static List<NotificationItem> getItems() {
        return new ArrayList<>(ITEMS);
    }

    public static Map<String, Integer> getBadges() {
        return new HashMap<>(BADGES);
    }

    public static NotificationItem getPrimaryMediaOrLatest() {
        for (NotificationItem it : ITEMS) {
            if (it.isMedia) return it;
        }
        return ITEMS.isEmpty() ? null : ITEMS.get(0);
    }

    public static boolean isPermissionGranted(Context ctx) {
        String flat = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        if (flat == null || flat.isEmpty()) return false;
        ComponentName me = new ComponentName(ctx, LiquidNotificationService.class);
        return flat.contains(me.flattenToString()) || flat.contains(me.flattenToShortString());
    }

    public static void openAccessSettings(Context ctx) {
        try {
            Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable ignored) {}
    }

    /**
     * Posts a realistic Liquid Glass test notification so users can instantly preview
     * the glass banner, notification center card, lockscreen stack & media pill.
     */
    public static void postSampleNotification(Context ctx) {
        NotificationItem sample = new NotificationItem(
                "sample_" + System.currentTimeMillis(),
                ctx.getPackageName(),
                "LiquidGlass",
                "Liquid Glass UI Active",
                "Smooth water-drop animations & depth clock enabled!",
                System.currentTimeMillis(),
                false,
                null,
                null
        );
        ITEMS.add(0, sample);
        if (ITEMS.size() > 25) ITEMS.remove(ITEMS.size() - 1);
        recomputeBadges();
        dispatch(sample);
    }

    public static void clearAllNotifications() {
        if (sInstance != null) {
            try { sInstance.cancelAllNotifications(); } catch (Throwable ignored) {}
        }
        ITEMS.clear();
        BADGES.clear();
        dispatch(null);
    }

    public static void dismissItem(String key) {
        if (sInstance != null && key != null && !key.startsWith("sample_")) {
            try { sInstance.cancelNotification(key); } catch (Throwable ignored) {}
        }
        for (int i = ITEMS.size() - 1; i >= 0; i--) {
            if (ITEMS.get(i).key.equals(key)) ITEMS.remove(i);
        }
        recomputeBadges();
        dispatch(null);
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        sInstance = this;
        refreshAll(null);
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        if (sInstance == this) sInstance = null;
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        NotificationItem item = buildItem(sbn);
        refreshAll(item);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        refreshAll(null);
    }

    private void refreshAll(NotificationItem latest) {
        try {
            StatusBarNotification[] active = getActiveNotifications();
            List<NotificationItem> next = new ArrayList<>();
            if (active != null) {
                for (StatusBarNotification sbn : active) {
                    NotificationItem it = buildItem(sbn);
                    if (it != null) next.add(it);
                }
            }
            Collections.sort(next, (a, b) -> Long.compare(b.postTime, a.postTime));
            ITEMS.clear();
            ITEMS.addAll(next);
            recomputeBadges();
            dispatch(latest);
        } catch (Throwable ignored) {}
    }

    private NotificationItem buildItem(StatusBarNotification sbn) {
        if (sbn == null) return null;
        Notification n = sbn.getNotification();
        if (n == null) return null;
        Bundle extras = n.extras;
        if (extras == null) return null;

        String title = charSeq(extras.getCharSequence(Notification.EXTRA_TITLE));
        String text = charSeq(extras.getCharSequence(Notification.EXTRA_TEXT));
        if (title.isEmpty() && text.isEmpty()) return null;

        String pkg = sbn.getPackageName();
        String appName = pkg;
        Bitmap icon = null;
        try {
            PackageManager pm = getPackageManager();
            appName = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
            Drawable d = pm.getApplicationIcon(pkg);
            icon = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(icon);
            d.setBounds(0, 0, 72, 72);
            d.draw(c);
        } catch (Throwable ignored) {}

        boolean isMedia = Notification.CATEGORY_TRANSPORT.equals(n.category)
                || extras.containsKey(Notification.EXTRA_MEDIA_SESSION);

        if (title.isEmpty()) title = appName;
        return new NotificationItem(
                sbn.getKey(),
                pkg,
                appName,
                title,
                text,
                sbn.getPostTime(),
                isMedia,
                icon,
                n.contentIntent
        );
    }

    private static String charSeq(CharSequence cs) {
        return cs == null ? "" : cs.toString().trim();
    }

    private static void recomputeBadges() {
        BADGES.clear();
        for (NotificationItem it : ITEMS) {
            if (it.isMedia) continue;
            Integer cur = BADGES.get(it.packageName);
            BADGES.put(it.packageName, cur == null ? 1 : cur + 1);
        }
    }

    private static void dispatch(final NotificationItem banner) {
        MAIN.post(() -> {
            List<NotificationItem> snap = getItems();
            Map<String, Integer> bSnap = getBadges();
            for (Listener l : new ArrayList<>(LISTENERS)) {
                l.onNotificationsChanged(snap, bSnap, banner);
            }
        });
    }
}
