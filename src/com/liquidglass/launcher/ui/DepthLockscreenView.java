package com.liquidglass.launcher.ui;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.view.MotionEvent;
import android.view.View;

import com.liquidglass.launcher.core.Prefs;
import com.liquidglass.launcher.core.WallpaperEngine;
import com.liquidglass.launcher.glass.AnimatedGlyphs;
import com.liquidglass.launcher.glass.GlassRenderer;
import com.liquidglass.launcher.glass.PrismaticClockRenderer;
import com.liquidglass.launcher.glass.WaterFxEngine;
import com.liquidglass.launcher.service.LiquidNotificationService;
import com.liquidglass.launcher.service.NotificationItem;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Full interactive Depth Lockscreen matching Photo 1!
 * - Behind-subject Prismatic Chromatic Glass Clock with real foreground depth cutout
 * - Live date & battery glass pill
 * - Floating Liquid Glass Notification Stack
 * - Flashlight & Camera glass bubbles
 * - Optional 4-digit Liquid Glass PIN Keypad
 * - Water-drop elastic Swipe-Up-to-Unlock!
 */
public final class DepthLockscreenView extends View {
    public interface Callbacks {
        void onUnlock();
        void onToggleTorch();
        void onOpenCamera();
        boolean isTorchOn();
    }

