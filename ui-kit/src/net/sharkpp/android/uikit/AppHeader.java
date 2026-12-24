package net.sharkpp.android.uikit;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The app header bar: optional hamburger / back button on the left, title
 * (and optional subtitle), optional action button on the right.
 *
 * <p>Common screen-structure rule: top-level pages (the ones in the
 * hamburger menu) show ☰; pages deeper than the top level — for example
 * ライセンス表示 opened from バージョン情報, or 初期設定 opened from the
 * bottom of 設定 — replace ☰ with ← ({@code showBack = true}) and go
 * back to the parent page. ← takes precedence over ☰ when both are set,
 * so a deep page only has to set {@code showBack} and {@code onBack}.
 * Keep the system back key consistent with {@code onBack}.
 *
 * <pre>
 * AppHeader.Options o = new AppHeader.Options();
 * o.title = "ダッシュボード";
 * o.onMenu = v -&gt; drawer.open();
 * parent.addView(AppHeader.build(context, theme, o));
 * </pre>
 */
public final class AppHeader {
    private AppHeader() {}

    public static final class Options {
        public String title = "";
        public String subtitle = null;      // null / empty hides it
        public boolean showMenu = true;     // ☰, for top-level pages
        public boolean showBack = false;    // ←, for deeper pages; wins over ☰
        public String actionLabel = null;   // null hides the action button
        public View.OnClickListener onMenu;
        public View.OnClickListener onBack;
        public View.OnClickListener onAction;
    }

    public static LinearLayout build(Context c, Theme t, Options o) {
        LinearLayout bar = Ui.row(c);
        bar.setBackgroundColor(t.accent);
        bar.setPadding(Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 8));

        if (o.showBack) {
            bar.addView(iconButton(c, t, "←", "戻る", o.onBack));
        } else if (o.showMenu) {
            bar.addView(iconButton(c, t, "☰", "メニュー", o.onMenu));
        }

        LinearLayout titles = Ui.column(c);
        titles.setLayoutParams(Ui.weight());
        titles.setPadding(Ui.dp(c, 8), 0, Ui.dp(c, 8), 0);
        titles.addView(Ui.text(c, o.title, 18, t.onAccent, true));
        if (o.subtitle != null && !o.subtitle.isEmpty()) {
            TextView sub = Ui.text(c, o.subtitle, 12, t.onAccent, false);
            sub.setAlpha(0.85f);
            titles.addView(sub);
        }
        bar.addView(titles);

        if (o.actionLabel != null && !o.actionLabel.isEmpty()) {
            Button action = Ui.button(c, o.actionLabel, o.onAction);
            action.setTextColor(t.onAccent);
            action.setBackgroundColor(0x00000000);
            bar.addView(action);
        }
        return bar;
    }

    private static Button iconButton(Context c, Theme t, String glyph,
                                     String description,
                                     View.OnClickListener l) {
        Button b = Ui.button(c, glyph, l);
        b.setContentDescription(description);
        b.setTextColor(t.onAccent);
        b.setTextSize(20);
        b.setBackgroundColor(0x00000000);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(Ui.dp(c, 48));
        b.setMinimumWidth(Ui.dp(c, 48));
        return b;
    }
}
