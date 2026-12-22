package com.liquidglass.launcher.glass;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.liquidglass.launcher.core.AppInfo;

import java.util.Calendar;

/**
 * Crisp white monochrome animated vector glyphs matching Photo 1 & Photo 2!
 * Every glyph features subtle live micro-animations (ticking Clock hands, live Calendar date,
 * rotating Photos petals, pulsing Music note, twinkling Gemini star, blinking Camera shutter, etc.).
 */
public final class AnimatedGlyphs {
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint S = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint SH = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint TXT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path PATH = new Path();
    private static final RectF RF = new RectF();
    private static final Calendar CAL = Calendar.getInstance();
    private static android.graphics.PorterDuffColorFilter cachedShadowFilter;
    private static android.graphics.PorterDuffColorFilter cachedTintFilter;
    private static int lastShadowCol = 0;
    private static int lastTintCol = 0;

    static {
        P.setStyle(Paint.Style.FILL);
        S.setStyle(Paint.Style.STROKE);
        S.setStrokeCap(Paint.Cap.ROUND);
        S.setStrokeJoin(Paint.Join.ROUND);
        SH.setStyle(Paint.Style.STROKE);
        SH.setStrokeCap(Paint.Cap.ROUND);
        SH.setStrokeJoin(Paint.Join.ROUND);
        TXT.setTextAlign(Paint.Align.CENTER);
        TXT.setFakeBoldText(true);
    }

    private AnimatedGlyphs() {}

    public static void drawAppGlyph(Canvas c, AppInfo app, float cx, float cy, float size,
                                    float animTime, boolean animate, int iconStyle, float alphaMul) {
        if (app == null) return;
        if (iconStyle == 2 && app.origIcon != null && !app.origIcon.isRecycled()) {
            // Original icon inside glass bubble
            float half = size * 0.62f;
            RF.set(cx - half, cy - half, cx + half, cy + half);
            P.setAlpha((int) (235 * alphaMul));
            c.drawBitmap(app.origIcon, null, RF, P);
            return;
        }

        // Subtle floating/breathing animation offset when animations are enabled
        float breath = 1f;
        if (animate) {
            int hash = Math.abs(app.packageName.hashCode() % 100);
            breath = 1f + 0.025f * (float) Math.sin(animTime * 2.2f + hash * 0.27f);
        }

        int tint = (iconStyle == 1) ? tintedColorFor(app.glyphKey) : Color.WHITE;
        int mainCol = Color.argb((int) (242 * alphaMul), Color.red(tint), Color.green(tint), Color.blue(tint));
        int softCol = Color.argb((int) (180 * alphaMul), Color.red(tint), Color.green(tint), Color.blue(tint));
        int shadowCol = Color.argb((int) (95 * alphaMul), 0, 0, 0);

        c.save();
        c.translate(cx, cy);
        c.scale(breath, breath);

        String k = app.glyphKey;
        if ("auto".equals(k) && app.monoIcon != null && !app.monoIcon.isRecycled()) {
            float half = size * 0.66f;
            // Subtle shadow (cached filter to avoid per-frame GC)
            if (lastShadowCol != shadowCol) {
                cachedShadowFilter = new android.graphics.PorterDuffColorFilter(shadowCol, android.graphics.PorterDuff.Mode.SRC_IN);
                lastShadowCol = shadowCol;
            }
            RF.set(-half, -half + 2.5f, half, half + 2.5f);
            P.setColorFilter(cachedShadowFilter);
            c.drawBitmap(app.monoIcon, null, RF, P);
            // White frosted glyph
            RF.set(-half, -half, half, half);
            if (iconStyle == 1) {
                if (lastTintCol != mainCol) {
                    cachedTintFilter = new android.graphics.PorterDuffColorFilter(mainCol, android.graphics.PorterDuff.Mode.SRC_IN);
                    lastTintCol = mainCol;
                }
                P.setColorFilter(cachedTintFilter);
            } else {
                P.setColorFilter(null);
            }
            P.setAlpha((int) (240 * alphaMul));
            c.drawBitmap(app.monoIcon, null, RF, P);
            P.setColorFilter(null);
            c.restore();
            return;
        }

        float s = size * 0.44f;
        // Draw soft shadow pass slightly shifted down
        drawGlyphInternal(c, k, s, animTime, animate, shadowCol, shadowCol, true, app.label);
        // Main crisp frosted glyph pass
        drawGlyphInternal(c, k, s, animTime, animate, mainCol, softCol, false, app.label);
        c.restore();
    }

