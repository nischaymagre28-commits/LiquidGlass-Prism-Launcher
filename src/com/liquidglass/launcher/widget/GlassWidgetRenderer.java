package com.liquidglass.launcher.widget;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;

import com.liquidglass.launcher.core.Prefs;
import com.liquidglass.launcher.core.WallpaperEngine;
import com.liquidglass.launcher.glass.AnimatedGlyphs;
import com.liquidglass.launcher.glass.GlassRenderer;
import com.liquidglass.launcher.service.LiquidNotificationService;
import com.liquidglass.launcher.service.NotificationItem;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Renders the Liquid Glass Widgets Page matching Photo 3 pixel-for-pixel:
 * - Circular '+' Liquid Glass button + centered "Widgets" header
 * - Liquid Glass Media / Notification Pill Card
 * - Large Frosted Refractive Analog Clock Card (bold 1-12 numerals, tick marks, thick black hands, red second hand)
 * - Wide Refractive Calendar Card (bold uppercase month, year pill badge, Sun-Sat grid, accent today circle)
 * - Plus optional Battery & Storage, Quick Toggles, and Custom Note glass cards!
 */
public final class GlassWidgetRenderer {
    public final RectF plusBtnRect = new RectF();
    public final RectF mediaRect = new RectF();
    public final RectF clockRect = new RectF();
    public final RectF calendarRect = new RectF();
    public final RectF batteryRect = new RectF();
    public final RectF togglesRect = new RectF();
    public final RectF noteRect = new RectF();
    public final RectF[] toggleBtns = new RectF[]{new RectF(), new RectF(), new RectF(), new RectF()};

    public int calendarMonthOffset = 0;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Calendar cal = Calendar.getInstance();
    private final SimpleDateFormat monthFmt = new SimpleDateFormat("MMMM", Locale.getDefault());

    public GlassWidgetRenderer() {
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeCap(Paint.Cap.ROUND);
        txt.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
    }

