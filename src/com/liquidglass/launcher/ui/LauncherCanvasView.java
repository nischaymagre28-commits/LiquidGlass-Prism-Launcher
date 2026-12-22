package com.liquidglass.launcher.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.OverScroller;

import com.liquidglass.launcher.core.AppInfo;
import com.liquidglass.launcher.core.Prefs;
import com.liquidglass.launcher.core.WallpaperEngine;
import com.liquidglass.launcher.glass.AnimatedGlyphs;
import com.liquidglass.launcher.glass.GlassRenderer;
import com.liquidglass.launcher.glass.PrismaticClockRenderer;
import com.liquidglass.launcher.glass.WaterFxEngine;
import com.liquidglass.launcher.service.NotificationItem;
import com.liquidglass.launcher.widget.GlassWidgetRenderer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * High-performance, hardware-accelerated Liquid Glass Home Canvas View.
 * Renders all 3 signature screens from the reference photos seamlessly:
 *  - Page 0: Frosted Widgets Screen (Media/Notif Pill, Analog Clock, Calendar, Battery, Toggles, Note)
 *  - Page 1: Hero Depth Clock Screen (Prismatic Chromatic Clock behind foreground depth cutout)
 *  - Page 2+: Animated Liquid Glass App Grid Pages (4x5 convex refractive bubbles + badges)
 * Plus pinned Search Pill, refractive Capsule Dock, 8 scroll transitions, water-drop ripples,
 * ambient raindrops, and floating Heads-Up Liquid Glass Notification Banner!
 */
public final class LauncherCanvasView extends View {
    public interface Callbacks {
        void onLaunchApp(AppInfo app, float originX, float originY);
        void onAppLongPress(AppInfo app);
        void onHomeLongPress();
        void onOpenSearch();
        void onOpenWidgetPicker();
        void onOpenNoteEditor();
        void onOpenCalendarApp();
        void onOpenClockApp();
        void onOpenMediaBanner(NotificationItem item);
        void onToggleTorch();
        void onOpenWifi();
        void onOpenBluetooth();
        void onShowLockscreen();
        void onGestureAction(int gestureAction);
        boolean isTorchOn();
    }

    private final Prefs prefs;
    private final WallpaperEngine wp;
    private final GlassRenderer glass;
    private final PrismaticClockRenderer clock;
    private final WaterFxEngine water = new WaterFxEngine();
    private final GlassWidgetRenderer widgets = new GlassWidgetRenderer();
    private final Callbacks cb;

    private final List<AppInfo> dockApps = new ArrayList<>();
    private final List<AppInfo> gridApps = new ArrayList<>();
    private final Map<String, Integer> badges = new HashMap<>();

    // Reusable paints & rects (zero GC inside onDraw!)
    private final Paint imgPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect srcRect = new Rect();
    private final Rect dstRect = new Rect();
    private final RectF searchPillRect = new RectF();
    private final RectF dockRect = new RectF();
    private final RectF bannerRect = new RectF();
    private final RectF tmpRf = new RectF();

    // Paging & scroll physics
    private float pagePos = 1f;            // Fractional page index (0=Widgets, 1=Hero Clock, 2+=App Grid)
    private float targetPage = 1f;
    private boolean initializedStartPage = false;
    private float widgetsScrollY = 0f;
    private float widgetsMaxScroll = 0f;
    private final OverScroller scroller;
    private VelocityTracker velocityTracker;
    private final int touchSlop;
    private final int maxFling;

    // Gestures & touch state
    private final GestureDetector gestureDetector;
    private final ScaleGestureDetector scaleDetector;
    private float downX, downY, lastX, lastY;
    private boolean draggingHoriz = false;
    private boolean draggingVert = false;
    private boolean longPressHandled = false;
    private AppInfo pressedApp = null;
    private float pressScale = 1f;
    private float topInset = 72f;
    private float bottomInset = 48f;

    // Parallax & animation clock
    private float parallaxX = 0f, parallaxY = 0f, tiltAngle = 0f;
    private long lastFrameNs = System.nanoTime();
    private float animTime = 0f;
    private boolean active = true;

    // Heads-Up Liquid Glass Notification Banner
    private NotificationItem bannerItem = null;
    private float bannerAge = 999f;

    // Frame rate throttling for battery-saver mode
    private long lastDrawMs = 0L;