    private final WallpaperEngine wp;
    private final Prefs prefs;
    private final GlassRenderer glass;
    private final PrismaticClockRenderer clock;
    private final WaterFxEngine water = new WaterFxEngine();
    private final Callbacks cb;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Rect dst = new Rect();
    private final RectF flashRect = new RectF();
    private final RectF camRect = new RectF();
    private final RectF[] pinRects = new RectF[12];
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault());

    private float parallaxX, parallaxY, tiltAngle;
    private float dragOffsetY = 0f;
    private float startY = 0f;
    private boolean dragging = false;
    private boolean showPin = false;
    private String enteredPin = "";
    private String pinError = "";
    private long lastFrameNs = System.nanoTime();
    private float animTime = 0f;

    public DepthLockscreenView(Context ctx, WallpaperEngine wp, Prefs prefs,
                               GlassRenderer glass, PrismaticClockRenderer clock, Callbacks cb) {
        super(ctx);
        this.wp = wp;
        this.prefs = prefs;
        this.glass = glass;
        this.clock = clock;
        this.cb = cb;
        for (int i = 0; i < 12; i++) pinRects[i] = new RectF();
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    public void setParallax(float px, float py, float tilt) {
        this.parallaxX = px;
        this.parallaxY = py;
        this.tiltAngle = tilt;
    }

    public void resetState() {
        dragOffsetY = 0f;
        dragging = false;
        showPin = false;
        enteredPin = "";
        pinError = "";
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameNs) / 1e9f));
        lastFrameNs = now;
        animTime += dt;
        water.update(dt, w, h, prefs);

        wp.ensureLoaded(w, h, prefs);
        float progress = Math.min(1f, Math.max(0f, -dragOffsetY / (h * 0.42f)));
        float alpha = 1f - progress * 0.85f;

        c.save();
        c.translate(0, dragOffsetY * 0.45f);

        // 1. Sharp Wallpaper Background with 3D Parallax
        Bitmap bg = wp.getSharpBg();
        if (bg != null && !bg.isRecycled()) {
            int ox = -wp.getPadX() + Math.round(parallaxX);
            int oy = -wp.getPadY() + Math.round(parallaxY);
            dst.set(ox, oy, ox + w + wp.getPadX() * 2, oy + h + wp.getPadY() * 2);
            p.setAlpha((int) (255 * alpha));
            c.drawBitmap(bg, null, dst, p);
        }

        // 2. Date & Battery glass pill above clock
        float topY = h * 0.088f;
        String dateText = dateFmt.format(new Date()) + "  ·  " + readBatteryPct() + "%";
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        txt.setTextSize(w * 0.036f);
        float pillW = txt.measureText(dateText) + w * 0.10f;
        float pillH = h * 0.040f;
        rf.set((w - pillW) * 0.5f, topY - pillH * 0.5f, (w + pillW) * 0.5f, topY + pillH * 0.5f);
        glass.drawGlassCard(c, wp, prefs, rf, pillH * 0.5f, 0, 0, parallaxX, parallaxY, tiltAngle, false, 0.22f, alpha);
        txt.setColor(Color.argb((int) (245 * alpha), 255, 255, 255));
        txt.setShadowLayer(6f, 0, 1.5f, Color.argb((int) (130 * alpha), 0, 0, 0));
        c.drawText(dateText, w * 0.5f, rf.centerY() + w * 0.012f, txt);
        txt.clearShadowLayer();

        // 3. HUGE Prismatic Depth Clock (behind foreground subject mask!)
        int depthMode = prefs.clockDepthMode();
        if (depthMode != Prefs.DEPTH_FRONT) {
            clock.drawClock(c, wp, prefs, glass, w, h, parallaxX * 0.65f, parallaxY * 0.65f,
                    tiltAngle, animTime, prefs.lockscreenClockStyle(), false, alpha);
        }

        // 4. Foreground Subject Cutout Mask (creates REAL Depth Effect!)
        Bitmap fg = wp.getForegroundCutout();
        if (fg != null && !fg.isRecycled() && depthMode != Prefs.DEPTH_FRONT) {
            int ox = -wp.getPadX() + Math.round(parallaxX * 1.45f);
            int oy = -wp.getPadY() + Math.round(parallaxY * 1.45f);
            dst.set(ox, oy, ox + w + wp.getPadX() * 2, oy + h + wp.getPadY() * 2);
            p.setAlpha((int) (255 * alpha));
            c.drawBitmap(fg, null, dst, p);
        }

        if (depthMode == Prefs.DEPTH_FRONT) {
            clock.drawClock(c, wp, prefs, glass, w, h, parallaxX * 0.65f, parallaxY * 0.65f,
                    tiltAngle, animTime, prefs.lockscreenClockStyle(), false, alpha);
        }

        if (showPin) {
            drawPinOverlay(c, w, h, alpha);
        } else {
            // 5. Floating Liquid Glass Notification Stack
            if (prefs.lockscreenNotifs()) {
                List<NotificationItem> items = LiquidNotificationService.getItems();
                float ny = h * 0.58f;
                int max = Math.min(3, items.size());
                for (int i = 0; i < max; i++) {
                    NotificationItem it = items.get(i);
                    float ch = h * 0.078f;
                    rf.set(w * 0.06f, ny, w * 0.94f, ny + ch);
                    glass.drawGlassCard(c, wp, prefs, rf, ch * 0.42f, 0, 0,
                            parallaxX, parallaxY, tiltAngle, true, 0.24f, alpha);
                    txt.setTextAlign(Paint.Align.LEFT);
                    txt.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
                    txt.setTextSize(w * 0.036f);
                    txt.setColor(Color.argb((int) (250 * alpha), 255, 255, 255));
                    c.drawText(trim(it.title, w * 0.62f), rf.left + w * 0.06f, rf.top + ch * 0.42f, txt);
                    txt.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                    txt.setTextSize(w * 0.031f);
                    txt.setColor(Color.argb((int) (215 * alpha), 230, 240, 255));
                    c.drawText(trim(it.text, w * 0.72f), rf.left + w * 0.06f, rf.top + ch * 0.74f, txt);
                    ny += ch + h * 0.014f;
                }
            }

            // 6. Flashlight & Camera Liquid Glass Bubble Shortcuts
            float botCy = h * 0.885f;
            float br = w * 0.072f;
            if (prefs.lockscreenShortcuts()) {
                float lx = w * 0.14f, rx = w * 0.86f;
                flashRect.set(lx - br, botCy - br, lx + br, botCy + br);
                camRect.set(rx - br, botCy - br, rx + br, botCy + br);
                glass.drawGlassBubble(c, wp, prefs, lx, botCy, br, lx, botCy, parallaxX, parallaxY, Prefs.SHAPE_CIRCLE, tiltAngle, -1f, alpha);
                AnimatedGlyphs.drawUtilityGlyph(c, "flashlight", lx, botCy, br * 1.25f,
                        cb.isTorchOn() ? Color.parseColor("#FFE066") : Color.WHITE, alpha);
                glass.drawGlassBubble(c, wp, prefs, rx, botCy, br, rx, botCy, parallaxX, parallaxY, Prefs.SHAPE_CIRCLE, tiltAngle, -1f, alpha);
                AnimatedGlyphs.drawUtilityGlyph(c, "camera", rx, botCy, br * 1.25f, Color.WHITE, alpha);
            }

            // 7. Swipe Up hint & glass pill bar
            txt.setTextAlign(Paint.Align.CENTER);
            txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            txt.setTextSize(w * 0.032f);
            float pulse = 0.72f + 0.28f * (float) Math.sin(animTime * 2.6f);
            txt.setColor(Color.argb((int) (220 * pulse * alpha), 255, 255, 255));
            txt.setShadowLayer(8f, 0, 2f, Color.argb((int) (140 * alpha), 0, 0, 0));
            c.drawText(prefs.lockscreenPinEnabled() ? "Swipe up to enter PIN" : "Swipe up to unlock", w * 0.5f, h * 0.905f, txt);
            txt.clearShadowLayer();

            p.setColor(Color.argb((int) (210 * alpha), 255, 255, 255));
            rf.set(w * 0.34f, h * 0.935f, w * 0.66f, h * 0.942f);
            c.drawRoundRect(rf, 99f, 99f, p);
        }

        water.draw(c, prefs);
        c.restore();

        if (getVisibility() == VISIBLE) {
            postInvalidateOnAnimation();
        }
    }

    private void drawPinOverlay(Canvas c, int w, int h, float alpha) {
        // Frosted veil
        p.setColor(Color.argb((int) (135 * alpha), 10, 14, 24));
        c.drawRect(0, 0, w, h, p);

        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        txt.setTextSize(w * 0.048f);
        txt.setColor(Color.WHITE);
        c.drawText(pinError.isEmpty() ? "Enter Glass PIN" : pinError, w * 0.5f, h * 0.36f, txt);

        // 4 glass dot indicators
        float dotY = h * 0.42f;
        float spacing = w * 0.08f;
        for (int i = 0; i < 4; i++) {
            float dx = w * 0.5f + (i - 1.5f) * spacing;
            if (i < enteredPin.length()) {
                p.setColor(Color.WHITE);
                c.drawCircle(dx, dotY, w * 0.022f, p);
            } else {
                p.setColor(Color.argb(110, 255, 255, 255));
                c.drawCircle(dx, dotY, w * 0.018f, p);
            }
        }

        // 3x4 Liquid Glass Keypad
        String[] labels = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "✕", "0", "⌫"};
        float btnR = w * 0.095f;
        float colSp = w * 0.26f;
        float rowSp = w * 0.225f;
        float startY = h * 0.52f;
        txt.setTextSize(w * 0.072f);
        for (int i = 0; i < 12; i++) {
            int row = i / 3, col = i % 3;
            float cx = w * 0.5f + (col - 1) * colSp;
            float cy = startY + row * rowSp;
            pinRects[i].set(cx - btnR, cy - btnR, cx + btnR, cy + btnR);
            glass.drawGlassBubble(c, wp, prefs, cx, cy, btnR, cx, cy, parallaxX, parallaxY, Prefs.SHAPE_CIRCLE, tiltAngle, -1f, alpha);
            c.drawText(labels[i], cx, cy + w * 0.025f, txt);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        float x = ev.getX(), y = ev.getY();

        if (action == MotionEvent.ACTION_DOWN) {
            water.spawnRipple(x, y, getWidth() * 0.28f, true);
            startY = y;
            dragging = true;
            return true;
        } else if (action == MotionEvent.ACTION_MOVE && !showPin && dragging) {
            dragOffsetY = Math.min(0f, y - startY);
            invalidate();
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            if (showPin) {
                handlePinTap(x, y);
                return true;
            }
            if (Math.abs(y - startY) < 28f) {
                if (prefs.lockscreenShortcuts() && flashRect.contains(x, y)) {
                    cb.onToggleTorch();
                } else if (prefs.lockscreenShortcuts() && camRect.contains(x, y)) {
                    cb.onOpenCamera();
                }
                dragOffsetY = 0f;
            } else if (-dragOffsetY > getHeight() * 0.16f) {
                if (prefs.lockscreenPinEnabled()) {
                    showPin = true;
                    dragOffsetY = 0f;
                } else {
                    cb.onUnlock();
                }
            } else {
                dragOffsetY = 0f;
            }
            invalidate();
            return true;
        }
        return true;
    }

    private void handlePinTap(float x, float y) {
        String[] vals = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "B"};
        for (int i = 0; i < 12; i++) {
            if (pinRects[i].contains(x, y)) {
                String v = vals[i];
                if ("C".equals(v)) {
                    showPin = false;
                    enteredPin = "";
                    pinError = "";
                } else if ("B".equals(v)) {
                    if (!enteredPin.isEmpty()) enteredPin = enteredPin.substring(0, enteredPin.length() - 1);
                } else if (enteredPin.length() < 4) {
                    enteredPin += v;
                    pinError = "";
                    if (enteredPin.length() == 4) {
                        if (enteredPin.equals(prefs.lockscreenPin())) {
                            enteredPin = "";
                            showPin = false;
                            cb.onUnlock();
                        } else {
                            pinError = "Wrong PIN — try again";
                            enteredPin = "";
                        }
                    }
                }
                invalidate();
                return;
            }
        }
    }

    private int readBatteryPct() {
        try {
            Intent bi = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bi != null) {
                int lv = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, 80);
                int sc = bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                return Math.round(lv * 100f / Math.max(1, sc));
            }
        } catch (Throwable ignored) {}
        return 80;
    }

    private String trim(String s, float maxW) {
        if (s == null) return "";
        if (txt.measureText(s) <= maxW) return s;
        int e = s.length();
        while (e > 1 && txt.measureText(s.substring(0, e) + "…") > maxW) e--;
        return s.substring(0, e) + "…";
    }
}
