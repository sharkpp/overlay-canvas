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
        public boolean showMenu = true;
        public boolean showBack = false;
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
            bar.addView(iconButton(c, t, "←", o.onBack));
        } else if (o.showMenu) {
            bar.addView(iconButton(c, t, "☰", o.onMenu));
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
                                     View.OnClickListener l) {
        Button b = Ui.button(c, glyph, l);
        b.setTextColor(t.onAccent);
        b.setTextSize(20);
        b.setBackgroundColor(0x00000000);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(Ui.dp(c, 48));
        b.setMinimumWidth(Ui.dp(c, 48));
        return b;
    }
}
