package com.liquidglass.launcher.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liquidglass.launcher.core.Prefs;

/**
 * Reusable translucent Liquid Glass modal/bottom-sheet dialog helper.
 */
public final class GlassSheetDialog {
    public static final class Action {
        public final String title;
        public final String subtitle;
        public final boolean accent;
        public final Runnable onClick;

        public Action(String title, String subtitle, boolean accent, Runnable onClick) {
            this.title = title;
            this.subtitle = subtitle;
            this.accent = accent;
            this.onClick = onClick;
        }
    }

    private GlassSheetDialog() {}

    public static void showActions(Context ctx, String title, Action[] actions) {
        LinearLayout root = createGlassContainer(ctx, title);
        AlertDialog dialog = buildDialog(ctx, root);

        for (Action a : actions) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.VERTICAL);
            int padH = dp(ctx, 16), padV = dp(ctx, 12);
            row.setPadding(padH, padV, padH, padV);

            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(ctx, 18));
            bg.setColor(a.accent ? Color.argb(85, 107, 142, 35) : Color.argb(38, 255, 255, 255));
            bg.setStroke(dp(ctx, 1), a.accent ? Color.argb(170, 186, 255, 120) : Color.argb(85, 255, 255, 255));
            row.setBackground(bg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(ctx, 9);
            row.setLayoutParams(lp);

            TextView tv = new TextView(ctx);
            tv.setText(a.title);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
            tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            row.addView(tv);

            if (a.subtitle != null && !a.subtitle.isEmpty()) {
                TextView sub = new TextView(ctx);
                sub.setText(a.subtitle);
                sub.setTextColor(Color.argb(200, 225, 238, 255));
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
                row.addView(sub);
            }

            row.setOnClickListener(v -> {
                dialog.dismiss();
                if (a.onClick != null) a.onClick.run();
            });
            root.addView(row);
        }
        dialog.show();
    }

    public static void showWidgetPicker(Context ctx, Runnable onChanged) {
        Prefs prefs = Prefs.get(ctx);
        LinearLayout root = createGlassContainer(ctx, "Customize Liquid Widgets");
        AlertDialog dialog = buildDialog(ctx, root);

        addToggleRow(ctx, root, "Media / Notification Pill", "Live music & latest alert pill",
                prefs.showWidgetMedia(), v -> { prefs.setShowWidgetMedia(v); onChanged.run(); });
        addToggleRow(ctx, root, "Analog Glass Clock", "Frosted dial with sweeping red hand",
                prefs.showWidgetClock(), v -> { prefs.setShowWidgetClock(v); onChanged.run(); });
        addToggleRow(ctx, root, "Glass Calendar", "Full month grid with today highlight",
                prefs.showWidgetCalendar(), v -> { prefs.setShowWidgetCalendar(v); onChanged.run(); });
        addToggleRow(ctx, root, "Battery & Storage Ring", "Live charging % and free storage",
                prefs.showWidgetBattery(), v -> { prefs.setShowWidgetBattery(v); onChanged.run(); });
        addToggleRow(ctx, root, "Quick Glass Toggles", "Flashlight, Wi-Fi, BT & Lockscreen",
                prefs.showWidgetToggles(), v -> { prefs.setShowWidgetToggles(v); onChanged.run(); });
        addToggleRow(ctx, root, "Custom Glass Note", "Pin a personal note card",
                prefs.showWidgetNote(), v -> { prefs.setShowWidgetNote(v); onChanged.run(); });

        TextView done = makePillButton(ctx, "Done");
        done.setOnClickListener(v -> dialog.dismiss());
        root.addView(done);
        dialog.show();
    }

    public static void showNoteEditor(Context ctx, String current, NoteCallback cb) {
        LinearLayout root = createGlassContainer(ctx, "Edit Glass Note");
        AlertDialog dialog = buildDialog(ctx, root);

        EditText et = new EditText(ctx);
        et.setText(current);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.argb(150, 220, 230, 245));
        et.setHint("Write your note...");
        et.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(ctx, 16));
        bg.setColor(Color.argb(46, 255, 255, 255));
        bg.setStroke(dp(ctx, 1), Color.argb(100, 255, 255, 255));
        et.setBackground(bg);
        root.addView(et);

        TextView save = makePillButton(ctx, "Save Note");
        save.setOnClickListener(v -> {
            cb.onSave(et.getText().toString().trim());
            dialog.dismiss();
        });
        root.addView(save);
        dialog.show();
    }

    public interface NoteCallback {
        void onSave(String text);
    }

    private interface BoolCb {
        void onChange(boolean val);
    }

    private static void addToggleRow(Context ctx, LinearLayout parent, String title, String sub,
                                     boolean initial, BoolCb cb) {
        final boolean[] state = {initial};
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12));

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(ctx, 18));
        bg.setColor(Color.argb(38, 255, 255, 255));
        bg.setStroke(dp(ctx, 1), Color.argb(80, 255, 255, 255));
        row.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 9);
        row.setLayoutParams(lp);

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t1 = new TextView(ctx);
        t1.setText(title);
        t1.setTextColor(Color.WHITE);
        t1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        t1.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        TextView t2 = new TextView(ctx);
        t2.setText(sub);
        t2.setTextColor(Color.argb(185, 220, 232, 250));
        t2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        texts.addView(t1);
        texts.addView(t2);
        row.addView(texts);

        TextView badge = new TextView(ctx);
        badge.setGravity(Gravity.CENTER);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        badge.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        badge.setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6));
        updateBadge(badge, state[0]);
        row.addView(badge);

        row.setOnClickListener(v -> {
            state[0] = !state[0];
            updateBadge(badge, state[0]);
            cb.onChange(state[0]);
        });
        parent.addView(row);
    }

    private static void updateBadge(TextView badge, boolean on) {
        badge.setText(on ? "ON" : "OFF");
        badge.setTextColor(Color.WHITE);
        GradientDrawable b = new GradientDrawable();
        b.setCornerRadius(999f);
        b.setColor(on ? Color.argb(220, 107, 142, 35) : Color.argb(75, 255, 255, 255));
        badge.setBackground(b);
    }

    private static LinearLayout createGlassContainer(Context ctx, String title) {
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18));
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(215, 34, 42, 58), Color.argb(232, 18, 22, 34)});
        bg.setCornerRadius(dp(ctx, 28));
        bg.setStroke(dp(ctx, 1), Color.argb(120, 210, 232, 255));
        root.setBackground(bg);

        TextView head = new TextView(ctx);
        head.setText(title);
        head.setTextColor(Color.WHITE);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(ctx, 14);
        head.setLayoutParams(hlp);
        root.addView(head);
        return root;
    }

    private static TextView makePillButton(Context ctx, String label) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextColor(Color.WHITE);
        btn.setGravity(Gravity.CENTER);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 12));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(999f);
        bg.setColor(Color.argb(190, 92, 195, 225));
        bg.setStroke(dp(ctx, 1), Color.argb(180, 255, 255, 255));
        btn.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 12);
        btn.setLayoutParams(lp);
        return btn;
    }

    private static AlertDialog buildDialog(Context ctx, View content) {
        ScrollView sv = new ScrollView(ctx);
        sv.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(ctx).setView(sv).create();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.CENTER);
        }
        return dialog;
    }

    public static int dp(Context ctx, float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
    }
}