    public float drawWidgetsPage(Canvas c, Context ctx, WallpaperEngine wp, Prefs prefs,
                                 GlassRenderer glass, int viewW, int viewH, float scrollY,
                                 float topInset, float pageOffsetX,
                                 float parallaxX, float parallaxY, float tiltAngle,
                                 boolean torchOn, float alphaMul) {
        // Clear hitboxes for hidden widgets
        mediaRect.setEmpty();
        clockRect.setEmpty();
        calendarRect.setEmpty();
        batteryRect.setEmpty();
        togglesRect.setEmpty();
        noteRect.setEmpty();

        float pad = viewW * 0.068f;
        float contentW = viewW - pad * 2f;
        float y = topInset + viewH * 0.028f - scrollY;

        // Top Bar: '+' glass circular button (left) + centered "Widgets" label (Photo 3!)
        float btnR = viewW * 0.060f;
        float btnCx = viewW * 0.045f + btnR;
        float btnCy = topInset + viewH * 0.042f;
        plusBtnRect.set(btnCx - btnR, btnCy - btnR, btnCx + btnR, btnCy + btnR);
        glass.drawGlassBubble(c, wp, prefs, btnCx, btnCy, btnR,
                btnCx + pageOffsetX, btnCy, parallaxX, parallaxY,
                Prefs.SHAPE_CIRCLE, tiltAngle, -1f, alphaMul);
        AnimatedGlyphs.drawUtilityGlyph(c, "plus", btnCx, btnCy, btnR * 1.35f, Color.WHITE, alphaMul);

        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        txt.setTextSize(viewW * 0.056f);
        txt.setColor(Color.argb((int) (240 * alphaMul), 255, 255, 255));
        txt.setShadowLayer(12f, 0, 2f, Color.argb((int) (105 * alphaMul), 0, 0, 0));
        c.drawText("Widgets", viewW * 0.5f, btnCy + viewW * 0.019f, txt);
        txt.clearShadowLayer();

        y = btnCy + btnR + viewH * 0.042f - scrollY;

        // 1. Liquid Glass Media / Notification Pill Widget (Photo 3!)
        if (prefs.showWidgetMedia()) {
            float h = viewH * 0.088f;
            mediaRect.set(pad, y, pad + contentW, y + h);
            glass.drawGlassCard(c, wp, prefs, mediaRect, h * 0.5f,
                    pageOffsetX, 0, parallaxX, parallaxY, tiltAngle, true, 0.24f, alphaMul);
            drawMediaPillContent(c, mediaRect, alphaMul);
            y += h + viewH * 0.030f;
        }

        // 2. Large Liquid Glass Analog Clock Card (Photo 3!)
        if (prefs.showWidgetClock()) {
            float size = Math.min(contentW, viewW * 0.86f);
            float cl = (viewW - size) * 0.5f;
            clockRect.set(cl, y, cl + size, y + size);
            glass.drawGlassCard(c, wp, prefs, clockRect, size * 0.145f,
                    pageOffsetX, 0, parallaxX, parallaxY, tiltAngle, true, 0.16f, alphaMul);
            drawAnalogClockContent(c, clockRect, prefs.smoothSweepSecondHand(), alphaMul);

            txt.setTextAlign(Paint.Align.CENTER);
            txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            txt.setTextSize(viewW * 0.035f);
            txt.setColor(Color.argb((int) (240 * alphaMul), 255, 255, 255));
            txt.setShadowLayer(8f, 0, 2f, Color.argb((int) (135 * alphaMul), 0, 0, 0));
            c.drawText("Clock", viewW * 0.5f, y + size + viewH * 0.028f, txt);
            txt.clearShadowLayer();
            y += size + viewH * 0.048f;
        }

        // 3. Wide Liquid Glass Calendar Card (Photo 3!)
        if (prefs.showWidgetCalendar()) {
            float h = contentW * 0.56f;
            calendarRect.set(pad, y, pad + contentW, y + h);
            glass.drawGlassCard(c, wp, prefs, calendarRect, h * 0.20f,
                    pageOffsetX, 0, parallaxX, parallaxY, tiltAngle, true, 0.14f, alphaMul);
            drawCalendarContent(c, calendarRect, prefs.accentColor(), alphaMul);

            txt.setTextAlign(Paint.Align.CENTER);
            txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            txt.setTextSize(viewW * 0.035f);
            txt.setColor(Color.argb((int) (240 * alphaMul), 255, 255, 255));
            txt.setShadowLayer(8f, 0, 2f, Color.argb((int) (135 * alphaMul), 0, 0, 0));
            c.drawText("Calendar", viewW * 0.5f, y + h + viewH * 0.028f, txt);
            txt.clearShadowLayer();
            y += h + viewH * 0.048f;
        }

        // 4. Optional Battery & Storage Glass Card
        if (prefs.showWidgetBattery()) {
            float h = viewH * 0.125f;
            batteryRect.set(pad, y, pad + contentW, y + h);
            glass.drawGlassCard(c, wp, prefs, batteryRect, h * 0.28f,
                    pageOffsetX, 0, parallaxX, parallaxY, tiltAngle, true, 0.20f, alphaMul);
            drawBatteryContent(c, ctx, batteryRect, prefs.accentColor(), alphaMul);
            y += h + viewH * 0.028f;
        }

        // 5. Optional Quick Glass Toggles Pill
        if (prefs.showWidgetToggles()) {
            float h = viewH * 0.105f;
            togglesRect.set(pad, y, pad + contentW, y + h);
            glass.drawGlassCard(c, wp, prefs, togglesRect, h * 0.36f,
                    pageOffsetX, 0, parallaxX, parallaxY, tiltAngle, true, 0.20f, alphaMul);
            drawQuickTogglesContent(c, wp, prefs, glass, togglesRect, pageOffsetX, parallaxX, parallaxY, tiltAngle, torchOn, alphaMul);
            y += h + viewH * 0.028f;
        }

        // 6. Optional Custom Note Glass Card
        if (prefs.showWidgetNote()) {
            float h = viewH * 0.115f;
            noteRect.set(pad, y, pad + contentW, y + h);
            glass.drawGlassCard(c, wp, prefs, noteRect, h * 0.26f,
                    pageOffsetX, 0, parallaxX, parallaxY, tiltAngle, true, 0.18f, alphaMul);
            drawNoteContent(c, noteRect, prefs.customNoteText(), alphaMul);
            y += h + viewH * 0.028f;
        }

        return Math.max(0f, (y + scrollY) - viewH + viewH * 0.12f);
    }

