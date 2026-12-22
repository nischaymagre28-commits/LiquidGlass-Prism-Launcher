package com.liquidglass.launcher.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liquidglass.launcher.core.AppInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Frosted Liquid Glass Spotlight Search & Categorized App Drawer overlay.
 */
public final class SearchAndDrawerView extends FrameLayout {
    public interface Callbacks {
        void onClose();
        void onLaunchApp(AppInfo app);
        void onAppLongPress(AppInfo app);
    }

    private final Callbacks cb;
    private final EditText searchInput;
    private final LinearLayout chipsRow;
    private final GridLayout grid;
    private final TextView webSearchBtn;
    private final List<AppInfo> allApps = new ArrayList<>();
    private String selectedCategory = "All";

    private static final String[] CATEGORIES = {"All", "Social", "Media", "Tools", "Google", "Finance", "Games"};

    public SearchAndDrawerView(Context ctx, Callbacks cb) {
        super(ctx);
        this.cb = cb;
        setBackgroundColor(Color.argb(176, 12, 18, 30));

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(46), dp(18), dp(18));
        addView(root, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Search glass pill bar
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(6), dp(10), dp(6));
        GradientDrawable barBg = new GradientDrawable();
        barBg.setCornerRadius(999f);
        barBg.setColor(Color.argb(66, 255, 255, 255));
        barBg.setStroke(dp(1), Color.argb(145, 230, 244, 255));
        bar.setBackground(barBg);
        root.addView(bar);

        searchInput = new EditText(ctx);
        searchInput.setHint("Search apps or web...");
        searchInput.setHintTextColor(Color.argb(180, 225, 238, 255));
        searchInput.setTextColor(Color.WHITE);
        searchInput.setBackground(null);
        searchInput.setSingleLine(true);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        searchInput.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(searchInput);

        TextView closeBtn = new TextView(ctx);
        closeBtn.setText("Close");
        closeBtn.setTextColor(Color.WHITE);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        closeBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        closeBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable cbg = new GradientDrawable();
        cbg.setCornerRadius(999f);
        cbg.setColor(Color.argb(58, 255, 255, 255));
        closeBtn.setBackground(cbg);
        closeBtn.setOnClickListener(v -> closeInternal());
        bar.addView(closeBtn);

        // Category filter chips
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = dp(12);
        hp.bottomMargin = dp(12);
        hsv.setLayoutParams(hp);
        chipsRow = new LinearLayout(ctx);
        chipsRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(chipsRow);
        root.addView(hsv);

        webSearchBtn = new TextView(ctx);
        webSearchBtn.setTextColor(Color.WHITE);
        webSearchBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        webSearchBtn.setPadding(dp(16), dp(11), dp(16), dp(11));
        GradientDrawable wb = new GradientDrawable();
        wb.setCornerRadius(dp(18));
        wb.setColor(Color.argb(95, 92, 195, 235));
        wb.setStroke(dp(1), Color.argb(150, 255, 255, 255));
        webSearchBtn.setBackground(wb);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.bottomMargin = dp(12);
        webSearchBtn.setLayoutParams(wp);
        webSearchBtn.setVisibility(GONE);
        webSearchBtn.setOnClickListener(v -> {
            String q = searchInput.getText().toString().trim();
            if (!q.isEmpty()) {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(i);
                } catch (Throwable ignored) {}
                closeInternal();
            }
        });
        root.addView(webSearchBtn);

        ScrollView sv = new ScrollView(ctx);
        grid = new GridLayout(ctx);
        grid.setColumnCount(4);
        sv.addView(grid);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildChips();
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderApps(); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    public void setApps(List<AppInfo> apps) {
        allApps.clear();
        allApps.addAll(apps);
        renderApps();
    }

    public void open(boolean focusSearch) {
        searchInput.setText("");
        selectedCategory = "All";
        buildChips();
        renderApps();
        setVisibility(VISIBLE);
        if (focusSearch) {
            searchInput.requestFocus();
            postDelayed(() -> {
                InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
            }, 90);
        }
    }

    private void closeInternal() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        cb.onClose();
    }

    private void buildChips() {
        chipsRow.removeAllViews();
        for (String cat : CATEGORIES) {
            TextView tv = new TextView(getContext());
            tv.setText(cat);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            tv.setPadding(dp(14), dp(7), dp(14), dp(7));
            boolean active = cat.equals(selectedCategory);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(999f);
            bg.setColor(active ? Color.argb(180, 92, 195, 235) : Color.argb(46, 255, 255, 255));
            bg.setStroke(dp(1), active ? Color.WHITE : Color.argb(95, 255, 255, 255));
            tv.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            tv.setLayoutParams(lp);
            tv.setOnClickListener(v -> {
                selectedCategory = cat;
                buildChips();
                renderApps();
            });
            chipsRow.addView(tv);
        }
    }

    private void renderApps() {
        grid.removeAllViews();
        String q = searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        if (!q.isEmpty()) {
            webSearchBtn.setText("Search Google for \"" + q + "\"");
            webSearchBtn.setVisibility(VISIBLE);
        } else {
            webSearchBtn.setVisibility(GONE);
        }

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cellW = (screenW - dp(36)) / 4;

        for (AppInfo app : allApps) {
            if (!"All".equals(selectedCategory) && !selectedCategory.equals(app.category)) continue;
            if (!q.isEmpty() && !app.label.toLowerCase(Locale.ROOT).contains(q)
                    && !app.packageName.toLowerCase(Locale.ROOT).contains(q)) continue;

            LinearLayout cell = new LinearLayout(getContext());
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(dp(4), dp(10), dp(4), dp(10));
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
            gp.width = cellW;
            cell.setLayoutParams(gp);

            FrameLayout bubble = new FrameLayout(getContext());
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(Color.argb(54, 255, 255, 255));
            bg.setStroke(dp(1), Color.argb(145, 235, 245, 255));
            bubble.setBackground(bg);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(58), dp(58));
            bubble.setLayoutParams(bp);

            View glyphView = new View(getContext()) {
                @Override
                protected void onDraw(android.graphics.Canvas c) {
                    com.liquidglass.launcher.glass.AnimatedGlyphs.drawAppGlyph(
                            c, app, getWidth() * 0.5f, getHeight() * 0.5f,
                            Math.min(getWidth(), getHeight()) * 0.78f, 0f, false, 0, 1f);
                }
            };
            bubble.addView(glyphView, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            TextView tv = new TextView(getContext());
            tv.setText(app.label);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            tv.setSingleLine(true);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.topMargin = dp(5);
            tv.setLayoutParams(tp);

            cell.addView(bubble);
            cell.addView(tv);
            cell.setOnClickListener(v -> {
                closeInternal();
                cb.onLaunchApp(app);
            });
            cell.setOnLongClickListener(v -> {
                cb.onAppLongPress(app);
                return true;
            });
            grid.addView(cell);
        }
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