    public static void drawUtilityGlyph(Canvas c, String key, float cx, float cy, float size,
                                        int color, float alphaMul) {
        int col = Color.argb((int) (Color.alpha(color) * alphaMul),
                Color.red(color), Color.green(color), Color.blue(color));
        c.save();
        c.translate(cx, cy);
        drawGlyphInternal(c, key, size * 0.42f, 0f, false, col, col, false, "");
        c.restore();
    }

    private static void drawGlyphInternal(Canvas c, String k, float s, float t, boolean animate,
                                          int mainCol, int softCol, boolean isShadow, String label) {
        float offY = isShadow ? Math.max(1.8f, s * 0.08f) : 0f;
        c.save();
        c.translate(0, offY);
        P.setColor(mainCol);
        S.setColor(mainCol);
        TXT.setColor(mainCol);
        float sw = Math.max(2.2f, s * 0.14f);
        S.setStrokeWidth(sw);

        switch (k) {
            case "phone": {
                if (animate && !isShadow) c.rotate((float) Math.sin(t * 2.1f) * 3.5f);
                PATH.reset();
                PATH.moveTo(-s * 0.72f, -s * 0.45f);
                PATH.quadTo(-s * 0.58f, -s * 0.85f, -s * 0.25f, -s * 0.68f);
                PATH.lineTo(-s * 0.12f, -s * 0.34f);
                PATH.quadTo(-s * 0.32f, -s * 0.20f, -s * 0.20f, 0f);
                PATH.quadTo(-s * 0.02f, s * 0.24f, s * 0.22f, s * 0.26f);
                PATH.quadTo(s * 0.35f, s * 0.08f, s * 0.68f, s * 0.25f);
                PATH.quadTo(s * 0.88f, s * 0.56f, s * 0.48f, s * 0.74f);
                PATH.cubicTo(-s * 0.05f, s * 0.88f, -s * 0.85f, s * 0.18f, -s * 0.72f, -s * 0.45f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                break;
            }
            case "whatsapp": {
                if (animate && !isShadow) {
                    float sc = 1f + 0.03f * (float) Math.sin(t * 2.8f);
                    c.scale(sc, sc);
                }
                PATH.reset();
                RF.set(-s * 0.80f, -s * 0.78f, s * 0.80f, s * 0.72f);
                PATH.addArc(RF, 130f, 330f);
                PATH.lineTo(-s * 0.78f, s * 0.84f);
                PATH.close();
                c.drawPath(PATH, S);
                // Inner receiver
                PATH.reset();
                PATH.moveTo(-s * 0.34f, -s * 0.28f);
                PATH.quadTo(-s * 0.26f, -s * 0.44f, -s * 0.10f, -s * 0.32f);
                PATH.lineTo(-s * 0.08f, -s * 0.16f);
                PATH.quadTo(-s * 0.10f, 0.04f, s * 0.14f, s * 0.16f);
                PATH.lineTo(s * 0.28f, s * 0.10f);
                PATH.quadTo(s * 0.44f, s * 0.24f, s * 0.26f, s * 0.38f);
                PATH.cubicTo(-s * 0.05f, s * 0.46f, -s * 0.42f, s * 0.06f, -s * 0.34f, -s * 0.28f);
                PATH.close();
                c.drawPath(PATH, P);
                break;
            }
            case "contacts": {
                if (animate && !isShadow) c.translate(0, (float) Math.sin(t * 2.0f) * s * 0.04f);
                c.drawCircle(0, -s * 0.34f, s * 0.32f, S);
                P.setColor(softCol);
                c.drawCircle(0, -s * 0.34f, s * 0.30f, P);
                PATH.reset();
                RF.set(-s * 0.72f, s * 0.10f, s * 0.72f, s * 1.12f);
                PATH.addArc(RF, 180f, 180f);
                PATH.close();
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                break;
            }
            case "messages":
            case "chat": {
                if (animate && !isShadow) c.translate(0, (float) Math.sin(t * 2.6f) * s * 0.04f);
                PATH.reset();
                RF.set(-s * 0.78f, -s * 0.62f, s * 0.78f, s * 0.46f);
                PATH.addRoundRect(RF, s * 0.54f, s * 0.54f, Path.Direction.CW);
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                PATH.reset();
                PATH.moveTo(-s * 0.30f, s * 0.40f);
                PATH.lineTo(-s * 0.54f, s * 0.76f);
                PATH.lineTo(s * 0.02f, s * 0.44f);
                PATH.close();
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                break;
            }
            case "photos": {
                if (animate && !isShadow) c.rotate(t * 18f);
                for (int i = 0; i < 4; i++) {
                    c.save();
                    c.rotate(i * 90f);
                    RF.set(-s * 0.02f, -s * 0.78f, s * 0.66f, -s * 0.08f);
                    c.drawRoundRect(RF, s * 0.34f, s * 0.34f, S);
                    c.restore();
                }
                break;
            }
            case "maps": {
                if (animate && !isShadow) c.translate(0, (float) Math.sin(t * 2.8f) * s * 0.07f);
                PATH.reset();
                PATH.moveTo(0, s * 0.85f);
                PATH.cubicTo(-s * 0.78f, s * 0.14f, -s * 0.68f, -s * 0.78f, 0, -s * 0.78f);
                PATH.cubicTo(s * 0.68f, -s * 0.78f, s * 0.78f, s * 0.14f, 0, s * 0.85f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                c.drawCircle(0, -s * 0.18f, s * 0.24f, S);
                break;
            }
            case "camera": {
                RF.set(-s * 0.82f, -s * 0.48f, s * 0.82f, s * 0.68f);
                P.setColor(softCol);
                c.drawRoundRect(RF, s * 0.22f, s * 0.22f, P);
                c.drawRoundRect(RF, s * 0.22f, s * 0.22f, S);
                // Top hump
                PATH.reset();
                PATH.moveTo(-s * 0.34f, -s * 0.48f);
                PATH.lineTo(-s * 0.22f, -s * 0.72f);
                PATH.lineTo(s * 0.22f, -s * 0.72f);
                PATH.lineTo(s * 0.34f, -s * 0.48f);
                c.drawPath(PATH, S);
                float lensR = s * (0.31f + (animate ? 0.02f * (float) Math.sin(t * 3.0f) : 0f));
                c.drawCircle(0, s * 0.10f, lensR, S);
                c.drawCircle(s * 0.50f, -s * 0.22f, s * 0.07f, P);
                break;
            }
            case "chrome": {
                if (animate && !isShadow) c.rotate(t * 14f);
                c.drawCircle(0, 0, s * 0.76f, S);
                c.drawCircle(0, 0, s * 0.30f, S);
                c.drawLine(0, -s * 0.30f, s * 0.72f, -s * 0.30f, S);
                c.drawLine(-s * 0.26f, s * 0.15f, -s * 0.60f, -s * 0.46f, S);
                c.drawLine(s * 0.26f, s * 0.15f, -s * 0.04f, s * 0.76f, S);
                break;
            }
            case "instagram": {
                RF.set(-s * 0.72f, -s * 0.72f, s * 0.72f, s * 0.72f);
                c.drawRoundRect(RF, s * 0.36f, s * 0.36f, S);
                float lens = s * (0.34f + (animate ? 0.02f * (float) Math.sin(t * 2.5f) : 0f));
                c.drawCircle(0, 0, lens, S);
                c.drawCircle(s * 0.42f, -s * 0.42f, s * 0.09f, P);
                break;
            }
            case "calendar": {
                RF.set(-s * 0.72f, -s * 0.68f, s * 0.72f, s * 0.72f);
                c.drawRoundRect(RF, s * 0.24f, s * 0.24f, S);
                c.drawLine(-s * 0.72f, -s * 0.28f, s * 0.72f, -s * 0.28f, S);
                CAL.setTimeInMillis(System.currentTimeMillis());
                String day = String.valueOf(CAL.get(Calendar.DAY_OF_MONTH));
                TXT.setTextSize(s * 0.76f);
                c.drawText(day, 0, s * 0.46f, TXT);
                break;
            }
            case "archive": {
                // Photo 2 exact ZArchiver hexagon ZA!
                PATH.reset();
                for (int i = 0; i < 6; i++) {
                    double ang = Math.toRadians(60 * i - 90);
                    float px = (float) Math.cos(ang) * s * 0.78f;
                    float py = (float) Math.sin(ang) * s * 0.78f;
                    if (i == 0) PATH.moveTo(px, py); else PATH.lineTo(px, py);
                }
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                TXT.setTextSize(s * 0.68f);
                c.drawText("ZA", 0, s * 0.24f, TXT);
                break;
            }
            case "calculator": {
                // 4 rounded buttons grid (+, -, ×, =) matching Photo 2!
                float b = s * 0.34f;
                float g = s * 0.40f;
                P.setColor(softCol);
                c.drawCircle(-g, -g, b, P);
                c.drawCircle(g, -g, b, P);
                c.drawCircle(-g, g, b, P);
                c.drawCircle(g, g, b, P);
                S.setStrokeWidth(Math.max(2f, s * 0.11f));
                // Minus
                c.drawLine(-g - s * 0.15f, -g, -g + s * 0.15f, -g, S);
                // X
                c.drawLine(g - s * 0.12f, -g - s * 0.12f, g + s * 0.12f, -g + s * 0.12f, S);
                c.drawLine(g + s * 0.12f, -g - s * 0.12f, g - s * 0.12f, -g + s * 0.12f, S);
                // Plus
                c.drawLine(-g - s * 0.15f, g, -g + s * 0.15f, g, S);
                c.drawLine(-g, g - s * 0.15f, -g, g + s * 0.15f, S);
                // Equals
                c.drawLine(g - s * 0.15f, g - s * 0.08f, g + s * 0.15f, g - s * 0.08f, S);
                c.drawLine(g - s * 0.15f, g + s * 0.08f, g + s * 0.15f, g + s * 0.08f, S);
                break;
            }
            case "playstore": {
                PATH.reset();
                PATH.moveTo(-s * 0.56f, -s * 0.72f);
                PATH.lineTo(s * 0.74f, 0);
                PATH.lineTo(-s * 0.56f, s * 0.72f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                c.drawLine(-s * 0.52f, -s * 0.68f, s * 0.24f, s * 0.28f, S);
                c.drawLine(-s * 0.52f, s * 0.68f, s * 0.24f, -s * 0.28f, S);
                break;
            }
            case "play": {
                if (animate && !isShadow) {
                    float sc = 1f + 0.04f * (float) Math.sin(t * 2.8f);
                    c.scale(sc, sc);
                }
                PATH.reset();
                PATH.moveTo(-s * 0.44f, -s * 0.66f);
                PATH.lineTo(s * 0.68f, 0);
                PATH.lineTo(-s * 0.44f, s * 0.66f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                break;
            }
            case "rupee": {
                TXT.setTextSize(s * 1.15f);
                c.drawText("पे", 0, s * 0.36f, TXT);
                break;
            }
            case "music": {
                if (animate && !isShadow) c.translate(0, (float) Math.sin(t * 3.8f) * s * 0.06f);
                c.drawCircle(-s * 0.16f, s * 0.44f, s * 0.28f, S);
                P.setColor(softCol);
                c.drawCircle(-s * 0.16f, s * 0.44f, s * 0.24f, P);
                c.drawLine(s * 0.10f, s * 0.44f, s * 0.10f, -s * 0.72f, S);
                c.drawLine(s * 0.10f, -s * 0.72f, s * 0.56f, -s * 0.50f, S);
                break;
            }
            case "youtube": {
                RF.set(-s * 0.84f, -s * 0.56f, s * 0.84f, s * 0.56f);
                P.setColor(softCol);
                c.drawRoundRect(RF, s * 0.26f, s * 0.26f, P);
                c.drawRoundRect(RF, s * 0.26f, s * 0.26f, S);
                PATH.reset();
                PATH.moveTo(-s * 0.20f, -s * 0.26f);
                PATH.lineTo(s * 0.28f, 0);
                PATH.lineTo(-s * 0.20f, s * 0.26f);
                PATH.close();
                c.drawPath(PATH, P);
                break;
            }
            case "gemini": {
                // Iconic animated 4-point twinkling star (Photo 2!)
                if (animate && !isShadow) {
                    float sc = 1f + 0.07f * (float) Math.sin(t * 3.0f);
                    c.scale(sc, sc);
                    c.rotate((float) Math.sin(t * 1.1f) * 6f);
                }
                PATH.reset();
                PATH.moveTo(0, -s * 0.88f);
                PATH.quadTo(s * 0.14f, -s * 0.14f, s * 0.88f, 0);
                PATH.quadTo(s * 0.14f, s * 0.14f, 0, s * 0.88f);
                PATH.quadTo(-s * 0.14f, s * 0.14f, -s * 0.88f, 0);
                PATH.quadTo(-s * 0.14f, -s * 0.14f, 0, -s * 0.88f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                break;
            }
            case "telegram": {
                if (animate && !isShadow) {
                    float d = (float) Math.sin(t * 2.5f) * s * 0.05f;
                    c.translate(d, -d * 0.6f);
                }
                PATH.reset();
                PATH.moveTo(-s * 0.82f, -s * 0.08f);
                PATH.lineTo(s * 0.78f, -s * 0.66f);
                PATH.lineTo(s * 0.42f, s * 0.74f);
                PATH.lineTo(-s * 0.08f, s * 0.24f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                c.drawLine(-s * 0.08f, s * 0.24f, s * 0.78f, -s * 0.66f, S);
                break;
            }
            case "clock": {
                // Live ticking analog clock hands inside the icon!
                CAL.setTimeInMillis(System.currentTimeMillis());
                float hr = (CAL.get(Calendar.HOUR) + CAL.get(Calendar.MINUTE) / 60f) * 30f;
                float min = (CAL.get(Calendar.MINUTE) + CAL.get(Calendar.SECOND) / 60f) * 6f;
                S.setStrokeWidth(Math.max(3f, s * 0.20f));
                c.drawCircle(0, 0, s * 0.10f, P);
                c.save();
                c.rotate(hr);
                c.drawLine(0, 0, 0, -s * 0.46f, S);
                c.restore();
                c.save();
                c.rotate(min);
                c.drawLine(0, 0, 0, -s * 0.68f, S);
                c.restore();
                break;
            }
            case "antigravity": {
                // Photo 2 exact swooping arch glyph
                PATH.reset();
                PATH.moveTo(-s * 0.56f, s * 0.64f);
                PATH.cubicTo(-s * 0.36f, -s * 0.88f, s * 0.36f, -s * 0.88f, s * 0.56f, s * 0.64f);
                PATH.cubicTo(s * 0.22f, s * 0.12f, -s * 0.22f, s * 0.12f, -s * 0.56f, s * 0.64f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                break;
            }
            case "liquidglass": {
                // Photo 2 exact rounded square with 4 dots
                RF.set(-s * 0.70f, -s * 0.70f, s * 0.70f, s * 0.70f);
                c.drawRoundRect(RF, s * 0.30f, s * 0.30f, S);
                float d = s * 0.28f;
                float r = s * 0.14f;
                c.drawCircle(-d, -d, r, P);
                c.drawCircle(d, -d, r, P);
                c.drawCircle(-d, d, r, P);
                c.drawCircle(d, d, r, P);
                break;
            }
            case "mail": {
                RF.set(-s * 0.78f, -s * 0.54f, s * 0.78f, s * 0.54f);
                c.drawRoundRect(RF, s * 0.16f, s * 0.16f, S);
                PATH.reset();
                PATH.moveTo(-s * 0.72f, -s * 0.44f);
                PATH.lineTo(0, s * 0.10f);
                PATH.lineTo(s * 0.72f, -s * 0.44f);
                c.drawPath(PATH, S);
                break;
            }
            case "settings": {
                if (animate && !isShadow) c.rotate(t * 16f);
                c.drawCircle(0, 0, s * 0.34f, S);
                c.drawCircle(0, 0, s * 0.62f, S);
                for (int i = 0; i < 8; i++) {
                    c.save();
                    c.rotate(i * 45f);
                    c.drawLine(0, -s * 0.62f, 0, -s * 0.86f, S);
                    c.restore();
                }
                break;
            }
            case "files": {
                PATH.reset();
                PATH.moveTo(-s * 0.78f, -s * 0.48f);
                PATH.lineTo(-s * 0.22f, -s * 0.48f);
                PATH.lineTo(-s * 0.04f, -s * 0.28f);
                PATH.lineTo(s * 0.78f, -s * 0.28f);
                PATH.lineTo(s * 0.78f, s * 0.58f);
                PATH.lineTo(-s * 0.78f, s * 0.58f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                break;
            }
            case "notes": {
                RF.set(-s * 0.62f, -s * 0.74f, s * 0.62f, s * 0.74f);
                c.drawRoundRect(RF, s * 0.18f, s * 0.18f, S);
                c.drawLine(-s * 0.34f, -s * 0.30f, s * 0.34f, -s * 0.30f, S);
                c.drawLine(-s * 0.34f, 0f, s * 0.34f, 0f, S);
                c.drawLine(-s * 0.34f, s * 0.30f, s * 0.12f, s * 0.30f, S);
                break;
            }
            case "weather": {
                c.drawCircle(-s * 0.20f, -s * 0.26f, s * 0.30f, S);
                RF.set(-s * 0.62f, -s * 0.06f, s * 0.76f, s * 0.56f);
                P.setColor(softCol);
                c.drawRoundRect(RF, s * 0.32f, s * 0.32f, P);
                c.drawRoundRect(RF, s * 0.32f, s * 0.32f, S);
                break;
            }
            case "search": {
                c.drawCircle(-s * 0.14f, -s * 0.14f, s * 0.46f, S);
                c.drawLine(s * 0.20f, s * 0.20f, s * 0.68f, s * 0.68f, S);
                break;
            }
            case "plus": {
                c.drawLine(-s * 0.56f, 0, s * 0.56f, 0, S);
                c.drawLine(0, -s * 0.56f, 0, s * 0.56f, S);
                break;
            }
            case "flashlight": {
                PATH.reset();
                PATH.moveTo(-s * 0.40f, -s * 0.72f);
                PATH.lineTo(s * 0.40f, -s * 0.72f);
                PATH.lineTo(s * 0.20f, -s * 0.20f);
                PATH.lineTo(s * 0.20f, s * 0.74f);
                PATH.lineTo(-s * 0.20f, s * 0.74f);
                PATH.lineTo(-s * 0.20f, -s * 0.20f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                break;
            }
            case "lock": {
                RF.set(-s * 0.58f, -s * 0.10f, s * 0.58f, s * 0.74f);
                P.setColor(softCol);
                c.drawRoundRect(RF, s * 0.20f, s * 0.20f, P);
                c.drawRoundRect(RF, s * 0.20f, s * 0.20f, S);
                RF.set(-s * 0.34f, -s * 0.70f, s * 0.34f, s * 0.04f);
                c.drawArc(RF, 180f, 180f, false, S);
                break;
            }
            case "bell": {
                PATH.reset();
                PATH.moveTo(-s * 0.62f, s * 0.40f);
                PATH.lineTo(s * 0.62f, s * 0.40f);
                PATH.lineTo(s * 0.42f, -s * 0.18f);
                PATH.cubicTo(s * 0.42f, -s * 0.76f, -s * 0.42f, -s * 0.76f, -s * 0.42f, -s * 0.18f);
                PATH.close();
                P.setColor(softCol);
                c.drawPath(PATH, P);
                c.drawPath(PATH, S);
                c.drawCircle(0, s * 0.62f, s * 0.14f, P);
                break;
            }
            case "wifi": {
                for (int i = 1; i <= 3; i++) {
                    float r = s * (0.26f * i);
                    RF.set(-r, -r + s * 0.34f, r, r + s * 0.34f);
                    c.drawArc(RF, 222f, 96f, false, S);
                }
                c.drawCircle(0, s * 0.52f, s * 0.10f, P);
                break;
            }
            case "bluetooth": {
                PATH.reset();
                PATH.moveTo(-s * 0.34f, -s * 0.34f);
                PATH.lineTo(s * 0.34f, s * 0.34f);
                PATH.lineTo(0, s * 0.72f);
                PATH.lineTo(0, -s * 0.72f);
                PATH.lineTo(s * 0.34f, -s * 0.34f);
                PATH.lineTo(-s * 0.34f, s * 0.34f);
                c.drawPath(PATH, S);
                break;
            }
            default: {
                String ch = (label != null && !label.isEmpty()) ? label.substring(0, 1).toUpperCase() : "?";
                TXT.setTextSize(s * 1.1f);
                c.drawText(ch, 0, s * 0.36f, TXT);
                break;
            }
        }
        c.restore();
    }

    private static int tintedColorFor(String key) {
        switch (key) {
            case "whatsapp": return Color.parseColor("#B9FFD0");
            case "phone": return Color.parseColor("#C2F5DF");
            case "contacts": return Color.parseColor("#D4E4FF");
            case "messages": return Color.parseColor("#B5EEFF");
            case "youtube": return Color.parseColor("#FFC4C4");
            case "instagram": return Color.parseColor("#FFD1EE");
            case "telegram": return Color.parseColor("#BCE8FF");
            case "gemini": return Color.parseColor("#D5CCFF");
            case "rupee": return Color.parseColor("#DFC8FF");
            case "music": return Color.parseColor("#C8ECFF");
            case "maps": return Color.parseColor("#C6FFD9");
            case "photos": return Color.parseColor("#FFF0C2");
            default: return Color.parseColor("#EAF6FF");
        }
    }
}