    private void drawMediaPillContent(Canvas c, RectF r, float alphaMul) {
        NotificationItem item = LiquidNotificationService.getPrimaryMediaOrLatest();
        float h = r.height();
        float icR = h * 0.36f;
        float icCx = r.left + h * 0.50f;
        float icCy = r.centerY();

        if (item != null && item.icon != null && !item.icon.isRecycled()) {
            p.setAlpha((int) (255 * alphaMul));
            rf.set(icCx - icR, icCy - icR, icCx + icR, icCy + icR);
            c.drawBitmap(item.icon, null, rf, p);
        } else {
            // Crisp vibrant circular music/notification badge matching Photo 3's Oto Music pill!
            p.setColor(Color.argb((int) (245 * alphaMul), 25, 118, 255));
            c.drawCircle(icCx, icCy, icR, p);
            AnimatedGlyphs.drawUtilityGlyph(c, item == null ? "music" : "bell", icCx, icCy, icR * 1.45f, Color.WHITE, alphaMul);
        }

        float tx = icCx + icR + h * 0.20f;
        float maxW = r.right - tx - h * 0.32f;
        txt.setTextAlign(Paint.Align.LEFT);

        String sub = item != null ? (item.appName + " · " + item.ageLabel()) : "LiquidGlass · Ready";
        String title = item != null ? item.title : "Notifications & Media Pill";
        String body = item != null ? item.text : "Tap to enable Notification Access";

        txt.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        txt.setTextSize(h * 0.175f);
        txt.setColor(Color.argb((int) (210 * alphaMul), 22, 26, 32));
        c.drawText(ellipsize(sub, maxW), tx, r.top + h * 0.31f, txt);

        txt.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        txt.setTextSize(h * 0.22f);
        txt.setColor(Color.argb((int) (245 * alphaMul), 12, 16, 20));
        c.drawText(ellipsize(title, maxW), tx, r.top + h * 0.56f, txt);

        txt.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        txt.setTextSize(h * 0.178f);
        txt.setColor(Color.argb((int) (200 * alphaMul), 28, 32, 38));
        c.drawText(ellipsize(body, maxW), tx, r.top + h * 0.79f, txt);
    }

    private void drawAnalogClockContent(Canvas c, RectF r, boolean smoothSweep, float alphaMul) {
        float cx = r.centerX(), cy = r.centerY();
        float dialR = r.width() * 0.445f;

        // Inner circular frosted white dial matching Photo 3!
        p.setColor(Color.argb((int) (135 * alphaMul), 235, 240, 246));
        c.drawCircle(cx, cy, dialR, p);

        // 60 minute dots + 12 bold hour ticks
        for (int i = 0; i < 60; i++) {
            double ang = Math.toRadians(i * 6 - 90);
            float cos = (float) Math.cos(ang), sin = (float) Math.sin(ang);
            if (i % 5 == 0) {
                s.setColor(Color.argb((int) (235 * alphaMul), 14, 16, 20));
                s.setStrokeWidth(Math.max(3f, dialR * 0.022f));
                c.drawLine(cx + cos * dialR * 0.89f, cy + sin * dialR * 0.89f,
                        cx + cos * dialR * 0.96f, cy + sin * dialR * 0.96f, s);
            } else {
                p.setColor(Color.argb((int) (195 * alphaMul), 28, 32, 38));
                c.drawCircle(cx + cos * dialR * 0.925f, cy + sin * dialR * 0.925f, Math.max(1.8f, dialR * 0.010f), p);
            }
        }

        // Bold numerals 1–12
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        txt.setTextSize(dialR * 0.165f);
        txt.setColor(Color.argb((int) (245 * alphaMul), 12, 14, 18));
        Paint.FontMetrics fm = txt.getFontMetrics();
        float txtOff = -(fm.ascent + fm.descent) * 0.5f;
        for (int h = 1; h <= 12; h++) {
            double ang = Math.toRadians(h * 30 - 90);
            float nx = cx + (float) Math.cos(ang) * dialR * 0.745f;
            float ny = cy + (float) Math.sin(ang) * dialR * 0.745f + txtOff;
            c.drawText(String.valueOf(h), nx, ny, txt);
        }

        // Live time hands
        cal.setTimeInMillis(System.currentTimeMillis());
        float sec = cal.get(Calendar.SECOND) + (smoothSweep ? cal.get(Calendar.MILLISECOND) / 1000f : 0f);
        float min = cal.get(Calendar.MINUTE) + sec / 60f;
        float hr = (cal.get(Calendar.HOUR) + min / 60f) * 30f;

        // Rounded thick black hour hand (Photo 3!)
        s.setColor(Color.argb((int) (250 * alphaMul), 12, 12, 16));
        c.save();
        c.translate(cx, cy);
        c.rotate(hr);
        s.setStrokeWidth(dialR * 0.048f);
        c.drawLine(0, 0, 0, -dialR * 0.16f, s);
        s.setStrokeWidth(dialR * 0.105f);
        c.drawLine(0, -dialR * 0.18f, 0, -dialR * 0.48f, s);
        c.restore();

        // Rounded thick black minute hand (Photo 3!)
        c.save();
        c.translate(cx, cy);
        c.rotate(min * 6f);
        s.setStrokeWidth(dialR * 0.040f);
        c.drawLine(0, 0, 0, -dialR * 0.20f, s);
        s.setStrokeWidth(dialR * 0.088f);
        c.drawLine(0, -dialR * 0.22f, 0, -dialR * 0.80f, s);
        c.restore();

        // Vibrant red sweeping second hand + hollow red center pin (Photo 3!)
        c.save();
        c.translate(cx, cy);
        c.rotate(sec * 6f);
        s.setColor(Color.argb((int) (255 * alphaMul), 255, 18, 18));
        s.setStrokeWidth(Math.max(3f, dialR * 0.022f));
        c.drawLine(0, dialR * 0.18f, 0, -dialR * 0.88f, s);
        c.restore();

        p.setColor(Color.argb((int) (255 * alphaMul), 255, 18, 18));
        c.drawCircle(cx, cy, dialR * 0.068f, p);
        p.setColor(Color.argb((int) (255 * alphaMul), 255, 255, 255));
        c.drawCircle(cx, cy, dialR * 0.026f, p);
    }

