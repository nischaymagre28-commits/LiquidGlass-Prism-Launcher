package com.liquidglass.launcher.glass;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import com.liquidglass.launcher.core.Prefs;

import java.util.Random;

/**
 * Water-drop concentric ripple & ambient raindrop animation engine.
 * Fully pooled fixed-size arrays -> zero GC allocations inside onDraw()!
 */
public final class WaterFxEngine {
    private static final int MAX_RIPPLES = 16;
    private static final int MAX_DROPS = 28;

    private final float[] rx = new float[MAX_RIPPLES];
    private final float[] ry = new float[MAX_RIPPLES];
    private final float[] rAge = new float[MAX_RIPPLES];
    private final float[] rMax = new float[MAX_RIPPLES];
    private final boolean[] rActive = new boolean[MAX_RIPPLES];
    private final boolean[] rBurst = new boolean[MAX_RIPPLES];
    private int rippleHead = 0;

    // Ambient glass raindrops
    private final float[] dx = new float[MAX_DROPS];
    private final float[] dy = new float[MAX_DROPS];
    private final float[] dr = new float[MAX_DROPS];
    private final float[] dSpeed = new float[MAX_DROPS];
    private boolean dropsInited = false;

    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();

    public WaterFxEngine() {
        ringPaint.setStyle(Paint.Style.STROKE);
        specPaint.setStyle(Paint.Style.FILL);
    }

    public void spawnRipple(float x, float y, float maxRadius, boolean isTapBurst) {
        int i = rippleHead;
        rippleHead = (rippleHead + 1) % MAX_RIPPLES;
        rx[i] = x;
        ry[i] = y;
        rAge[i] = 0f;
        rMax[i] = maxRadius;
        rActive[i] = true;
        rBurst[i] = isTapBurst;
    }

    public boolean hasActiveRipples() {
        for (int i = 0; i < MAX_RIPPLES; i++) {
            if (rActive[i]) return true;
        }
        return false;
    }

    public void update(float dt, int viewW, int viewH, Prefs prefs) {
        float dur = 0.78f;
        for (int i = 0; i < MAX_RIPPLES; i++) {
            if (!rActive[i]) continue;
            rAge[i] += dt / dur;
            if (rAge[i] >= 1f) {
                rActive[i] = false;
            }
        }

        if (prefs.ambientRaindrops() && viewW > 0 && viewH > 0) {
            if (!dropsInited) {
                for (int i = 0; i < MAX_DROPS; i++) {
                    dx[i] = rnd.nextFloat() * viewW;
                    dy[i] = rnd.nextFloat() * viewH;
                    dr[i] = 5f + rnd.nextFloat() * 14f;
                    dSpeed[i] = 28f + rnd.nextFloat() * 92f;
                }
                dropsInited = true;
            }
            for (int i = 0; i < MAX_DROPS; i++) {
                dy[i] += dSpeed[i] * dt;
                dx[i] += (float) Math.sin(dy[i] * 0.015f + i) * 8f * dt;
                if (dy[i] - dr[i] > viewH) {
                    dy[i] = -dr[i] * 2f;
                    dx[i] = rnd.nextFloat() * viewW;
                }
            }
        }
    }

    public void draw(Canvas c, Prefs prefs) {
        if (prefs.ambientRaindrops() && dropsInited) {
            for (int i = 0; i < MAX_DROPS; i++) {
                float x = dx[i], y = dy[i], r = dr[i];
                fillPaint.setShader(new RadialGradient(x - r * 0.3f, y - r * 0.3f, r * 1.1f,
                        new int[]{0xBBFFFFFF, 0x33D8F4FF, 0x55001E38},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, r, fillPaint);
                fillPaint.setShader(null);
                ringPaint.setColor(0x88FFFFFF);
                ringPaint.setStrokeWidth(1.2f);
                c.drawCircle(x, y, r, ringPaint);
                specPaint.setColor(0xD8FFFFFF);
                c.drawCircle(x - r * 0.28f, y - r * 0.28f, r * 0.22f, specPaint);
            }
        }

        if (!prefs.waterDropRipple()) return;
        float intensity = prefs.rippleIntensity();
        float sizeMul = prefs.rippleSize();

        for (int i = 0; i < MAX_RIPPLES; i++) {
            if (!rActive[i]) continue;
            float p = rAge[i];
            float ease = 1f - (1f - p) * (1f - p) * (1f - p);
            float fade = (1f - p) * (1f - p) * intensity;
            float maxR = rMax[i] * sizeMul;
            float x = rx[i], y = ry[i];

            // Outer primary water wave crest (cyan-white glass highlight)
            float rad1 = Math.max(4f, maxR * ease);
            ringPaint.setStrokeWidth(Math.max(1.5f, (rBurst[i] ? 7.5f : 5.0f) * (1f - p * 0.65f)));
            ringPaint.setColor(Color.argb((int) (Math.min(220, 175 * fade)), 255, 255, 255));
            c.drawCircle(x, y, rad1, ringPaint);

            // Subtle chromatic outer refraction ring
            ringPaint.setStrokeWidth(Math.max(1.0f, 3.0f * (1f - p * 0.5f)));
            ringPaint.setColor(Color.argb((int) (Math.min(180, 130 * fade)), 92, 225, 255));
            c.drawCircle(x, y, rad1 + 3.5f, ringPaint);

            // Secondary trailing water ripple
            if (p > 0.14f) {
                float p2 = (p - 0.14f) / 0.86f;
                float ease2 = 1f - (1f - p2) * (1f - p2);
                float rad2 = Math.max(2f, maxR * 0.72f * ease2);
                ringPaint.setStrokeWidth(Math.max(1.0f, 3.6f * (1f - p2)));
                ringPaint.setColor(Color.argb((int) (Math.min(165, 115 * (1f - p2) * intensity)), 255, 232, 200));
                c.drawCircle(x, y, rad2, ringPaint);
            }

            // Soft refractive droplet glint center on tap burst
            if (rBurst[i] && p < 0.45f) {
                float gp = 1f - p / 0.45f;
                fillPaint.setShader(new RadialGradient(x, y, rad1 * 0.55f + 4f,
                        new int[]{Color.argb((int) (95 * gp * intensity), 255, 255, 255), 0x00FFFFFF},
                        null, Shader.TileMode.CLAMP));
                c.drawCircle(x, y, rad1 * 0.55f + 4f, fillPaint);
                fillPaint.setShader(null);
            }
        }
    }
}
