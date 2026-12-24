package net.sharkpp.android.uikit;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Numeric input following the shared rule: right-aligned, clearable while
 * it has focus, the previous value restored on focus loss when left empty
 * or invalid / out of range, and the unit shown in grey inside the field.
 *
 * <p>Variants the apps need beyond a plain required number:
 * <ul>
 *   <li>{@code optional}: blank is a value with a meaning of its own
 *       ("blank = inherit" / "blank = no limit"), so a blank left on
 *       focus loss stays blank instead of restoring the previous value.
 *       An invalid (non-blank) entry still restores the previous value.
 *       Pair it with {@code hint} so the blank explains itself.</li>
 *   <li>{@code signed}: a leading minus is allowed (e.g. -1 = none).
 *       The default {@code min} of 0 then stops being a lower bound;
 *       set a negative {@code min} to bound it.</li>
 *   <li>{@code clock}: an "H:MM" time-of-day field instead of a number;
 *       invalid entries restore the previous time.</li>
 *   <li>{@code compact}: tighter padding and type for dense grids
 *       (e.g. seven weekday columns sharing one row).</li>
 * </ul>
 *
 * <p>Reading and writing go through {@link #valueText(EditText)},
 * {@link #setValue(EditText, String)} and
 * {@link #setUnit(EditText, String)} so the unit suffix, the previous
 * value and the restore rule stay consistent even when the field is
 * read while still focused and emptied.
 */
public final class NumericField {
    private NumericField() {}

    public static final class Options {
        public String label = null;     // null hides the label
        public String value = "0";      // may be "" when optional
        public String unit = null;      // null / empty hides the unit
        public String hint = null;      // shown while blank; null = unit
        public boolean decimal = false;
        public boolean optional = false;
        public boolean signed = false;
        public boolean clock = false;
        public boolean compact = false;
        public double min = 0;
        public double max = Double.MAX_VALUE;
    }

    private static final class State {
        String previous;
        String unit;
        final double min, max;
        final boolean decimal, optional, signed, clock, compact;
        TextView unitView;
        State(String previous, String unit, Options o) {
            this.previous = previous;
            this.unit = unit;
            this.min = o.min;
            this.max = o.max;
            this.decimal = o.decimal;
            this.optional = o.optional;
            this.signed = o.signed;
            this.clock = o.clock;
            this.compact = o.compact;
        }
    }

    public static LinearLayout build(Context c, Theme t, Options o) {
        LinearLayout root = Ui.column(c);
        if (o.label != null && !o.label.isEmpty()) {
            TextView label = Ui.text(c, o.label, 14, t.ink, false);
            label.setPadding(0, 0, 0, Ui.dp(c, 4));
            root.addView(label);
        }
        FrameLayout frame = new FrameLayout(c);
        EditText e = new EditText(c);
        String value = o.value == null ? "" : o.value.trim();
        e.setText(value);
        e.setTextColor(t.ink);
        e.setHintTextColor(t.faint);
        e.setHint(o.hint != null ? o.hint : o.unit);
        if (o.clock) {
            e.setInputType(InputType.TYPE_CLASS_DATETIME
                    | InputType.TYPE_DATETIME_VARIATION_TIME);
        } else {
            e.setInputType(InputType.TYPE_CLASS_NUMBER
                    | (o.decimal ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0)
                    | (o.signed ? InputType.TYPE_NUMBER_FLAG_SIGNED : 0));
        }
        e.setSingleLine(true);
        e.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        e.setSelectAllOnFocus(true);
        if (o.compact) e.setTextSize(14);
        // Boxed look: an empty optional field must still read as an
        // input field; the plain underline alone is invisible in
        // narrow columns. Focus thickens the border in the accent.
        e.setBackground(fieldBackground(c, t, false));
        State state = new State(value, o.unit == null ? "" : o.unit, o);
        e.setTag(state);
        applyPadding(c, e, state);
        e.setOnFocusChangeListener((v, hasFocus) -> {
            e.setBackground(fieldBackground(c, t, hasFocus));
            if (!hasFocus) restore(e);
        });
        frame.addView(e, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView u = Ui.text(c, state.unit, o.compact ? 12 : 14,
                t.muted, false);
        FrameLayout.LayoutParams ulp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        ulp.rightMargin = Ui.dp(c, o.compact ? 4 : 10);
        u.setLayoutParams(ulp);
        u.setVisibility(state.unit.isEmpty() ? View.GONE : View.VISIBLE);
        // The unit is decoration inside the field, never a tap target
        // of its own; taps land on the EditText underneath.
        u.setClickable(false);
        frame.addView(u);
        state.unitView = u;
        root.addView(frame);
        return root;
    }

    private static GradientDrawable fieldBackground(Context c, Theme t,
                                                    boolean focused) {
        GradientDrawable bg = Ui.rounded(t.card, 8, c);
        bg.setStroke(Ui.dp(c, focused ? 2 : 1),
                focused ? t.accent : t.faint);
        return bg;
    }

    private static void applyPadding(Context c, EditText e, State st) {
        int side = st.compact ? 4 : 10;
        int unitPad = st.unit.isEmpty() ? Ui.dp(c, side)
                : Ui.dp(c, side + (st.compact ? 12 : 14)
                        * Math.max(1, st.unit.length()));
        e.setPadding(Ui.dp(c, side), Ui.dp(c, st.compact ? 8 : 10),
                unitPad, Ui.dp(c, st.compact ? 8 : 10));
    }

    /** The EditText inside a field built here, for reading the value. */
    public static EditText findEditText(View root) {
        if (root instanceof EditText) return (EditText) root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                EditText found = findEditText(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * The field's value with the restore rule applied, without
     * changing what is shown: a required field read while emptied /
     * invalid yields the previous value (same as focus loss), an
     * optional blank yields "", a clock field yields the previous
     * time when the entry is not a valid "H:MM".
     */
    public static String valueText(EditText e) {
        Object tag = e.getTag();
        String raw = e.getText() == null ? "" : e.getText().toString().trim();
        if (!(tag instanceof State)) return raw;
        return resolve(raw, (State) tag);
    }

    /** Set the value (and the previous value the restore rule uses). */
    public static void setValue(EditText e, String value) {
        String v = value == null ? "" : value.trim();
        Object tag = e.getTag();
        if (tag instanceof State) ((State) tag).previous = v;
        e.setText(v);
    }

    /** Change the unit suffix (e.g. 分 <-> ％ by mode), keeping value. */
    public static void setUnit(EditText e, String unit) {
        Object tag = e.getTag();
        if (!(tag instanceof State)) return;
        State st = (State) tag;
        st.unit = unit == null ? "" : unit;
        if (st.unitView != null) {
            st.unitView.setText(st.unit);
            st.unitView.setVisibility(
                    st.unit.isEmpty() ? View.GONE : View.VISIBLE);
        }
        applyPadding(e.getContext(), e, st);
    }

    /** Validate a numeric field built here; restore the previous value. */
    public static void restore(EditText e) {
        Object tag = e.getTag();
        if (!(tag instanceof State)) return;
        State st = (State) tag;
        String raw = e.getText() == null ? "" : e.getText().toString().trim();
        String resolved = resolve(raw, st);
        st.previous = resolved;
        if (!resolved.equals(raw)) e.setText(resolved);
    }

    private static String resolve(String raw, State st) {
        if (st.clock) {
            return parseClock(raw) >= 0 ? raw : st.previous;
        }
        if (raw.isEmpty()) {
            return st.optional ? "" : st.previous;
        }
        if (!st.decimal && !isIntegerLiteral(raw, st.signed)) {
            return st.previous;
        }
        try {
            double v = Double.parseDouble(raw);
            double min = st.signed && st.min == 0
                    ? -Double.MAX_VALUE : st.min;
            if (Double.isNaN(v) || Double.isInfinite(v)
                    || (!st.signed && v < 0)
                    || v < min || v > st.max) {
                return st.previous;
            }
            return raw;
        } catch (NumberFormatException ex) {
            return st.previous;
        }
    }

    private static boolean isIntegerLiteral(String s, boolean signed) {
        int i = 0;
        if (s.charAt(0) == '-') {
            if (!signed || s.length() == 1) return false;
            i = 1;
        }
        for (; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch < '0' || ch > '9') return false;
        }
        return true;
    }

    /** Parse "H:MM" to minuteOfDay, -1 when invalid. */
    public static int parseClock(String s) {
        if (s == null) return -1;
        String[] parts = s.trim().split(":");
        if (parts.length != 2) return -1;
        try {
            int h = Integer.parseInt(parts[0].trim());
            int m = Integer.parseInt(parts[1].trim());
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