    private void drawCalendarContent(Canvas c, RectF r, int accentColor, float alphaMul) {
        Calendar now = Calendar.getInstance();
        int todayY = now.get(Calendar.YEAR);
        int todayM = now.get(Calendar.MONTH);
        int todayD = now.get(Calendar.DAY_OF_MONTH);

        cal.setTimeInMillis(now.getTimeInMillis());
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.add(Calendar.MONTH, calendarMonthOffset);

        int viewY = cal.get(Calendar.YEAR);
        int viewM = cal.get(Calendar.MONTH);
        int firstDow = cal.get(Calendar.DAY_OF_WEEK) - 1; // 0=Sun..6=Sat
        int maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH);

        float padX = r.width() * 0.10f;
        float topY = r.top + r.height() * 0.16f;

        // Bold uppercase month name (Photo 3: DECEMBER)
        String monthTitle = monthFmt.format(cal.getTime()).toUpperCase(Locale.getDefault());
        txt.setTextAlign(Paint.Align.LEFT);
        txt.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        txt.setTextSize(r.height() * 0.095f);
        txt.setColor(Color.argb((int) (245 * alphaMul), 255, 255, 255));
        c.drawText(monthTitle, r.left + padX, topY, txt);

        // Year dark translucent pill badge (Photo 3: 2026)
        float pillW = r.width() * 0.145f;
        float pillH = r.height() * 0.105f;
        rf.set(r.right - padX - pillW, topY - pillH * 0.78f, r.right - padX, topY + pillH * 0.22f);
        p.setColor(Color.argb((int) (135 * alphaMul), 18, 20, 24));
        c.drawRoundRect(rf, pillH * 0.5f, pillH * 0.5f, p);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTextSize(r.height() * 0.056f);
        txt.setColor(Color.argb((int) (240 * alphaMul), 255, 255, 255));
        c.drawText(String.valueOf(viewY), rf.centerX(), rf.centerY() + r.height() * 0.020f, txt);

        // Weekday headers
        String[] days = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        float colW = (r.width() - padX * 2f) / 7f;
        float dowY = topY + r.height() * 0.115f;
        txt.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        txt.setTextSize(r.height() * 0.058f);
        for (int i = 0; i < 7; i++) {
            float cx = r.left + padX + colW * (i + 0.5f);
            txt.setColor(Color.argb((int) (235 * alphaMul), 255, 255, 255));
            c.drawText(days[i], cx, dowY, txt);
        }

        // Date grid
        txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        txt.setTextSize(r.height() * 0.064f);
        float gridTop = dowY + r.height() * 0.11f;
        float rowH = (r.bottom - r.height() * 0.09f - gridTop) / 5f;
        float todayR = Math.min(colW, rowH) * 0.44f;

        for (int d = 1; d <= maxDays; d++) {
            int slot = firstDow + (d - 1);
            int row = slot / 7;
            int col = slot % 7;
            float cx = r.left + padX + colW * (col + 0.5f);
            float cy = gridTop + row * rowH;

            boolean isToday = (viewY == todayY && viewM == todayM && d == todayD);
            if (isToday) {
                p.setColor(Color.argb((int) (245 * alphaMul), Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
                c.drawCircle(cx, cy - r.height() * 0.020f, todayR, p);
                txt.setColor(Color.argb((int) (255 * alphaMul), 255, 255, 255));
            } else {
                txt.setColor(Color.argb((int) (225 * alphaMul), 245, 248, 252));
            }
            c.drawText(String.valueOf(d), cx, cy, txt);
        }
    }

    private void drawBatteryContent(Canvas c, Context ctx, RectF r, int accent, float alphaMul) {
        int pct = 80;
        boolean charging = false;
        try {
            Intent bi = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bi != null) {
                int lv = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, 80);
                int sc = bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                pct = Math.round(lv * 100f / Math.max(1, sc));
                int st = bi.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                charging = (st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL);
            }
        } catch (Throwable ignored) {}

