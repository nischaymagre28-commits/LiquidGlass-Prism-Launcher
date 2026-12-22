package com.liquidglass.launcher.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liquidglass.launcher.core.Prefs;
import com.liquidglass.launcher.service.LiquidNotificationService;
import com.liquidglass.launcher.service.NotificationItem;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Swipe-down frosted Liquid Glass Notification Center & Quick Controls overlay.
 */
public final class NotificationCenterView extends FrameLayout {
    public interface Callbacks {
        void onClose();
        void onToggleTorch();
        void onOpenSettings();
        void onShowLockscreen();
        void onOpenWifi();
        void onOpenBluetooth();
    }

    private final Callbacks cb;
    private final LinearLayout listContainer;
    private final TextView timeHeader;
    private final TextView accessBtn;
    private final SimpleDateFormat fmt = new SimpleDateFormat("h:mm a  ·  EEE, d MMM", Locale.getDefault());

    public NotificationCenterView(Context ctx, Callbacks cb) {
        super(ctx);
        this.cb = cb;

        setBackgroundColor(Color.argb(168, 12, 18, 30));

        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(46), dp(20), dp(24));
        addView(root, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Header row
        LinearLayout topRow = new LinearLayout(ctx);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(topRow);

        timeHeader = new TextView(ctx);
        timeHeader.setTextColor(Color.WHITE);
        timeHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        timeHeader.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        timeHeader.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topRow.addView(timeHeader);

        TextView closeBtn = makePill(ctx, "Done", false);
        closeBtn.setOnClickListener(v -> cb.onClose());
        topRow.addView(closeBtn);

        // Quick Liquid Glass Control Tiles row
        LinearLayout qRow = new LinearLayout(ctx);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qp.topMargin = dp(18);
        qp.bottomMargin = dp(18);
        qRow.setLayoutParams(qp);
        qRow.addView(makeQuickTile(ctx, "Torch", cb::onToggleTorch));
        qRow.addView(makeQuickTile(ctx, "Wi-Fi", cb::onOpenWifi));
        qRow.addView(makeQuickTile(ctx, "BT", cb::onOpenBluetooth));
        qRow.addView(makeQuickTile(ctx, "Lock", cb::onShowLockscreen));
        qRow.addView(makeQuickTile(ctx, "Glass", cb::onOpenSettings));
        root.addView(qRow);

        // Notification controls row
        LinearLayout nHead = new LinearLayout(ctx);
        nHead.setOrientation(LinearLayout.HORIZONTAL);
        nHead.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams nhp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nhp.bottomMargin = dp(12);
        nHead.setLayoutParams(nhp);

        TextView nTitle = new TextView(ctx);
        nTitle.setText("Notifications");
        nTitle.setTextColor(Color.WHITE);
        nTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        nTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        nTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nHead.addView(nTitle);

        TextView testBtn = makePill(ctx, "Test", false);
        testBtn.setOnClickListener(v -> {
            LiquidNotificationService.postSampleNotification(getContext());
            refresh();
        });
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.rightMargin = dp(8);
        testBtn.setLayoutParams(tp);
        nHead.addView(testBtn);

        TextView clearBtn = makePill(ctx, "Clear All", true);
        clearBtn.setOnClickListener(v -> {
            LiquidNotificationService.clearAllNotifications();
            refresh();
        });
        nHead.addView(clearBtn);
        root.addView(nHead);

        accessBtn = makePill(ctx, "Enable Notification Access (Tap here)", true);
        accessBtn.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.bottomMargin = dp(12);
        accessBtn.setLayoutParams(ap);
        accessBtn.setOnClickListener(v -> LiquidNotificationService.openAccessSettings(getContext()));
        root.addView(accessBtn);

        ScrollView sv = new ScrollView(ctx);
        listContainer = new LinearLayout(ctx);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        sv.addView(listContainer);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Tap outside bottom closes
        TextView hint = new TextView(ctx);
        hint.setText("Tap Done or press Back to close");
        hint.setTextColor(Color.argb(165, 220, 232, 250));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(10), 0, 0);
        hint.setOnClickListener(v -> cb.onClose());
        root.addView(hint);
    }

    public void refresh() {
        timeHeader.setText(fmt.format(new Date()));
        boolean granted = LiquidNotificationService.isPermissionGranted(getContext());
        accessBtn.setVisibility(granted ? GONE : VISIBLE);

        listContainer.removeAllViews();
        List<NotificationItem> items = LiquidNotificationService.getItems();
        if (items.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText("All caught up — no active notifications.\nTap 'Test' to preview Liquid Glass alert!");
            empty.setTextColor(Color.argb(195, 220, 232, 250));
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(42), dp(20), dp(42));
            GradientDrawable bg = glassCardBg(24, false);
            empty.setBackground(bg);
            listContainer.addView(empty);
            return;
        }

        for (NotificationItem it : items) {
            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackground(glassCardBg(22, it.isMedia));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            card.setLayoutParams(lp);

            TextView meta = new TextView(getContext());
            meta.setText(it.appName + "  ·  " + it.ageLabel());
            meta.setTextColor(Color.argb(195, 200, 225, 255));
            meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            card.addView(meta);

            TextView title = new TextView(getContext());
            title.setText(it.title);
            title.setTextColor(Color.WHITE);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            card.addView(title);

            if (it.text != null && !it.text.isEmpty()) {
                TextView body = new TextView(getContext());
                body.setText(it.text);
                body.setTextColor(Color.argb(220, 235, 242, 252));
                body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
                card.addView(body);
            }

            card.setOnClickListener(v -> {
                if (it.contentIntent != null) {
                    try { it.contentIntent.send(); } catch (Throwable ignored) {}
                    cb.onClose();
                } else {
                    LiquidNotificationService.dismissItem(it.key);
                    refresh();
                }
            });
            card.setOnLongClickListener(v -> {
                LiquidNotificationService.dismissItem(it.key);
                refresh();
                return true;
            });
            listContainer.addView(card);
        }
    }

    private View makeQuickTile(Context ctx, String label, Runnable action) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setBackground(glassCardBg(20, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(58), 1f);
        lp.leftMargin = dp(4);
        lp.rightMargin = dp(4);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(v -> action.run());
        return tv;
    }

    private TextView makePill(Context ctx, String label, boolean accent) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setPadding(dp(14), dp(7), dp(14), dp(7));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(999f);
        bg.setColor(accent ? Color.argb(140, 92, 195, 235) : Color.argb(58, 255, 255, 255));
        bg.setStroke(dp(1), Color.argb(120, 255, 255, 255));
        tv.setBackground(bg);
        return tv;
    }

    private GradientDrawable glassCardBg(float radiusDp, boolean highlight) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(radiusDp));
        bg.setColor(highlight ? Color.argb(85, 80, 145, 210) : Color.argb(52, 255, 255, 255));
        bg.setStroke(dp(1), Color.argb(115, 225, 240, 255));
        return bg;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
