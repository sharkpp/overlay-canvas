package net.sharkpp.android.uikit;

/**
 * Colour palette shared by every ui-kit component.
 *
 * <p>Apps pick one accent preset (or build their own Theme) and pass it to
 * the components, so the header, drawer, cards and rows all agree. Every
 * preset has a light and a dark variant; {@link #withDark(boolean)} (or
 * {@link #preset(int, boolean)}) returns the matching one. Which variant
 * to use — following the system, or a manual light/dark choice — is
 * decided by {@link Appearance}.
 */
public final class Theme {
    public final String name;
    public final boolean dark;
    public final int accent;
    public final int accentDark;
    public final int accentSoft;   // pale tint for selected rows / chips
    public final int onAccent;

    public final int ink;
    public final int muted;
    public final int faint;
    public final int card;
    public final int page;
    public final int divider;
    public final int ok;
    public final int warn;
    public final int unknown;

    private final int accentSoftLight;
    private final int accentSoftDark;

    public Theme(String name, int accent, int accentDark,
                 int accentSoft, int accentSoftDark) {
        this(name, false, accent, accentDark, accentSoft, accentSoftDark);
    }

    private Theme(String name, boolean dark, int accent, int accentDark,
                  int accentSoft, int accentSoftDark) {
        this.name = name;
        this.dark = dark;
        this.accent = accent;
        this.accentDark = accentDark;
        this.accentSoft = dark ? accentSoftDark : accentSoft;
        this.accentSoftLight = accentSoft;
        this.accentSoftDark = accentSoftDark;
        this.onAccent = 0xFFFFFFFF;
        if (dark) {
            ink = 0xFFE8EAED;
            muted = 0xFFB0B7BC;
            faint = 0xFF7A8288;
            card = 0xFF23282C;
            page = 0xFF14181B;
            divider = 0xFF363D42;
            ok = 0xFF66BB6A;
            warn = 0xFFEF5350;
            unknown = 0xFFFFA726;
        } else {
            ink = 0xFF212121;
            muted = 0xFF616161;
            faint = 0xFF9E9E9E;
            card = 0xFFFFFFFF;
            page = 0xFFECEFF1;
            divider = 0xFFE0E0E0;
            ok = 0xFF2E7D32;
            warn = 0xFFC62828;
            unknown = 0xFFEF6C00;
        }
    }

    /** The same accent preset in the requested light/dark variant. */
    public Theme withDark(boolean dark) {
        if (this.dark == dark) return this;
        return new Theme(name, dark, accent, accentDark,
                accentSoftLight, accentSoftDark);
    }

    public static final Theme TEAL =
            new Theme("ティール", 0xFF00695C, 0xFF004D40, 0xFFE0F2F1, 0xFF123B35);
    public static final Theme INDIGO =
            new Theme("インディゴ", 0xFF3949AB, 0xFF283593, 0xFFE8EAF6, 0xFF232A4D);
    public static final Theme ORANGE =
            new Theme("オレンジ", 0xFFEF6C00, 0xFFE65100, 0xFFFFF3E0, 0xFF4A2E12);
    public static final Theme PINK =
            new Theme("ピンク", 0xFFC2185B, 0xFFAD1457, 0xFFFCE4EC, 0xFF47182A);
    public static final Theme GREY =
            new Theme("グレー", 0xFF455A64, 0xFF37474F, 0xFFECEFF1, 0xFF2C363B);

    public static final Theme[] PRESETS = {TEAL, INDIGO, ORANGE, PINK, GREY};

    public static Theme preset(int index) {
        return preset(index, false);
    }

    public static Theme preset(int index, boolean dark) {
        if (index < 0 || index >= PRESETS.length) index = 0;
        return PRESETS[index].withDark(dark);
    }
}
