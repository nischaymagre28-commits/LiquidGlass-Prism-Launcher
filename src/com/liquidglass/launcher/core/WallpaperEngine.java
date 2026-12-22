package com.liquidglass.launcher.core;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.DisplayMetrics;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Random;

/**
 * Manages Wallpaper + Layered Depth Cutout Foreground Mask + Pre-cached Blurred Backdrops.
 *
 * Includes 5 high-craft procedural Depth Wallpaper presets (Cherry Blossom Garden inspired
 * by the user's reference photo, Alpine Peaks, Midnight Aurora, Golden Sunset, Crystal Ocean)
 * — each generating real separated Background and Foreground cutout bitmaps so the behind-subject
 * Depth Clock works instantaneously out of the box, AND full support for custom gallery photos
 * with Auto Subject / Horizon Split / Custom Brush Mask editing!
 */
public final class WallpaperEngine {
    public static final String[] PRESET_NAMES = {
            "Blossom Garden",
            "Alpine Depth",
            "Aurora Peaks",
            "Golden Horizon",
            "Crystal Wave"
    };

    public static final String CUSTOM_WALLPAPER_FILE = "custom_wallpaper.jpg";
    public static final String CUSTOM_MASK_FILE = "custom_depth_mask.png";

    private final Context ctx;
    private int width, height;

    private Bitmap sharpBg;           // Full-res background sized slightly larger for parallax
    private Bitmap blurredBg;         // Pre-blurred downsampled backdrop (Widgets / Notif Center / Drawer)
    private Bitmap foregroundCutout;  // Alpha-masked foreground layer drawn OVER the depth clock!
    private BitmapShader sharpShader;
    private final Matrix shaderMatrix = new Matrix();
    private int padX, padY;           // Parallax bleed margin

    private int lastPreset = -1;
    private boolean lastUseCustom = false;
    private boolean lastUseSystem = false;
    private int lastMaskMode = -1;
    private float lastHorizon = -1f;
    private float lastBlur = -1f;
    private long lastCustomStamp = -1L;
    private long lastMaskStamp = -1L;

