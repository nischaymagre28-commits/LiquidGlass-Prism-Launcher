package com.liquidglass.launcher.glass;

import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;

import com.liquidglass.launcher.core.Prefs;
import com.liquidglass.launcher.core.WallpaperEngine;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Renders the breathtaking Photo-1 tall prismatic chromatic-aberration glass clock (`07:42`)!
 * Uses custom double-contoured crystal tube paths with real wallpaper refraction inside the
 * hollow glass digits, prismatic RGB dispersion rims (cyan/emerald/gold/coral/violet),
 * beveled white specular highlights, floating convex glass-bead colon dots, plus 5 alternate styles.
 */
public final class PrismaticClockRenderer {
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chromaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint captionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path digitPath = new Path();
    private final Matrix localMat = new Matrix();
    private final Matrix sweepMat = new Matrix();
    private final RectF tmpRect = new RectF();
    private final Calendar cal = Calendar.getInstance();
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE, d MMM", Locale.getDefault());

    private final SweepGradient rainbowSweep;

    private static final int[] RAINBOW = {
            0xEE00F0FF, // cyan
            0xDD7CFF2A, // emerald
            0xFFFFE53B, // gold
            0xEEFF5E1A, // orange
            0xDDF038FF, // magenta
            0xEE00A6FF, // azure
            0xEE00F0FF
    };