        long freeGb = 0, totalGb = 1;
        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            freeGb = sf.getAvailableBytes() / (1024L * 1024L * 1024L);
            totalGb = Math.max(1, sf.getTotalBytes() / (1024L * 1024L * 1024L));
        } catch (Throwable ignored) {}

        float ringCx = r.left + r.height() * 0.56f;
        float ringCy = r.centerY();
        float ringR = r.height() * 0.30f;

        s.setColor(Color.argb((int) (65 * alphaMul), 255, 255, 255));
        s.setStrokeWidth(ringR * 0.24f);
        c.drawCircle(ringCx, ringCy, ringR, s);
        s.setColor(Color.argb((int) (245 * alphaMul),
                charging ? 76 : Color.red(accent), charging ? 235 : Color.green(accent), charging ? 120 : Color.blue(accent)));
        rf.set(ringCx - ringR, ringCy - ringR, ringCx + ringR, ringCy + ringR);
        c.drawArc(rf, -90f, 360f * pct / 100f, false, s);

        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        txt.setTextSize(ringR * 0.62f);
        txt.setColor(Color.argb((int) (250 * alphaMul), 255, 255, 255));
        c.drawText(pct + "%", ringCx, ringCy + ringR * 0.22f, txt);

        float tx = ringCx + ringR + r.height() * 0.26f;
        txt.setTextAlign(Paint.Align.LEFT);
        txt.setTextSize(r.height() * 0.21f);
        c.drawText(charging ? "Battery · Charging" : "Device Battery", tx, r.centerY() - r.height() * 0.08f, txt);
        txt.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        txt.setTextSize(r.height() * 0.165f);
        txt.setColor(Color.argb((int) (210 * alphaMul), 230, 238, 248));
        c.drawText("Storage: " + freeGb + " GB free / " + totalGb + " GB", tx, r.centerY() + r.height() * 0.18f, txt);
    }

    private void drawQuickTogglesContent(Canvas c, WallpaperEngine wp, Prefs prefs, GlassRenderer glass,
                                         RectF r, float pageOffsetX, float parallaxX, float parallaxY,
                                         float tiltAngle, boolean torchOn, float alphaMul) {
        String[] icons = {"flashlight", "wifi", "bluetooth", "lock"};
        float slotW = r.width() / 4f;
        float btnR = Math.min(slotW, r.height()) * 0.34f;
        for (int i = 0; i < 4; i++) {
            float cx = r.left + slotW * (i + 0.5f);
            float cy = r.centerY();
            toggleBtns[i].set(cx - btnR, cy - btnR, cx + btnR, cy + btnR);
            glass.drawGlassBubble(c, wp, prefs, cx, cy, btnR,
                    cx + pageOffsetX, cy, parallaxX, parallaxY, Prefs.SHAPE_CIRCLE, tiltAngle, -1f, alphaMul);
            int iconCol = (i == 0 && torchOn) ? Color.parseColor("#FFE066") : Color.WHITE;
            AnimatedGlyphs.drawUtilityGlyph(c, icons[i], cx, cy, btnR * 1.25f, iconCol, alphaMul);
        }
    }

    private void drawNoteContent(Canvas c, RectF r, String note, float alphaMul) {
        txt.setTextAlign(Paint.Align.LEFT);
        txt.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        txt.setTextSize(r.height() * 0.18f);
        txt.setColor(Color.argb((int) (240 * alphaMul), 255, 255, 255));
        c.drawText("Glass Note", r.left + r.width() * 0.07f, r.top + r.height() * 0.34f, txt);

        txt.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        txt.setTextSize(r.height() * 0.17f);
        txt.setColor(Color.argb((int) (220 * alphaMul), 235, 244, 255));
        c.drawText(ellipsize(note, r.width() * 0.86f), r.left + r.width() * 0.07f, r.top + r.height() * 0.68f, txt);
    }

    private String ellipsize(String s, float maxW) {
        if (s == null) return "";
        if (txt.measureText(s) <= maxW) return s;
        int end = s.length();
        while (end > 1 && txt.measureText(s.substring(0, end) + "…") > maxW) end--;
        return s.substring(0, end) + "…";
    }
}