    public WallpaperEngine(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getPadX() { return padX; }
    public int getPadY() { return padY; }
    public Bitmap getSharpBg() { return sharpBg; }
    public Bitmap getBlurredBg() { return blurredBg; }
    public Bitmap getForegroundCutout() { return foregroundCutout; }
    public BitmapShader getSharpShader() { return sharpShader; }

    public void ensureLoaded(int viewW, int viewH, Prefs prefs) {
        if (viewW <= 0 || viewH <= 0) return;

        File customFile = new File(ctx.getFilesDir(), CUSTOM_WALLPAPER_FILE);
        File maskFile = new File(ctx.getFilesDir(), CUSTOM_MASK_FILE);
        long cStamp = customFile.exists() ? customFile.lastModified() : 0L;
        long mStamp = maskFile.exists() ? maskFile.lastModified() : 0L;

        int preset = prefs.wallpaperPreset();
        boolean useCustom = prefs.useCustomWallpaper() && customFile.exists();
        boolean useSystem = prefs.useSystemWallpaper() && !useCustom;
        int maskMode = prefs.depthMaskMode();
        float horizon = prefs.depthHorizonY();
        float blurR = prefs.widgetsBackdropBlur();

        boolean sizeChanged = (viewW != width || viewH != height);
        boolean bgChanged = sizeChanged || preset != lastPreset || useCustom != lastUseCustom
                || useSystem != lastUseSystem || cStamp != lastCustomStamp;
        boolean maskChanged = bgChanged || maskMode != lastMaskMode
                || Math.abs(horizon - lastHorizon) > 0.005f || mStamp != lastMaskStamp;
        boolean blurChanged = bgChanged || Math.abs(blurR - lastBlur) > 0.5f;

        if (!bgChanged && !maskChanged && !blurChanged && sharpBg != null) return;

        width = viewW;
        height = viewH;
        // 4% parallax bleed around edges so gyro 3D never shows black borders
        padX = Math.max(24, (int) (viewW * 0.045f));
        padY = Math.max(28, (int) (viewH * 0.045f));
        int fullW = viewW + padX * 2;
        int fullH = viewH + padY * 2;

        if (bgChanged) {
            Bitmap base = null;
            if (useCustom) {
                base = loadScaledFile(customFile, fullW, fullH);
            } else if (useSystem) {
                base = tryLoadSystemWallpaper(fullW, fullH);
            }
            if (base == null) {
                base = renderPreset(preset, fullW, fullH, false);
            }
            if (sharpBg != null && !sharpBg.isRecycled()) sharpBg.recycle();
            sharpBg = base;
            sharpShader = new BitmapShader(sharpBg, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            lastPreset = preset;
            lastUseCustom = useCustom;
            lastUseSystem = useSystem;
            lastCustomStamp = cStamp;
        }

        if (blurChanged && sharpBg != null) {
            if (blurredBg != null && !blurredBg.isRecycled()) blurredBg.recycle();
            blurredBg = FastBlur.createScaledBlur(sharpBg, fullW, fullH, Math.max(4, (int) blurR));
            lastBlur = blurR;
        }

        if (maskChanged && sharpBg != null) {
            if (foregroundCutout != null && !foregroundCutout.isRecycled()) foregroundCutout.recycle();
            if (maskMode == Prefs.MASK_OFF) {
                foregroundCutout = null;
            } else if (!useCustom && !useSystem && maskMode == Prefs.MASK_AUTO_SUBJECT) {
                // Built-in presets have mathematically crisp layered foreground silhouettes!
                foregroundCutout = renderPreset(preset, fullW, fullH, true);
            } else if (maskMode == Prefs.MASK_CUSTOM_BRUSH && maskFile.exists()) {
                foregroundCutout = applyExternalMask(sharpBg, maskFile, fullW, fullH);
            } else if (maskMode == Prefs.MASK_HORIZON_SPLIT) {
                foregroundCutout = createHorizonCutout(sharpBg, horizon);
            } else {
                foregroundCutout = createAutoPortraitCutout(sharpBg, horizon);
            }
            lastMaskMode = maskMode;
            lastHorizon = horizon;
            lastMaskStamp = mStamp;
        }
    }

    public void forceReload() {
        lastPreset = -1;
        lastCustomStamp = -1L;
        lastMaskStamp = -1L;
    }

    public void bindShaderAt(float parallaxX, float parallaxY) {
        if (sharpShader == null) return;
        shaderMatrix.setTranslate(-padX + parallaxX, -padY + parallaxY);
        sharpShader.setLocalMatrix(shaderMatrix);
    }

    public boolean saveCustomWallpaperFromUri(Uri uri) {
        try {
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            int reqW = Math.max(1080, dm.widthPixels);
            int reqH = Math.max(1920, dm.heightPixels);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(is, null, opts);
            }
            int sample = 1;
            while (opts.outWidth / sample > reqW * 1.5f || opts.outHeight / sample > reqH * 1.5f) {
                sample *= 2;
            }
            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = sample;
            Bitmap decoded;
            try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
                decoded = BitmapFactory.decodeStream(is, null, decodeOpts);
            }
            if (decoded == null) return false;

            File out = new File(ctx.getFilesDir(), CUSTOM_WALLPAPER_FILE);
            try (FileOutputStream fos = new FileOutputStream(out)) {
                decoded.compress(Bitmap.CompressFormat.JPEG, 92, fos);
            }
            decoded.recycle();
            Prefs.get(ctx).setUseCustomWallpaper(true);
            Prefs.get(ctx).setUseSystemWallpaper(false);
            forceReload();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private Bitmap loadScaledFile(File file, int targetW, int targetH) {
        try {
            Bitmap raw = BitmapFactory.decodeFile(file.getAbsolutePath());
            if (raw == null) return null;
            Bitmap out = centerCrop(raw, targetW, targetH);
            if (out != raw) raw.recycle();
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap tryLoadSystemWallpaper(int targetW, int targetH) {
        try {
            WallpaperManager wm = WallpaperManager.getInstance(ctx);
            Drawable d = wm.getDrawable();
            if (d instanceof BitmapDrawable) {
                Bitmap b = ((BitmapDrawable) d).getBitmap();
                if (b != null) return centerCrop(b, targetW, targetH);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private Bitmap centerCrop(Bitmap src, int targetW, int targetH) {
        float scale = Math.max((float) targetW / src.getWidth(), (float) targetH / src.getHeight());
        int sw = Math.round(src.getWidth() * scale);
        int sh = Math.round(src.getHeight() * scale);
        Bitmap out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        int dx = (targetW - sw) / 2;
        int dy = (targetH - sh) / 2;
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        c.drawBitmap(src, null, new Rect(dx, dy, dx + sw, dy + sh), p);
        return out;
    }

    private Bitmap applyExternalMask(Bitmap bg, File maskFile, int w, int h) {
        try {
            Bitmap mask = BitmapFactory.decodeFile(maskFile.getAbsolutePath());
            if (mask == null) return null;
            Bitmap scaledMask = Bitmap.createScaledBitmap(mask, w, h, true);
            if (scaledMask != mask) mask.recycle();

            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(bg, 0, 0, p);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            c.drawBitmap(scaledMask, 0, 0, p);
            scaledMask.recycle();
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap createHorizonCutout(Bitmap bg, float horizonY) {
        int w = bg.getWidth(), h = bg.getHeight();
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawBitmap(bg, 0, 0, p);
        float y = h * horizonY;
        float feather = h * 0.04f;
        Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        mask.setShader(new LinearGradient(0, y - feather, 0, y + feather,
                new int[]{0x00000000, 0xFF000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, mask);
        return out;
    }

    /**
     * Heuristic subject-dome cutout for portrait/group photos: lifts the central subject area
     * slightly above the horizon line with feathered edges so digits naturally sit behind heads/shoulders.
     */
    private Bitmap createAutoPortraitCutout(Bitmap bg, float horizonY) {
        int w = bg.getWidth(), h = bg.getHeight();
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawBitmap(bg, 0, 0, p);

        // Build feathered mask bitmap
        Bitmap maskBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas mc = new Canvas(maskBmp);
        Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Subtle curved arch over center-bottom (matches standing portrait framing)
        float archTop = h * Math.max(0.24f, Math.min(0.62f, horizonY));
        mp.setShader(new LinearGradient(0, archTop + h * 0.03f, 0, archTop + h * 0.14f,
                new int[]{0x00000000, 0xFFFFFFFF}, null, Shader.TileMode.CLAMP));
        mc.drawRect(0, archTop, w, h, mp);

        // Soft subject mound
        mp.setShader(new RadialGradient(w * 0.5f, archTop + h * 0.22f, w * 0.56f,
                new int[]{0xEEFFFFFF, 0xB8FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        mc.drawOval(w * 0.06f, archTop - h * 0.03f, w * 0.94f, archTop + h * 0.50f, mp);

        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        c.drawBitmap(maskBmp, 0, 0, p);
        maskBmp.recycle();
        return out;
    }

    /**
     * Generates gorgeous high-resolution layered wallpapers with REAL foreground depth cutout!
     */
    private Bitmap renderPreset(int preset, int w, int h, boolean foregroundOnly) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random rnd = new Random(1337 + preset * 77L);

        switch (preset % PRESET_NAMES.length) {
            case 0: // Blossom Garden (Photo-1 luminous cherry blossom atmosphere!)
                drawBlossomGarden(c, p, w, h, rnd, foregroundOnly);
                break;
            case 1: // Alpine Depth
                drawAlpineDepth(c, p, w, h, rnd, foregroundOnly);
                break;
            case 2: // Aurora Peaks
                drawAuroraPeaks(c, p, w, h, rnd, foregroundOnly);
                break;
            case 3: // Golden Horizon
                drawGoldenHorizon(c, p, w, h, rnd, foregroundOnly);
                break;
            default: // Crystal Wave
                drawCrystalWave(c, p, w, h, rnd, foregroundOnly);
                break;
        }
        return bmp;
    }

    private void drawBlossomGarden(Canvas c, Paint p, int w, int h, Random rnd, boolean fgOnly) {
        if (!fgOnly) {
            // Soft luminous sunlit canopy sky
            p.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{0xFFF4F7EC, 0xFFDFE8D5, 0xFF9BAA8B, 0xFF566B4F, 0xFF2D3C2B},
                    new float[]{0f, 0.30f, 0.56f, 0.78f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            // Warm sun bokeh glow through top canopy
            p.setShader(new RadialGradient(w * 0.48f, h * 0.18f, w * 0.65f,
                    new int[]{0xE8FFFFFF, 0x99F8FBE8, 0x00FFFFFF},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h * 0.6f, p);
            p.setShader(null);

            // Distant misty pathway & garden lawn
            Path path = new Path();
            path.moveTo(w * 0.44f, h * 0.52f);
            path.lineTo(w * 0.56f, h * 0.52f);
            path.lineTo(w * 0.82f, h);
            path.lineTo(w * 0.18f, h);
            path.close();
            p.setShader(new LinearGradient(0, h * 0.52f, 0, h,
                    new int[]{0xFFD0D5C8, 0xFF8C9482, 0xFF5B5E52}, null, Shader.TileMode.CLAMP));
            c.drawPath(path, p);
            p.setShader(null);

            // Soft white canopy blossoms behind clock
            for (int i = 0; i < 190; i++) {
                float bx = rnd.nextFloat() * w;
                float by = rnd.nextFloat() * h * 0.46f;
                float br = w * (0.015f + rnd.nextFloat() * 0.055f);
                int alpha = 75 + rnd.nextInt(135);
                p.setColor(Color.argb(alpha, 245 + rnd.nextInt(10), 248 + rnd.nextInt(7), 235 + rnd.nextInt(18)));
                c.drawCircle(bx, by, br, p);
            }

            // Darker tree branches arching across for crisp glass refraction contrast!
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < 9; i++) {
                p.setStrokeWidth(w * (0.008f + rnd.nextFloat() * 0.014f));
                p.setColor(Color.argb(140, 48 + rnd.nextInt(25), 52 + rnd.nextInt(20), 40 + rnd.nextInt(15)));
                Path b = new Path();
                float sx = (i % 2 == 0) ? -w * 0.05f : w * 1.05f;
                float sy = h * (0.12f + rnd.nextFloat() * 0.34f);
                b.moveTo(sx, sy);
                b.quadTo(w * 0.5f, sy - h * 0.06f + rnd.nextFloat() * h * 0.14f,
                        w * (0.28f + rnd.nextFloat() * 0.44f), sy + rnd.nextFloat() * h * 0.08f);
                c.drawPath(b, p);
            }
            p.setStyle(Paint.Style.FILL);
        }

        // FOREGROUND LAYER (overlaps bottom edge of Prismatic Depth Clock!)
        // Lush arched floral branches framing lower corners + dark rich central rose/botanical silhouette
        int[] trunkColors = {0xFF28382B, 0xFF314434, 0xFF3D5340};
        for (int t = 0; t < 2; t++) {
            float tx = t == 0 ? w * 0.08f : w * 0.92f;
            p.setColor(trunkColors[t]);
            Path trunk = new Path();
            trunk.moveTo(tx - w * 0.06f, h);
            trunk.quadTo(tx + (t == 0 ? w * 0.06f : -w * 0.06f), h * 0.65f, tx + (t == 0 ? w * 0.02f : -w * 0.02f), h * 0.40f);
            trunk.lineTo(tx + (t == 0 ? w * 0.08f : -w * 0.08f), h * 0.40f);
            trunk.quadTo(tx + (t == 0 ? w * 0.14f : -w * 0.14f), h * 0.68f, tx + w * 0.09f, h);
            trunk.close();
            c.drawPath(trunk, p);
        }

        // Foreground arched mountain/hedge silhouette that peeks up to overlap bottom of clock digits
        Path arch = new Path();
        arch.moveTo(0, h);
        arch.lineTo(0, h * 0.56f);
        arch.cubicTo(w * 0.18f, h * 0.44f, w * 0.30f, h * 0.36f, w * 0.50f, h * 0.32f);
        arch.cubicTo(w * 0.70f, h * 0.36f, w * 0.82f, h * 0.44f, w, h * 0.56f);
        arch.lineTo(w, h);
        arch.close();
        p.setShader(new LinearGradient(0, h * 0.32f, 0, h,
                new int[]{0xFF2E493C, 0xFF1F312B, 0xFF141E1C}, null, Shader.TileMode.CLAMP));
        c.drawPath(arch, p);
        p.setShader(null);

        // Soft glowing petal highlights right along foreground crest for realistic depth edge
        for (int i = 0; i < 65; i++) {
            float t = rnd.nextFloat();
            float px = w * t;
            float curve = 1f - Math.abs(t - 0.5f) * 2f;
            float py = h * (0.56f - curve * 0.23f) + rnd.nextFloat() * h * 0.09f;
            float pr = w * (0.012f + rnd.nextFloat() * 0.032f);
            int tone = rnd.nextInt(3);
            if (tone == 0) p.setColor(Color.argb(180, 250, 252, 244));
            else if (tone == 1) p.setColor(Color.argb(170, 244, 198, 212));
            else p.setColor(Color.argb(155, 224, 240, 222));
            c.drawCircle(px, py, pr, p);
        }

        // Warm deep-coral & navy foreground botanical accent (creates rich dock glass refraction colors!)
        p.setShader(new RadialGradient(w * 0.76f, h * 0.78f, w * 0.45f,
                new int[]{0xB8E0685A, 0x66C4453E, 0x00000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(w * 0.3f, h * 0.45f, w, h, p);
        p.setShader(new RadialGradient(w * 0.24f, h * 0.78f, w * 0.45f,
                new int[]{0xC8223C66, 0x66192C4F, 0x00000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, h * 0.45f, w * 0.7f, h, p);
        p.setShader(null);
    }

    private void drawAlpineDepth(Canvas c, Paint p, int w, int h, Random rnd, boolean fgOnly) {
        if (!fgOnly) {
            p.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{0xFF88B4E6, 0xFFCDE0F4, 0xFFF5E6DE, 0xFF537096, 0xFF1F2D46},
                    new float[]{0f, 0.32f, 0.55f, 0.75f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            // Soft glowing sun disc
            p.setShader(new RadialGradient(w * 0.5f, h * 0.28f, w * 0.55f,
                    new int[]{0xFFFFFFFF, 0x88FFEED8, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h * 0.65f, p);
            p.setShader(null);

            // Far distant peaks
            Path far = new Path();
            far.moveTo(0, h * 0.65f);
            far.lineTo(w * 0.22f, h * 0.43f);
            far.lineTo(w * 0.48f, h * 0.56f);
            far.lineTo(w * 0.76f, h * 0.40f);
            far.lineTo(w, h * 0.55f);
            far.lineTo(w, h);
            far.lineTo(0, h);
            far.close();
            p.setColor(0xFF7D9AC2);
            c.drawPath(far, p);
        }

        // Sharp Foreground Snow Peak (genuinely crosses behind bottom of clock digits!)
        Path main = new Path();
        main.moveTo(0, h);
        main.lineTo(0, h * 0.62f);
        main.lineTo(w * 0.18f, h * 0.50f);
        main.lineTo(w * 0.52f, h * 0.30f);
        main.lineTo(w * 0.74f, h * 0.48f);
        main.lineTo(w, h * 0.58f);
        main.lineTo(w, h);
        main.close();
        p.setShader(new LinearGradient(0, h * 0.30f, w, h,
                new int[]{0xFF3E5E8A, 0xFF223656, 0xFF101B2E}, null, Shader.TileMode.CLAMP));
        c.drawPath(main, p);

        // Snow highlight facet on peak left slope
        Path snow = new Path();
        snow.moveTo(w * 0.52f, h * 0.30f);
        snow.lineTo(w * 0.33f, h * 0.43f);
        snow.lineTo(w * 0.46f, h * 0.46f);
        snow.lineTo(w * 0.56f, h * 0.39f);
        snow.close();
        p.setShader(null);
        p.setColor(0xE0F4F8FF);
        c.drawPath(snow, p);

        // Lake reflection shimmer at bottom
        p.setShader(new LinearGradient(0, h * 0.70f, 0, h,
                new int[]{0xAA2E4D75, 0xEE0F1B30}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, h * 0.72f, w, h, p);
        p.setShader(null);
    }

    private void drawAuroraPeaks(Canvas c, Paint p, int w, int h, Random rnd, boolean fgOnly) {
        if (!fgOnly) {
            p.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{0xFF060B18, 0xFF0D1E38, 0xFF112944, 0xFF07111F},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            // Stars
            for (int i = 0; i < 140; i++) {
                p.setColor(Color.argb(120 + rnd.nextInt(135), 225, 240, 255));
                c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.5f, 1.2f + rnd.nextFloat() * 2.5f, p);
            }

            // Luminous Aurora ribbons
            p.setShader(new LinearGradient(0, h * 0.08f, w, h * 0.48f,
                    new int[]{0x0000FFC2, 0x9900E5FF, 0xAA46FF9D, 0x88B04CFF, 0x00000000},
                    null, Shader.TileMode.CLAMP));
            Path aurora = new Path();
            aurora.moveTo(-w * 0.1f, h * 0.36f);
            aurora.cubicTo(w * 0.25f, h * 0.08f, w * 0.60f, h * 0.44f, w * 1.1f, h * 0.14f);
            aurora.lineTo(w * 1.1f, h * 0.48f);
            aurora.cubicTo(w * 0.60f, h * 0.62f, w * 0.25f, h * 0.26f, -w * 0.1f, h * 0.52f);
            aurora.close();
            c.drawPath(aurora, p);
            p.setShader(null);
        }

        // Foreground obsidian ridge
        Path ridge = new Path();
        ridge.moveTo(0, h);
        ridge.lineTo(0, h * 0.60f);
        ridge.lineTo(w * 0.28f, h * 0.39f);
        ridge.lineTo(w * 0.48f, h * 0.47f);
        ridge.lineTo(w * 0.72f, h * 0.31f);
        ridge.lineTo(w, h * 0.56f);
        ridge.lineTo(w, h);
        ridge.close();
        p.setShader(new LinearGradient(0, h * 0.31f, 0, h,
                new int[]{0xFF102A3A, 0xFF0A1424, 0xFF050811}, null, Shader.TileMode.CLAMP));
        c.drawPath(ridge, p);
        p.setShader(null);
    }

    private void drawGoldenHorizon(Canvas c, Paint p, int w, int h, Random rnd, boolean fgOnly) {
        if (!fgOnly) {
            p.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{0xFF282048, 0xFF7D3B6C, 0xFFE3785B, 0xFFFCC874, 0xFF2E1E38},
                    new float[]{0f, 0.25f, 0.48f, 0.64f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            // Setting sun glow
            p.setShader(new RadialGradient(w * 0.5f, h * 0.38f, w * 0.55f,
                    new int[]{0xFFFFF5D2, 0xCCFFAF60, 0x00FF7B54}, null, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.5f, h * 0.38f, w * 0.55f, p);
            p.setShader(null);
        }

        // Foreground sculpted canyon hill
        Path hill = new Path();
        hill.moveTo(0, h);
        hill.lineTo(0, h * 0.56f);
        hill.cubicTo(w * 0.22f, h * 0.36f, w * 0.38f, h * 0.33f, w * 0.58f, h * 0.44f);
        hill.cubicTo(w * 0.78f, h * 0.54f, w * 0.88f, h * 0.42f, w, h * 0.48f);
        hill.lineTo(w, h);
        hill.close();
        p.setShader(new LinearGradient(0, h * 0.33f, 0, h,
                new int[]{0xFF5D2A42, 0xFF2C1628, 0xFF140B14}, null, Shader.TileMode.CLAMP));
        c.drawPath(hill, p);
        p.setShader(null);
    }

    private void drawCrystalWave(Canvas c, Paint p, int w, int h, Random rnd, boolean fgOnly) {
        if (!fgOnly) {
            p.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{0xFF0A2A4A, 0xFF1A7FA8, 0xFF6CE5EE, 0xFF1B5B85, 0xFF071B30},
                    new float[]{0f, 0.28f, 0.52f, 0.76f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            p.setShader(new RadialGradient(w * 0.32f, h * 0.24f, w * 0.72f,
                    new int[]{0xCCFFFFFF, 0x5588F5FF, 0x00000000}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h * 0.7f, p);
            p.setShader(null);
        }

        // Translucent liquid glass wave crest
        Path wave = new Path();
        wave.moveTo(0, h);
        wave.lineTo(0, h * 0.50f);
        wave.cubicTo(w * 0.22f, h * 0.30f, w * 0.42f, h * 0.31f, w * 0.62f, h * 0.46f);
        wave.cubicTo(w * 0.78f, h * 0.58f, w * 0.90f, h * 0.38f, w, h * 0.42f);
        wave.lineTo(w, h);
        wave.close();
        p.setShader(new LinearGradient(0, h * 0.30f, w, h,
                new int[]{0xFF0D4E7A, 0xFF093152, 0xFF041729}, null, Shader.TileMode.CLAMP));
        c.drawPath(wave, p);

        // Specular foam crest highlight
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w * 0.012f);
        p.setColor(0x99E0FFFF);
        Path crest = new Path();
        crest.moveTo(0, h * 0.50f);
        crest.cubicTo(w * 0.22f, h * 0.30f, w * 0.42f, h * 0.31f, w * 0.62f, h * 0.46f);
        c.drawPath(crest, p);
        p.setStyle(Paint.Style.FILL);
    }
}
