package net.sharkpp.android.uikit;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Light / dark appearance: follow the system automatically, or pin light
 * or dark manually.
 *
 * <p>Typical wiring in an activity:
 *
 * <pre>
 * Appearance.Mode mode = Appearance.load(prefs, "appearance");
 * boolean dark = Appearance.isDark(this, mode);
 * Appearance.applyActivityTheme(this, dark);   // before building views
 * Theme theme = Theme.preset(accentIndex, dark);
 * // ... build the UI with theme ...
 * </pre>
 *
 * <p>For {@link Mode#AUTO} to react while the app is running, declare
 * {@code android:configChanges="uiMode|..."} on the activity and rebuild
 * the UI from {@code onConfigurationChanged} when the resolved value
 * changes. Without that declaration the activity is recreated on a system
 * theme change, which also works but loses in-memory screen state.
 */
public final class Appearance {
    private Appearance() {}

    public enum Mode {
        /** Follow the system light/dark setting. */
        AUTO,
        LIGHT,
        DARK;

        public String label() {
            switch (this) {
                case LIGHT: return "ライト";
                case DARK: return "ダーク";
                default: return "自動（システム）";
            }
        }
    }

    /** Whether the system is currently in night mode. */
    public static boolean isSystemDark(Context c) {
        int night = c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Resolve a mode to the concrete dark/light choice for right now. */
    public static boolean isDark(Context c, Mode mode) {
        switch (mode) {
            case LIGHT: return false;
            case DARK: return true;
            default: return isSystemDark(c);
        }
    }

    public static Mode load(SharedPreferences prefs, String key) {
        String v = prefs.getString(key, Mode.AUTO.name());
        try {
            return Mode.valueOf(v);
        } catch (IllegalArgumentException e) {
            return Mode.AUTO;
        }
    }

    public static void save(SharedPreferences prefs, String key, Mode mode) {
        prefs.edit().putString(key, mode.name()).apply();
    }

    /**
     * Point the activity's framework theme at the matching Material
     * variant, so default widget styling (switches, checkboxes, buttons,
     * text fields, scrollbars) agrees with the ui-kit palette. Call
     * before creating views; call again and rebuild when the mode changes.
     */
    public static void applyActivityTheme(Activity a, boolean dark) {
        a.setTheme(dark
                ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
    }

    public interface Listener {
        void onModeSelected(Mode mode);
    }

    /**
     * Ready-made 自動 / ライト / ダーク selector (chips) with a note
     * showing what 自動 currently resolves to. Put it on a settings
     * screen; the listener persists the choice and rebuilds the UI.
     */
    public static LinearLayout buildSelector(Context c, Theme t, Mode current,
                                             final Listener l) {
        LinearLayout root = Ui.column(c);
        LinearLayout chips = Ui.row(c);
        for (final Mode m : Mode.values()) {
            chips.addView(Ui.chip(c, t, m.label(), m == current, v -> {
                if (l != null) l.onModeSelected(m);
            }));
        }
        android.widget.HorizontalScrollView hsv =
                new android.widget.HorizontalScrollView(c);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.addView(chips);
        root.addView(hsv);
        TextView note = Ui.text(c,
                "システムは現在" + (isSystemDark(c) ? "ダーク" : "ライト")
                        + "です。自動ではシステムの切り替えに追従します。",
                12, t.muted, false);
        note.setPadding(Ui.dp(c, 2), Ui.dp(c, 8), Ui.dp(c, 2), 0);
        root.addView(note);
        return root;
    }

    /** Convenience: a settings row whose value shows the current mode. */
    public static View buildRow(Context c, Theme t, Mode current,
                                View.OnClickListener l) {
        return Ui.valueRow(c, t, "外観（ライト／ダーク）", current.label(), false, l);
    }
}
