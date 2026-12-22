package com.liquidglass.launcher.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.liquidglass.launcher.core.Prefs;
import com.liquidglass.launcher.core.WallpaperEngine;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Interactive Foreground Depth Mask Brush Editor.
 * Users paint over the foreground subject (e.g., head, shoulders, peak, blossoms)
 * so the Prismatic Depth Clock genuinely tucks behind the painted area!
 */
public final class MaskEditorActivity extends Activity {
    private WallpaperEngine wp;
    private Prefs prefs;
    private MaskCanvas maskCanvas;
    private boolean eraseMode = false;
    private float brushSize = 72f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = Prefs.get(this);
        wp = new WallpaperEngine(this);

        FrameLayout root = new FrameLayout(this);
        maskCanvas = new MaskCanvas(this);
        root.addView(maskCanvas, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top floating glass instruction bar
        TextView hint = new TextView(this);
        hint.setText("Paint foreground area to overlap the Depth Clock");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable hbg = new GradientDrawable();
        hbg.setCornerRadius(999f);
        hbg.setColor(Color.argb(165, 16, 22, 34));
        hbg.setStroke(dp(1), Color.argb(120, 220, 238, 255));
        hint.setBackground(hbg);
        FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        hlp.topMargin = dp(42);
        root.addView(hint, hlp);

        // Bottom control glass sheet
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(dp(16), dp(14), dp(16), dp(18));
        GradientDrawable bbg = new GradientDrawable();
        bbg.setCornerRadius(dp(26));
        bbg.setColor(Color.argb(205, 18, 24, 38));
        bbg.setStroke(dp(1), Color.argb(120, 220, 238, 255));
        bar.setBackground(bbg);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        blp.leftMargin = dp(12);
        blp.rightMargin = dp(12);
        blp.bottomMargin = dp(16);
        root.addView(bar, blp);

        TextView sizeLbl = new TextView(this);
        sizeLbl.setText("Brush Size");
        sizeLbl.setTextColor(Color.argb(215, 225, 238, 255));
        sizeLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        bar.addView(sizeLbl);

        SeekBar sb = new SeekBar(this);
        sb.setMax(160);
        sb.setProgress(60);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean f) { brushSize = 20f + p; }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        bar.addView(sb);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = dp(10);
        btns.setLayoutParams(bp);

        TextView modeBtn = makeBtn("Paint");
        modeBtn.setOnClickListener(v -> {
            eraseMode = !eraseMode;
            modeBtn.setText(eraseMode ? "Erase" : "Paint");
        });
        TextView clearBtn = makeBtn("Clear");
        clearBtn.setOnClickListener(v -> maskCanvas.clearMask());
        TextView cancelBtn = makeBtn("Cancel");
        cancelBtn.setOnClickListener(v -> finish());
        TextView saveBtn = makeBtn("Save Mask");
        GradientDrawable saveBg = new GradientDrawable();
        saveBg.setCornerRadius(999f);
        saveBg.setColor(Color.argb(215, 92, 195, 235));
        saveBtn.setBackground(saveBg);
        saveBtn.setOnClickListener(v -> saveAndFinish());

        btns.addView(modeBtn);
        btns.addView(clearBtn);
        btns.addView(cancelBtn);
        btns.addView(saveBtn);
        bar.addView(btns);

        setContentView(root);
    }

    private void saveAndFinish() {
        if (maskCanvas.saveMaskToFile(new File(getFilesDir(), WallpaperEngine.CUSTOM_MASK_FILE))) {
            prefs.setDepthMaskMode(Prefs.MASK_CUSTOM_BRUSH);
            Toast.makeText(this, "Depth Mask saved!", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            Toast.makeText(this, "Failed to save mask", Toast.LENGTH_SHORT).show();
        }
    }

    private TextView makeBtn(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setPadding(dp(8), dp(10), dp(8), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(999f);
        bg.setColor(Color.argb(65, 255, 255, 255));
        bg.setStroke(dp(1), Color.argb(120, 255, 255, 255));
        tv.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(4);
        lp.rightMargin = dp(4);
        tv.setLayoutParams(lp);
        return tv;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private final class MaskCanvas extends View {
        private Bitmap maskBmp;
        private Canvas maskC;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint overlayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint clockGuide = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float lastX, lastY;

        MaskCanvas(Activity a) {
            super(a);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            overlayPaint.setAlpha(135);
            clockGuide.setTextAlign(Paint.Align.CENTER);
            clockGuide.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
            clockGuide.setColor(Color.argb(185, 255, 255, 255));
            clockGuide.setStyle(Paint.Style.STROKE);
            clockGuide.setStrokeWidth(4f);
        }

        void clearMask() {
            if (maskC != null) {
                maskC.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
                invalidate();
            }
        }

        boolean saveMaskToFile(File out) {
            if (maskBmp == null) return false;
            try (FileOutputStream fos = new FileOutputStream(out)) {
                maskBmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                return true;
            } catch (Throwable t) {
                return false;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            wp.ensureLoaded(w, h, prefs);
            if (maskBmp == null) {
                maskBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                maskC = new Canvas(maskBmp);
            }
            if (wp.getSharpBg() != null) {
                c.drawBitmap(wp.getSharpBg(), -wp.getPadX(), -wp.getPadY(), null);
            }
            // Clock placement preview guide
            clockGuide.setTextSize(w * 0.30f);
            c.drawText("07:42", w * 0.5f, h * prefs.clockVerticalPos() + h * 0.16f, clockGuide);

            // Cyan tint overlay showing painted foreground mask
            overlayPaint.setColorFilter(new android.graphics.PorterDuffColorFilter(
                    Color.argb(150, 0, 229, 255), PorterDuff.Mode.SRC_IN));
            c.drawBitmap(maskBmp, 0, 0, overlayPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (maskC == null) return false;
            float x = ev.getX(), y = ev.getY();
            paint.setStrokeWidth(brushSize);
            if (eraseMode) {
                paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
                paint.setColor(Color.TRANSPARENT);
            } else {
                paint.setXfermode(null);
                paint.setColor(Color.WHITE);
            }
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                maskC.drawCircle(x, y, brushSize * 0.5f, paint);
                lastX = x; lastY = y;
            } else if (ev.getActionMasked() == MotionEvent.ACTION_MOVE) {
                maskC.drawLine(lastX, lastY, x, y, paint);
                lastX = x; lastY = y;
            }
            invalidate();
            return true;
        }
    }
}