    public LauncherCanvasView(Context ctx, Prefs prefs, WallpaperEngine wp,
                              GlassRenderer glass, PrismaticClockRenderer clock, Callbacks cb) {
        super(ctx);
        this.prefs = prefs;
        this.wp = wp;
        this.glass = glass;
        this.clock = clock;
        this.cb = cb;

        scroller = new OverScroller(ctx);
        ViewConfiguration vc = ViewConfiguration.get(ctx);
        touchSlop = vc.getScaledTouchSlop();
        maxFling = vc.getScaledMaximumFlingVelocity();

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        badgePaint.setTextAlign(Paint.Align.CENTER);
        badgePaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));

        setLayerType(LAYER_TYPE_HARDWARE, null);

        gestureDetector = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                int cur = Math.round(pagePos);
                if (!isWidgetsPage(cur) && findAppAt(e.getX(), e.getY()) == null) {
                    cb.onGestureAction(prefs.gestureDoubleTap());
                    return true;
                }
                return false;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                if (draggingHoriz || draggingVert) return;
                longPressHandled = true;
                if (prefs.hapticFeedback()) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                AppInfo hit = findAppAt(e.getX(), e.getY());
                if (hit != null) {
                    cb.onAppLongPress(hit);
                } else {
                    cb.onHomeLongPress();
                }
                pressedApp = null;
            }
        });

        scaleDetector = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                if (d.getScaleFactor() < 0.86f) {
                    cb.onGestureAction(prefs.gesturePinchIn());
                    return true;
                }
                return false;
            }
        });
    }

    public void setInsets(float top, float bottom) {
        this.topInset = Math.max(40f, top);
        this.bottomInset = Math.max(24f, bottom);
        invalidate();
    }

    public void setActive(boolean active) {
        this.active = active;
        if (active) {
            lastFrameNs = System.nanoTime();
            postInvalidateOnAnimation();
        }
    }

    public void setParallax(float px, float py, float tilt) {
        this.parallaxX = px;
        this.parallaxY = py;
        this.tiltAngle = tilt;
    }

    public void setApps(List<AppInfo> dock, List<AppInfo> grid) {
        dockApps.clear();
        dockApps.addAll(dock);
        gridApps.clear();
        gridApps.addAll(grid);
        int total = totalPages();
        if (!initializedStartPage) {
            pagePos = heroPageIndex();
            targetPage = pagePos;
            initializedStartPage = true;
        }
        if (targetPage >= total) targetPage = Math.max(0, total - 1);
        if (pagePos >= total) pagePos = targetPage;
        invalidate();
    }

    public void setBadges(Map<String, Integer> map) {
        badges.clear();
        badges.putAll(map);
        invalidate();
    }

    public void showBanner(NotificationItem item) {
        if (!prefs.notifGlassBanners() || item == null) return;
        this.bannerItem = item;
        this.bannerAge = 0f;
        invalidate();
    }

    public void goToHome() {
        scrollToPage(heroPageIndex());
    }

    public void goToWidgets() {
        if (prefs.showWidgetsPage()) scrollToPage(0);
    }

    public void scrollToPage(int page) {
        int max = Math.max(0, totalPages() - 1);
        targetPage = Math.max(0, Math.min(max, page));
        int startX = Math.round(pagePos * 1000f);
        int dx = Math.round(targetPage * 1000f) - startX;
        scroller.abortAnimation();
        scroller.startScroll(startX, 0, dx, 0, 380);
        postInvalidateOnAnimation();
    }

    private int widgetsOffset() { return prefs.showWidgetsPage() ? 1 : 0; }
    private int heroOffset() { return prefs.showHeroClockPage() ? 1 : 0; }
    private int heroPageIndex() { return prefs.showWidgetsPage() ? 1 : 0; }
    private boolean isWidgetsPage(int p) { return prefs.showWidgetsPage() && p == 0; }
    private boolean isHeroPage(int p) { return prefs.showHeroClockPage() && p == heroPageIndex(); }
    private int appsPerPage() { return Math.max(6, prefs.gridCols() * prefs.gridRows()); }
    private int gridPageCount() { return Math.max(1, (int) Math.ceil((float) gridApps.size() / appsPerPage())); }
    private int totalPages() { return widgetsOffset() + heroOffset() + gridPageCount(); }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        // Smooth delta-time clock
        long nowNs = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (nowNs - lastFrameNs) / 1e9f));
        lastFrameNs = nowNs;
        animTime += dt;

        // Advance fling/snap scroller
        if (scroller.computeScrollOffset()) {
            pagePos = scroller.getCurrX() / 1000f;
        }

        // Advance spring press bounce
        float targetPress = pressedApp != null ? 0.88f : 1f;
        pressScale += (targetPress - pressScale) * Math.min(1f, dt * 18f);

        // Advance water ripples & raindrops
        water.update(dt, w, h, prefs);

        // Advance heads-up glass notification banner
        float bannerDur = Math.max(2f, prefs.notifBannerSeconds());
        if (bannerItem != null) {
            bannerAge += dt;
            if (bannerAge > bannerDur + 0.6f) bannerItem = null;
        }

        // Ensure wallpaper & depth cutout & blurred backdrop are ready
        wp.ensureLoaded(w, h, prefs);

        // 1. Background Wallpaper with smooth multi-layer parallax
        float pageShift = (pagePos - heroPageIndex()) * (-w * 0.018f * prefs.depthParallaxStrength());
        drawWallpaperBackground(c, w, h, parallaxX + pageShift, parallaxY);

        // 2. Smoothly cross-fade frosted blurred backdrop when approaching Page 0 (Widgets Screen — Photo 3!)
        float widgetsBlend = prefs.showWidgetsPage() ? Math.max(0f, Math.min(1f, 1f - pagePos)) : 0f;
        if (widgetsBlend > 0.01f) {
            Bitmap blur = wp.getBlurredBg();
            if (blur != null && !blur.isRecycled()) {
                dstRect.set(0, 0, w, h);
                imgPaint.setAlpha((int) (255 * widgetsBlend));
                c.drawBitmap(blur, null, dstRect, imgPaint);
                imgPaint.setAlpha(255);
            }
            // Subtle light frost veil matching Photo 3 brightness
            fillPaint.setColor(Color.argb((int) (36 * widgetsBlend), 230, 238, 245));
            c.drawRect(0, 0, w, h, fillPaint);
        }

        // 3. Render visible pages with selected scroll transition effect!
        int total = totalPages();
        int effect = prefs.scrollEffect();
        int first = Math.max(0, (int) Math.floor(pagePos) - 1);
        int last = Math.min(total - 1, (int) Math.ceil(pagePos) + 1);

        for (int pIdx = first; pIdx <= last; pIdx++) {
            float rel = pIdx - pagePos; // -1 left, 0 center, +1 right
            if (Math.abs(rel) > 1.25f) continue;
            renderPageWithEffect(c, pIdx, rel, w, h, effect, pageShift);
        }

        // 4. Pinned Bottom Search Pill & Liquid Glass Capsule Dock (fades smoothly on Widgets page!)
        float dockAlpha = 1f - widgetsBlend;
        if (dockAlpha > 0.02f) {
            drawPageDots(c, w, h, dockAlpha);
            drawSearchPillAndDock(c, w, h, dockAlpha);
        }

        // 5. Floating Heads-Up Liquid Glass Notification Banner
        if (bannerItem != null) {
            drawHeadsUpBanner(c, w, h, bannerDur);
        }

        // 6. Water-Drop Ripples & Ambient Raindrops
        water.draw(c, prefs);

        // Schedule next frame intelligently (saves battery when idle in 30fps saver mode!)
        if (active) {
            boolean highAnim = scroller.computeScrollOffset()
                    || water.hasActiveRipples()
                    || prefs.animateIcons()
                    || prefs.ambientRaindrops()
                    || bannerItem != null
                    || (widgetsBlend > 0.05f && prefs.smoothSweepSecondHand())
                    || Math.abs(pressScale - 1f) > 0.005f;
            if (prefs.perfMode() == Prefs.PERF_BATTERY_30) {
                long nowMs = System.currentTimeMillis();
                long delay = Math.max(16L, 33L - (nowMs - lastDrawMs));
                lastDrawMs = nowMs;
                postInvalidateDelayed(delay);
            } else if (highAnim) {
                postInvalidateOnAnimation();
            } else {
                postInvalidateDelayed(500);
            }
        }
    }

    private void drawWallpaperBackground(Canvas c, int w, int h, float px, float py) {
        Bitmap bg = wp.getSharpBg();
        if (bg == null || bg.isRecycled()) return;
        int ox = -wp.getPadX() + Math.round(px);
        int oy = -wp.getPadY() + Math.round(py);
        dstRect.set(ox, oy, ox + w + wp.getPadX() * 2, oy + h + wp.getPadY() * 2);
        imgPaint.setAlpha(255);
        c.drawBitmap(bg, null, dstRect, imgPaint);

        // Brightness / Dim control
        float bright = prefs.wallpaperBrightness();
        if (bright < 0.99f) {
            fillPaint.setColor(Color.argb((int) ((1f - bright) * 195), 0, 0, 0));
            c.drawRect(0, 0, w, h, fillPaint);
        }
        // Optional subtle home blur
        if (prefs.wallpaperBlurHome() > 1f && wp.getBlurredBg() != null) {
            dstRect.set(0, 0, w, h);
            imgPaint.setAlpha((int) Math.min(220, prefs.wallpaperBlurHome() * 8f));
            c.drawBitmap(wp.getBlurredBg(), null, dstRect, imgPaint);
            imgPaint.setAlpha(255);
        }
        // Subtle vignette for depth polish
        float vig = prefs.depthVignette();
        if (vig > 0.02f) {
            fillPaint.setColor(Color.argb((int) (vig * 65), 0, 0, 0));
            c.drawRect(0, 0, w, h, fillPaint);
        }
    }

    private void renderPageWithEffect(Canvas c, int pIdx, float rel, int w, int h, int effect, float pageShift) {
        float transX = rel * w;
        float transY = 0f;
        float scale = 1f;
        float alpha = 1f;
        float absRel = Math.min(1f, Math.abs(rel));

        switch (effect) {
            case Prefs.SCROLL_LIQUID_FLOW:
                scale = 1f - absRel * 0.08f;
                alpha = 1f - absRel * 0.25f;
                break;
            case Prefs.SCROLL_WATER_WAVE:
                transY = (float) Math.sin(rel * Math.PI) * h * 0.045f;
                scale = 1f - absRel * 0.06f;
                break;
            case Prefs.SCROLL_DEPTH_ZOOM:
                scale = 1f - absRel * 0.24f;
                alpha = 1f - absRel * 0.55f;
                break;
            case Prefs.SCROLL_CUBE_GLASS:
                scale = 1f - absRel * 0.14f;
                alpha = 1f - absRel * 0.35f;
                break;
            case Prefs.SCROLL_ACCORDION:
                scale = 1f - absRel * 0.12f;
                transX = rel * w * 0.85f;
                break;
            case Prefs.SCROLL_PARALLAX:
                transX = rel * w * 0.92f;
                break;
            case Prefs.SCROLL_CARD_STACK:
                if (rel < 0) {
                    transX = rel * w * 0.28f;
                    scale = 1f - absRel * 0.12f;
                    alpha = 1f - absRel * 0.65f;
                }
                break;
            default: // Classic smooth
                break;
        }

        c.save();
        c.translate(transX + w * 0.5f, transY + h * 0.5f);
        c.scale(scale, scale);
        c.translate(-w * 0.5f, -h * 0.5f);

        if (isWidgetsPage(pIdx)) {
            widgetsMaxScroll = widgets.drawWidgetsPage(c, getContext(), wp, prefs, glass,
                    w, h, widgetsScrollY, topInset, transX, parallaxX + pageShift, parallaxY,
                    tiltAngle, cb.isTorchOn(), alpha);
        } else if (isHeroPage(pIdx)) {
            drawHeroDepthClockPage(c, w, h, transX, pageShift, alpha);
        } else {
            int gridIdx = pIdx - widgetsOffset() - heroOffset();
            drawAppGridPage(c, gridIdx, w, h, transX, pageShift, alpha);
        }

        c.restore();
    }

    /**
     * Page 1: Exact Photo 1 layout — HUGE Prismatic Chromatic Glass Clock layered BEHIND
     * the foreground subject depth cutout!
     */
    private void drawHeroDepthClockPage(Canvas c, int w, int h, float offsetX, float pageShift, float alpha) {
        int depthMode = prefs.clockDepthMode();
        float px = parallaxX + pageShift;

        if (depthMode != Prefs.DEPTH_FRONT) {
            clock.drawClock(c, wp, prefs, glass, w, h, px * 0.6f, parallaxY * 0.6f,
                    tiltAngle, animTime, -1, prefs.clockShowCaption(), alpha);
        }

        // Foreground Depth Cutout Layer (genuinely overlaps bottom of clock digits!)
        Bitmap fg = wp.getForegroundCutout();
        if (fg != null && !fg.isRecycled() && depthMode != Prefs.DEPTH_FRONT) {
            int ox = -wp.getPadX() + Math.round(px * 1.45f);
            int oy = -wp.getPadY() + Math.round(parallaxY * 1.45f);
            dstRect.set(ox, oy, ox + w + wp.getPadX() * 2, oy + h + wp.getPadY() * 2);
            imgPaint.setAlpha((int) (255 * alpha));
            c.drawBitmap(fg, null, dstRect, imgPaint);
            imgPaint.setAlpha(255);
        }

        if (depthMode == Prefs.DEPTH_FRONT) {
            clock.drawClock(c, wp, prefs, glass, w, h, px * 0.6f, parallaxY * 0.6f,
                    tiltAngle, animTime, -1, prefs.clockShowCaption(), alpha);
        }
    }

    /**
     * Page 2+: Exact Photo 2 layout — 4x5 (customizable) convex refractive Liquid Glass
     * animated icons with white monochrome glyphs, notification badges, and crisp labels!
     */
    private void drawAppGridPage(Canvas c, int gridIdx, int w, int h, float offsetX, float pageShift, float alpha) {
        int cols = prefs.gridCols();
        int rows = prefs.gridRows();
        int perPage = cols * rows;
        int start = gridIdx * perPage;
        if (start >= gridApps.size()) return;
        int end = Math.min(gridApps.size(), start + perPage);

        float sidePad = w * 0.045f;
        float topY = topInset + h * 0.025f;
        float dockTop = computeDockTop(h) - (prefs.showSearchPill() ? h * 0.075f : h * 0.020f);
        float availH = Math.max(h * 0.45f, dockTop - topY);
        float cellW = (w - sidePad * 2f) / cols;
        float cellH = availH / rows;

        float iconSizePx = dpToPx(prefs.iconSizeDp());
        float iconR = Math.min(iconSizePx * 0.50f, Math.min(cellW, cellH) * 0.365f);
        boolean animate = prefs.animateIcons();
        boolean sheenOn = prefs.iconSheenSweep();
        int shape = prefs.iconShape();
        int iconStyle = prefs.iconStyle();
        boolean showLabels = prefs.showLabels();

        labelPaint.setTextSize(spToPx(prefs.labelSizeSp()));

        for (int i = start; i < end; i++) {
            AppInfo app = gridApps.get(i);
            int local = i - start;
            int row = local / cols;
            int col = local % cols;
            float cx = sidePad + cellW * (col + 0.5f);
            float cy = topY + cellH * (row + 0.5f) - (showLabels ? cellH * 0.08f : 0f);

            float drawR = (app == pressedApp) ? iconR * pressScale : iconR;
            // Subtle staggered animated specular sheen sweep across icons!
            float sheenPhase = -1f;
            if (animate && sheenOn) {
                float cycle = (animTime * 0.38f + local * 0.19f) % 4.5f;
                if (cycle < 1.0f) sheenPhase = cycle;
            }

            // Gentle float wobble on animated icons
            float floatY = animate ? (float) Math.sin(animTime * 1.4f + i * 0.7f) * 1.6f : 0f;

            glass.drawGlassBubble(c, wp, prefs, cx, cy + floatY, drawR,
                    cx + offsetX, cy + floatY, parallaxX + pageShift, parallaxY,
                    shape, tiltAngle + (prefs.iconTiltShimmer() ? col * 4f : 0f), sheenPhase, alpha);

            AnimatedGlyphs.drawAppGlyph(c, app, cx, cy + floatY, drawR * 1.48f,
                    animTime, animate && prefs.liveDynamicIcons(), iconStyle, alpha);

            // Notification Glass Badge Dot / Count
            if (prefs.notifBadges()) {
                Integer cnt = badges.get(app.packageName);
                if (cnt != null && cnt > 0) {
                    drawGlassBadge(c, cx + drawR * 0.70f, cy - drawR * 0.70f + floatY,
                            Math.max(12f, drawR * 0.30f), cnt, alpha);
                }
            }

            // App label with clean white shadow legibility
            if (showLabels) {
                labelPaint.setColor(Color.argb((int) (245 * alpha), 255, 255, 255));
                labelPaint.setShadowLayer(7f, 0, 2f, Color.argb((int) (185 * alpha), 0, 0, 0));
                c.drawText(trimLabel(app.label, cellW * 0.92f), cx, cy + drawR + spToPx(prefs.labelSizeSp()) * 1.38f, labelPaint);
                labelPaint.clearShadowLayer();
            }
        }
    }

    private void drawSearchPillAndDock(Canvas c, int w, int h, float alpha) {
        float dockTop = computeDockTop(h);
        float dockH = Math.min(h * 0.118f, dpToPx(98));
        float dockMargin = w * 0.048f;

        // Floating Search glass pill directly above the dock (Photo 1 & 2!)
        if (prefs.showSearchPill()) {
            float pillW = Math.min(w * 0.28f, dpToPx(112));
            float pillH = dpToPx(32);
            float pillCy = dockTop - dpToPx(28);
            searchPillRect.set((w - pillW) * 0.5f, pillCy - pillH * 0.5f, (w + pillW) * 0.5f, pillCy + pillH * 0.5f);
            glass.drawGlassCard(c, wp, prefs, searchPillRect, pillH * 0.5f,
                    0, 0, parallaxX, parallaxY, tiltAngle, true, 0.28f, alpha);

            AnimatedGlyphs.drawUtilityGlyph(c, "search", searchPillRect.left + pillH * 0.58f, pillCy, pillH * 0.65f, Color.WHITE, alpha);
            labelPaint.setTextSize(dpToPx(12.5f));
            labelPaint.setColor(Color.argb((int) (245 * alpha), 255, 255, 255));
            labelPaint.setShadowLayer(5f, 0, 1f, Color.argb((int) (130 * alpha), 0, 0, 0));
            c.drawText("Search", searchPillRect.centerX() + pillH * 0.20f, pillCy + dpToPx(4.5f), labelPaint);
            labelPaint.clearShadowLayer();
        } else {
            searchPillRect.setEmpty();
        }

        // Liquid Glass Capsule Dock (Photo 1 & 2!)
        if (prefs.showDock()) {
            dockRect.set(dockMargin, dockTop, w - dockMargin, dockTop + dockH);
            glass.drawGlassCard(c, wp, prefs, dockRect, dockH * 0.5f,
                    0, 0, parallaxX, parallaxY, tiltAngle, false, prefs.dockOpacity(), alpha);

            int count = dockApps.size();
            if (count > 0) {
                float slotW = dockRect.width() / count;
                float iconR = Math.min(dockH * 0.39f, slotW * 0.40f);
                for (int i = 0; i < count; i++) {
                    AppInfo app = dockApps.get(i);
                    float cx = dockRect.left + slotW * (i + 0.5f);
                    float cy = dockRect.centerY();
                    float drawR = (app == pressedApp) ? iconR * pressScale : iconR;
                    float sheen = (prefs.animateIcons() && prefs.iconSheenSweep())
                            ? (((animTime * 0.30f + i * 0.45f) % 5.5f) < 1f ? ((animTime * 0.30f + i * 0.45f) % 5.5f) : -1f)
                            : -1f;

                    glass.drawGlassBubble(c, wp, prefs, cx, cy, drawR, cx, cy,
                            parallaxX, parallaxY, prefs.iconShape(), tiltAngle + i * 16f, sheen, alpha);
                    AnimatedGlyphs.drawAppGlyph(c, app, cx, cy, drawR * 1.48f,
                            animTime, prefs.animateIcons() && prefs.liveDynamicIcons(), prefs.iconStyle(), alpha);

                    if (prefs.notifBadges()) {
                        Integer cnt = badges.get(app.packageName);
                        if (cnt != null && cnt > 0) {
                            drawGlassBadge(c, cx + drawR * 0.72f, cy - drawR * 0.72f,
                                    Math.max(12f, drawR * 0.28f), cnt, alpha);
                        }
                    }
                }
            }
        } else {
            dockRect.setEmpty();
        }
    }

    private void drawPageDots(Canvas c, int w, int h, float alpha) {
        if (!prefs.showPageIndicator()) return;
        int total = totalPages();
        if (total <= 1) return;
        float dotY = computeDockTop(h) - (prefs.showSearchPill() ? dpToPx(58) : dpToPx(16));
        float spacing = dpToPx(14);
        float startX = w * 0.5f - (total - 1) * spacing * 0.5f;
        for (int i = 0; i < total; i++) {
            float dist = Math.max(0f, 1f - Math.abs(pagePos - i));
            float r = dpToPx(2.8f + dist * 1.6f);
            fillPaint.setColor(Color.argb((int) ((110 + dist * 135) * alpha), 255, 255, 255));
            c.drawCircle(startX + i * spacing, dotY, r, fillPaint);
        }
    }

    private void drawHeadsUpBanner(Canvas c, int w, int h, float dur) {
        float t = bannerAge;
        float slide;
        if (t < 0.30f) {
            float p = t / 0.30f;
            slide = 1f - (1f - p) * (1f - p);
        } else if (t > dur) {
            slide = Math.max(0f, 1f - (t - dur) / 0.35f);
        } else {
            slide = 1f;
        }
        float bh = dpToPx(68);
        float y = topInset + dpToPx(6) - (1f - slide) * (bh + topInset);
        bannerRect.set(w * 0.05f, y, w * 0.95f, y + bh);
        glass.drawGlassCard(c, wp, prefs, bannerRect, bh * 0.45f,
                0, 0, parallaxX, parallaxY, tiltAngle, true, 0.30f, slide);

        float icR = bh * 0.31f;
        float icCx = bannerRect.left + bh * 0.48f;
        float icCy = bannerRect.centerY();
        fillPaint.setColor(Color.argb((int) (210 * slide), 72, 178, 240));
        c.drawCircle(icCx, icCy, icR, fillPaint);
        AnimatedGlyphs.drawUtilityGlyph(c, "bell", icCx, icCy, icR * 1.35f, Color.WHITE, slide);

        float tx = icCx + icR + dpToPx(12);
        labelPaint.setTextAlign(Paint.Align.LEFT);
        labelPaint.setTextSize(dpToPx(14f));
        labelPaint.setColor(Color.argb((int) (250 * slide), 255, 255, 255));
        c.drawText(trimLabel(bannerItem.title, bannerRect.right - tx - dpToPx(16)), tx, bannerRect.top + bh * 0.42f, labelPaint);
        labelPaint.setTextSize(dpToPx(12.2f));
        labelPaint.setColor(Color.argb((int) (220 * slide), 230, 240, 255));
        c.drawText(trimLabel(bannerItem.text, bannerRect.right - tx - dpToPx(16)), tx, bannerRect.top + bh * 0.72f, labelPaint);
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    private void drawGlassBadge(Canvas c, float cx, float cy, float r, int count, float alpha) {
        fillPaint.setColor(Color.argb((int) (235 * alpha), 255, 59, 48));
        c.drawCircle(cx, cy, r, fillPaint);
        fillPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStrokeWidth(2f);
        fillPaint.setColor(Color.argb((int) (215 * alpha), 255, 255, 255));
        c.drawCircle(cx, cy, r, fillPaint);
        fillPaint.setStyle(Paint.Style.FILL);
        if (prefs.notifBadgeCount()) {
            badgePaint.setTextSize(r * 1.15f);
            badgePaint.setColor(Color.argb((int) (255 * alpha), 255, 255, 255));
            String s = count > 99 ? "99" : String.valueOf(count);
            c.drawText(s, cx, cy + r * 0.40f, badgePaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        scaleDetector.onTouchEvent(ev);
        gestureDetector.onTouchEvent(ev);

        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(ev);

        int action = ev.getActionMasked();
        float x = ev.getX(), y = ev.getY();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                scroller.abortAnimation();
                downX = lastX = x;
                downY = lastY = y;
                draggingHoriz = false;
                draggingVert = false;
                longPressHandled = false;
                pressedApp = findAppAt(x, y);
                water.spawnRipple(x, y, getWidth() * (pressedApp != null ? 0.24f : 0.18f), pressedApp != null);
                postInvalidateOnAnimation();
                return true;

            case MotionEvent.ACTION_MOVE:
                float dx = x - downX, dy = y - downY;
                if (!draggingHoriz && !draggingVert) {
                    if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        draggingHoriz = true;
                        pressedApp = null;
                    } else if (Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                        draggingVert = true;
                        pressedApp = null;
                    }
                }
                if (draggingHoriz) {
                    float step = (lastX - x) / Math.max(1f, getWidth());
                    float minP = prefs.elasticOverscroll() ? -0.18f : 0f;
                    float maxP = totalPages() - 1 + (prefs.elasticOverscroll() ? 0.18f : 0f);
                    pagePos = Math.max(minP, Math.min(maxP, pagePos + step));
                    postInvalidateOnAnimation();
                } else if (draggingVert && isWidgetsPage(Math.round(pagePos))) {
                    widgetsScrollY = Math.max(0f, Math.min(widgetsMaxScroll, widgetsScrollY + (lastY - y)));
                    postInvalidateOnAnimation();
                }
                lastX = x;
                lastY = y;
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                velocityTracker.computeCurrentVelocity(1000, maxFling);
                float vx = velocityTracker.getXVelocity();
                float vy = velocityTracker.getYVelocity();
                velocityTracker.recycle();
                velocityTracker = null;

                if (draggingHoriz) {
                    int base = Math.round(pagePos);
                    if (vx < -520) base = (int) Math.ceil(pagePos);
                    else if (vx > 520) base = (int) Math.floor(pagePos);
                    scrollToPage(base);
                } else if (draggingVert) {
                    float totalDy = y - downY;
                    if (!isWidgetsPage(Math.round(pagePos))) {
                        if (totalDy < -getHeight() * 0.10f || vy < -900) {
                            cb.onGestureAction(prefs.gestureSwipeUp());
                        } else if (totalDy > getHeight() * 0.10f || vy > 900) {
                            cb.onGestureAction(prefs.gestureSwipeDown());
                        }
                    }
                } else if (!longPressHandled) {
                    handleSingleTap(x, y);
                }
                pressedApp = null;
                draggingHoriz = false;
                draggingVert = false;
                postInvalidateOnAnimation();
                return true;
        }
        return true;
    }

    private void handleSingleTap(float x, float y) {
        if (bannerItem != null && bannerRect.contains(x, y)) {
            NotificationItem it = bannerItem;
            bannerItem = null;
            cb.onOpenMediaBanner(it);
            return;
        }

        int curPage = Math.round(pagePos);
        if (isWidgetsPage(curPage)) {
            if (widgets.plusBtnRect.contains(x, y)) {
                cb.onOpenWidgetPicker();
            } else if (widgets.mediaRect.contains(x, y)) {
                cb.onOpenMediaBanner(null);
            } else if (widgets.clockRect.contains(x, y)) {
                cb.onOpenClockApp();
            } else if (widgets.calendarRect.contains(x, y)) {
                cb.onOpenCalendarApp();
            } else if (widgets.noteRect.contains(x, y)) {
                cb.onOpenNoteEditor();
            } else if (widgets.togglesRect.contains(x, y)) {
                if (widgets.toggleBtns[0].contains(x, y)) cb.onToggleTorch();
                else if (widgets.toggleBtns[1].contains(x, y)) cb.onOpenWifi();
                else if (widgets.toggleBtns[2].contains(x, y)) cb.onOpenBluetooth();
                else if (widgets.toggleBtns[3].contains(x, y)) cb.onShowLockscreen();
            }
            return;
        }

        if (prefs.showSearchPill() && searchPillRect.contains(x, y)) {
            cb.onOpenSearch();
            return;
        }

        AppInfo hit = findAppAt(x, y);
        if (hit != null) {
            if (prefs.hapticFeedback()) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            cb.onLaunchApp(hit, x, y);
        }
    }

    private AppInfo findAppAt(float x, float y) {
        int curPage = Math.round(pagePos);
        if (isWidgetsPage(curPage)) return null;

        // Check Dock first
        if (prefs.showDock() && dockRect.contains(x, y) && !dockApps.isEmpty()) {
            float slotW = dockRect.width() / dockApps.size();
            int idx = (int) ((x - dockRect.left) / slotW);
            if (idx >= 0 && idx < dockApps.size()) return dockApps.get(idx);
        }

        // Check App Grid page
        if (isHeroPage(curPage)) return null;
        int gridIdx = curPage - widgetsOffset() - heroOffset();
        int cols = prefs.gridCols(), rows = prefs.gridRows();
        int perPage = cols * rows;
        int start = gridIdx * perPage;
        if (start < 0 || start >= gridApps.size()) return null;

        int w = getWidth(), h = getHeight();
        float sidePad = w * 0.045f;
        float topY = topInset + h * 0.025f;
        float dockTop = computeDockTop(h) - (prefs.showSearchPill() ? h * 0.075f : h * 0.020f);
        float availH = Math.max(h * 0.45f, dockTop - topY);
        float cellW = (w - sidePad * 2f) / cols;
        float cellH = availH / rows;

        if (x < sidePad || x > w - sidePad || y < topY || y > topY + availH) return null;
        int col = (int) ((x - sidePad) / cellW);
        int row = (int) ((y - topY) / cellH);
        int idx = start + row * cols + col;
        if (idx >= start && idx < Math.min(gridApps.size(), start + perPage)) {
            return gridApps.get(idx);
        }
        return null;
    }

    private float computeDockTop(int h) {
        float dockH = Math.min(h * 0.118f, dpToPx(98));
        return h - bottomInset - dockH - dpToPx(10);
    }

    private float dpToPx(float dp) {
        return dp * getResources().getDisplayMetrics().density;
    }

    private float spToPx(float sp) {
        return sp * getResources().getDisplayMetrics().scaledDensity;
    }

    private String trimLabel(String s, float maxW) {
        if (s == null) return "";
        if (labelPaint.measureText(s) <= maxW) return s;
        int end = s.length();
        while (end > 1 && labelPaint.measureText(s.substring(0, end) + "…") > maxW) end--;
        return s.substring(0, end) + "…";
    }
}