    public PrismaticClockRenderer() {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        chromaPaint.setStyle(Paint.Style.STROKE);
        chromaPaint.setStrokeCap(Paint.Cap.ROUND);
        chromaPaint.setStrokeJoin(Paint.Join.ROUND);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));

        captionPaint.setTextAlign(Paint.Align.CENTER);
        captionPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        rainbowSweep = new SweepGradient(0, 0, RAINBOW, null);
    }

    public void drawClock(Canvas c, WallpaperEngine wp, Prefs prefs, GlassRenderer glass,
                          int viewW, int viewH,
                          float parallaxX, float parallaxY,
                          float tiltAngle, float animTime,
                          int overrideStyle, boolean showCaption, float alphaMul) {
        cal.setTimeInMillis(System.currentTimeMillis());
        int hour = prefs.clock24Hour() ? cal.get(Calendar.HOUR_OF_DAY) : cal.get(Calendar.HOUR);
        if (!prefs.clock24Hour() && hour == 0) hour = 12;
        int min = cal.get(Calendar.MINUTE);
        int sec = cal.get(Calendar.SECOND);

        String hStr = String.format(Locale.US, "%02d", hour);
        String mStr = String.format(Locale.US, "%02d", min);
        int style = overrideStyle >= 0 ? overrideStyle : prefs.clockStyle();

        float sizeScale = prefs.clockSizePct() / 100f;
        float stretchY = prefs.clockStretchY();
        float trans = prefs.clockTransparency();
        float chroma = prefs.clockChromatic();

        float centerY = viewH * prefs.clockVerticalPos() + viewH * 0.085f;
        float digitH = Math.min(viewH * 0.255f * sizeScale * (stretchY / 1.38f), viewH * 0.34f);
        float digitW = viewW * 0.195f * sizeScale;
        float colonW = viewW * 0.085f * sizeScale;
        float totalW = digitW * 4f + colonW;
        float startX = (viewW - totalW) * 0.5f;
        float topY = centerY - digitH * 0.5f;

        if (style == Prefs.CLOCK_ANALOG_FLOATING) {
            float rad = Math.min(viewW * 0.30f, digitH * 0.62f);
            glass.drawGlassBubble(c, wp, prefs, viewW * 0.5f, centerY, rad,
                    viewW * 0.5f, centerY, parallaxX, parallaxY,
                    Prefs.SHAPE_CIRCLE, tiltAngle, -1f, alphaMul);
            drawMiniAnalogHands(c, viewW * 0.5f, centerY, rad, cal, prefs.smoothSweepSecondHand(), alphaMul);
        } else if (style == Prefs.CLOCK_PRISMATIC_TALL) {
            // Photo 1 exact prismatic tall hollow crystal glass digits!
            float strokeOuter = Math.max(10f, digitW * 0.165f);
            drawPrismaticDigit(c, wp, hStr.charAt(0), startX, topY, digitW, digitH, strokeOuter, parallaxX, parallaxY, tiltAngle, chroma, trans, alphaMul);
            drawPrismaticDigit(c, wp, hStr.charAt(1), startX + digitW, topY, digitW, digitH, strokeOuter, parallaxX, parallaxY, tiltAngle + 14f, chroma, trans, alphaMul);

            // Two floating convex crystal glass-bead colon dots!
            float colonX = startX + digitW * 2f + colonW * 0.5f;
            float dotR = Math.max(11f, digitW * 0.135f);
            float pulse = prefs.animateIcons() ? (1f + 0.04f * (float) Math.sin(animTime * 2.4f)) : 1f;
            glass.drawGlassBubble(c, wp, prefs, colonX, centerY - digitH * 0.22f, dotR * pulse,
                    colonX, centerY - digitH * 0.22f, parallaxX, parallaxY, Prefs.SHAPE_CIRCLE, tiltAngle, -1f, alphaMul);
            glass.drawGlassBubble(c, wp, prefs, colonX, centerY + digitH * 0.22f, dotR * pulse,
                    colonX, centerY + digitH * 0.22f, parallaxX, parallaxY, Prefs.SHAPE_CIRCLE, tiltAngle + 25f, -1f, alphaMul);

            drawPrismaticDigit(c, wp, mStr.charAt(0), startX + digitW * 2f + colonW, topY, digitW, digitH, strokeOuter, parallaxX, parallaxY, tiltAngle + 28f, chroma, trans, alphaMul);
            drawPrismaticDigit(c, wp, mStr.charAt(1), startX + digitW * 3f + colonW, topY, digitW, digitH, strokeOuter, parallaxX, parallaxY, tiltAngle + 42f, chroma, trans, alphaMul);
        } else {
            // Styled alternate glass clocks (Frosted Bold, Liquid Outline, Neon Chromatic, Minimal Thin)
            String text = hStr + ":" + mStr + (prefs.clockShowSeconds() ? String.format(Locale.US, ":%02d", sec) : "");
            textPaint.setTextSize(digitH * 0.92f);
            switch (style) {
                case Prefs.CLOCK_FROSTED_BOLD:
                    textPaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
                    break;
                case Prefs.CLOCK_MINIMAL_THIN:
                    textPaint.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
                    break;
                default:
                    textPaint.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
                    break;
            }
            c.save();
            c.translate(viewW * 0.5f, centerY + digitH * 0.31f);
            c.scale(1.0f, Math.max(0.85f, stretchY * 0.85f));
            if (style == Prefs.CLOCK_LIQUID_OUTLINE || style == Prefs.CLOCK_NEON_CHROMATIC) {
                textPaint.setStyle(Paint.Style.STROKE);
                textPaint.setStrokeWidth(style == Prefs.CLOCK_NEON_CHROMATIC ? 9f : 5.5f);
                sweepMat.setRotate(tiltAngle + animTime * 18f, 0, -digitH * 0.3f);
                rainbowSweep.setLocalMatrix(sweepMat);
                textPaint.setShader(rainbowSweep);
                textPaint.setAlpha((int) (235 * chroma * alphaMul));
                c.drawText(text, 0, 0, textPaint);
                textPaint.setShader(null);
            }
            textPaint.setStyle(Paint.Style.FILL);
            textPaint.setShadowLayer(22f, 0, 6f, Color.argb((int) (95 * alphaMul), 0, 0, 0));
            textPaint.setColor(Color.argb((int) ((style == Prefs.CLOCK_LIQUID_OUTLINE ? 85 : 215 * trans + 30) * alphaMul), 255, 255, 255));
            c.drawText(text, 0, 0, textPaint);
            textPaint.clearShadowLayer();
            c.restore();
        }

        // Caption ("Clock" / Date) directly below digits matching Photo 1!
        float capY = topY + digitH + viewH * 0.032f;
        captionPaint.setTextSize(viewW * 0.034f);
        captionPaint.setShadowLayer(8f, 0, 2f, Color.argb((int) (130 * alphaMul), 255, 255, 255));
        if (prefs.clockShowDate()) {
            captionPaint.setColor(Color.argb((int) (235 * alphaMul), 255, 255, 255));
            captionPaint.setShadowLayer(10f, 0, 2f, Color.argb((int) (165 * alphaMul), 0, 0, 0));
            c.drawText(dateFmt.format(cal.getTime()), viewW * 0.5f, capY, captionPaint);
        } else if (showCaption) {
            captionPaint.setColor(Color.argb((int) (220 * alphaMul), 18, 22, 28));
            c.drawText("Clock", viewW * 0.5f, capY, captionPaint);
        }
        captionPaint.clearShadowLayer();
    }

    /**
     * Draws a single tall rounded-geometric faceted prismatic glass digit (0–9) with:
     * 1. Soft translucent drop shadow
     * 2. Refracted wallpaper sampled inside thick crystal stroke
     * 3. Multi-pass rainbow chromatic aberration edges (left/right offset RGB dispersion!)
     * 4. Bright specular white glass highlight edge
     * 5. Razor-sharp dark inner facet contour
     */
    private void drawPrismaticDigit(Canvas c, WallpaperEngine wp, char digit,
                                    float x, float y, float w, float h, float tubeWidth,
                                    float parallaxX, float parallaxY, float tiltAngle,
                                    float chroma, float trans, float alphaMul) {
        buildTallDigitPath(digitPath, digit, x + w * 0.14f, y + h * 0.03f, w * 0.72f, h * 0.94f);

        // 1. Subtle soft glass drop shadow
        strokePaint.setShader(null);
        strokePaint.setColor(Color.argb((int) (58 * alphaMul), 15, 20, 28));
        strokePaint.setStrokeWidth(tubeWidth * 1.18f);
        c.save();
        c.translate(3f, 8f);
        c.drawPath(digitPath, strokePaint);
        c.restore();

        // 2. Optical refracted wallpaper sampled directly through the thick glass digit!
        BitmapShader shader = wp.getSharpShader();
        if (shader != null) {
            localMat.reset();
            localMat.setTranslate(-wp.getPadX() + parallaxX, -wp.getPadY() + parallaxY);
            localMat.postScale(1.18f, 1.10f, x + w * 0.5f, y + h * 0.5f);
            shader.setLocalMatrix(localMat);
            fillPaint.setStyle(Paint.Style.STROKE);
            fillPaint.setStrokeCap(Paint.Cap.ROUND);
            fillPaint.setStrokeJoin(Paint.Join.ROUND);
            fillPaint.setStrokeWidth(tubeWidth);
            fillPaint.setShader(shader);
            fillPaint.setAlpha((int) (230 * alphaMul));
            c.drawPath(digitPath, fillPaint);
            fillPaint.setShader(null);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        // 3. Translucent frosted glass core tint
        strokePaint.setColor(Color.argb((int) (Math.min(180, (92f + trans * 65f)) * alphaMul), 245, 250, 255));
        strokePaint.setStrokeWidth(tubeWidth * 0.88f);
        c.drawPath(digitPath, strokePaint);

        // 4. Prismatic Chromatic Dispersion — slightly offset Cyan & Warm Gold/Orange edge channels!
        if (chroma > 0.05f) {
            float disp = Math.max(2.0f, tubeWidth * 0.14f * chroma);
            // Outer rainbow sweep bevel
            sweepMat.setRotate(tiltAngle + 28f, 0, 0);
            sweepMat.postTranslate(x + w * 0.5f, y + h * 0.5f);
            rainbowSweep.setLocalMatrix(sweepMat);

            chromaPaint.setShader(rainbowSweep);
            chromaPaint.setAlpha((int) (Math.min(255, 210 * chroma * alphaMul)));
            chromaPaint.setStrokeWidth(tubeWidth * 1.04f);
            c.drawPath(digitPath, chromaPaint);

            // Inner cyan edge shift
            chromaPaint.setShader(null);
            chromaPaint.setColor(Color.argb((int) (135 * chroma * alphaMul), 0, 229, 255));
            chromaPaint.setStrokeWidth(Math.max(2.2f, tubeWidth * 0.16f));
            c.save();
            c.translate(-disp, -disp * 0.4f);
            c.drawPath(digitPath, chromaPaint);
            c.restore();

            // Inner warm amber/coral edge shift
            chromaPaint.setColor(Color.argb((int) (135 * chroma * alphaMul), 255, 160, 25));
            c.save();
            c.translate(disp, disp * 0.45f);
            c.drawPath(digitPath, chromaPaint);
            c.restore();
        }

        // 5. Clear inner refractive glass channel (creates the unmistakable hollow faceted glass look!)
        if (shader != null) {
            localMat.reset();
            localMat.setTranslate(-wp.getPadX() + parallaxX + 10f, -wp.getPadY() + parallaxY - 8f);
            localMat.postScale(1.06f, 1.04f, x + w * 0.5f, y + h * 0.5f);
            shader.setLocalMatrix(localMat);
            fillPaint.setStyle(Paint.Style.STROKE);
            fillPaint.setStrokeWidth(tubeWidth * 0.58f);
            fillPaint.setShader(shader);
            fillPaint.setAlpha((int) (205 * alphaMul));
            c.drawPath(digitPath, fillPaint);
            fillPaint.setShader(null);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        // 6. Crisp bright internal specular gleam + dark faceted edge lines
        strokePaint.setShader(new LinearGradient(x, y, x + w, y + h,
                new int[]{
                        Color.argb((int) (245 * alphaMul), 255, 255, 255),
                        Color.argb((int) (110 * alphaMul), 240, 248, 255),
                        Color.argb((int) (230 * alphaMul), 255, 255, 255)
                },
                null, Shader.TileMode.CLAMP));
        strokePaint.setStrokeWidth(tubeWidth * 0.24f);
        c.save();
        c.translate(-tubeWidth * 0.14f, -tubeWidth * 0.12f);
        c.drawPath(digitPath, strokePaint);
        c.restore();
        strokePaint.setShader(null);

        // Thin sharp crystal edge outline
        strokePaint.setColor(Color.argb((int) (125 * alphaMul), 25, 32, 42));
        strokePaint.setStrokeWidth(Math.max(1.8f, tubeWidth * 0.08f));
        c.save();
        c.translate(tubeWidth * 0.24f, tubeWidth * 0.20f);
        c.drawPath(digitPath, strokePaint);
        c.restore();
    }

    /**
     * Custom sleek tall narrow geometric digit outlines matching Photo 1 (`07:42`).
     */
    private void buildTallDigitPath(Path p, char d, float l, float t, float w, float h) {
        p.reset();
        float r = l + w;
        float b = t + h;
        float cx = l + w * 0.5f;
        float my = t + h * 0.5f;
        float rad = w * 0.48f;
        switch (d) {
            case '0':
                tmpRect.set(l, t, r, b);
                p.addRoundRect(tmpRect, rad, rad, Path.Direction.CW);
                break;
            case '1':
                p.moveTo(l + w * 0.22f, t + h * 0.14f);
                p.lineTo(cx + w * 0.06f, t);
                p.lineTo(cx + w * 0.06f, b);
                break;
            case '2':
                tmpRect.set(l, t, r, t + h * 0.44f);
                p.addArc(tmpRect, 185f, 195f);
                p.lineTo(l, b);
                p.lineTo(r, b);
                break;
            case '3':
                tmpRect.set(l, t, r, my);
                p.addArc(tmpRect, 195f, 255f);
                tmpRect.set(l, my, r, b);
                p.arcTo(tmpRect, 270f, 255f);
                break;
            case '4':
                p.moveTo(r - w * 0.12f, b);
                p.lineTo(r - w * 0.12f, t);
                p.lineTo(l, t + h * 0.64f);
                p.lineTo(r, t + h * 0.64f);
                break;
            case '5':
                p.moveTo(r, t);
                p.lineTo(l + w * 0.04f, t);
                p.lineTo(l, t + h * 0.46f);
                tmpRect.set(l, t + h * 0.40f, r, b);
                p.arcTo(tmpRect, 210f, 295f);
                break;
            case '6':
                p.moveTo(r - w * 0.08f, t + h * 0.08f);
                p.quadTo(l, t, l, my + h * 0.12f);
                p.lineTo(l, b - rad);
                tmpRect.set(l, t + h * 0.44f, r, b);
                p.addOval(tmpRect, Path.Direction.CW);
                break;
            case '7':
                p.moveTo(l, t);
                p.lineTo(r, t);
                p.lineTo(l + w * 0.22f, b);
                break;
            case '8':
                tmpRect.set(l + w * 0.04f, t, r - w * 0.04f, my);
                p.addOval(tmpRect, Path.Direction.CW);
                tmpRect.set(l, my, r, b);
                p.addOval(tmpRect, Path.Direction.CW);
                break;
            case '9':
                tmpRect.set(l, t, r, t + h * 0.56f);
                p.addOval(tmpRect, Path.Direction.CW);
                p.moveTo(r, t + h * 0.28f);
                p.lineTo(r, b - rad * 0.8f);
                p.quadTo(r, b, l + w * 0.20f, b - h * 0.04f);
                break;
        }
    }

    private void drawMiniAnalogHands(Canvas c, float cx, float cy, float r, Calendar cal, boolean sweep, float alphaMul) {
        float sec = cal.get(Calendar.SECOND) + (sweep ? cal.get(Calendar.MILLISECOND) / 1000f : 0f);
        float min = cal.get(Calendar.MINUTE) + sec / 60f;
        float hr = (cal.get(Calendar.HOUR) + min / 60f) * 30f;

        strokePaint.setShader(null);
        strokePaint.setColor(Color.argb((int) (235 * alphaMul), 255, 255, 255));
        strokePaint.setStrokeWidth(Math.max(4f, r * 0.065f));
        c.save();
        c.translate(cx, cy);
        for (int i = 0; i < 12; i++) {
            c.save();
            c.rotate(i * 30f);
            c.drawLine(0, -r * 0.88f, 0, -r * (i % 3 == 0 ? 0.72f : 0.80f), strokePaint);
            c.restore();
        }
        // Hour hand
        c.save();
        c.rotate(hr);
        strokePaint.setStrokeWidth(Math.max(6f, r * 0.08f));
        c.drawLine(0, 0, 0, -r * 0.48f, strokePaint);
        c.restore();
        // Minute hand
        c.save();
        c.rotate(min * 6f);
        strokePaint.setStrokeWidth(Math.max(4.5f, r * 0.055f));
        c.drawLine(0, 0, 0, -r * 0.68f, strokePaint);
        c.restore();
        // Red second hand
        c.save();
        c.rotate(sec * 6f);
        strokePaint.setColor(Color.argb((int) (245 * alphaMul), 255, 45, 45));
        strokePaint.setStrokeWidth(Math.max(2.5f, r * 0.025f));
        c.drawLine(0, r * 0.14f, 0, -r * 0.76f, strokePaint);
        c.restore();
        glowPaint.setColor(Color.argb((int) (255 * alphaMul), 255, 45, 45));
        c.drawCircle(0, 0, r * 0.055f, glowPaint);
        c.restore();
    }
}
