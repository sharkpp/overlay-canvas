package net.sharkpp.android.overlaycanvas;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small programmatic-UI helpers shared by the settings and setup screens. */
public final class Ui {
    public static final int ACCENT = 0xFF1565C0;
    public static final int INK = 0xFF212121;
    public static final int MUTED = 0xFF616161;
    public static final int CARD = 0xFFFFFFFF;
    public static final int PAGE = 0xFFECEFF1;
    public static final int WARN = 0xFFC62828;
    public static final int OK = 0xFF2E7D32;

    private Ui() {}

    public static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    public static TextView text(Activity a, String s, int sp, int color, boolean bold) {
        TextView tv = new TextView(a);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    public static Button button(Activity a, String label, View.OnClickListener l) {
        Button b = new Button(a);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    public static LinearLayout card(Activity a) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(a, 12));
        card.setBackground(bg);
        card.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(a, 10);
        card.setLayoutParams(lp);
        return card;
    }

    public static LinearLayout row(Activity a) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    public static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    public static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    /** App bar with a title and an optional back button. */
    public static LinearLayout appBar(Activity a, String title,
                                      View.OnClickListener back) {
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(ACCENT);
        bar.setPadding(dp(a, 8), dp(a, 10), dp(a, 16), dp(a, 10));
        if (back != null) {
            TextView backBtn = text(a, "‹", 30, Color.WHITE, false);
            backBtn.setGravity(Gravity.CENTER);
            backBtn.setPadding(dp(a, 10), 0, dp(a, 10), dp(a, 4));
            backBtn.setOnClickListener(back);
            bar.addView(backBtn);
        }
        TextView t = text(a, title, 19, Color.WHITE, true);
        t.setPadding(dp(a, 8), 0, 0, 0);
        bar.addView(t);
        return bar;
    }
}
