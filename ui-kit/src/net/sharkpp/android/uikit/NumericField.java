package net.sharkpp.android.uikit;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Numeric input following the shared rule: right-aligned, clearable while
 * it has focus, the previous value restored on focus loss when left empty
 * or invalid / out of range, and the unit shown in grey inside the field.
 */
public final class NumericField {
    private NumericField() {}

    public static final class Options {
        public String label = null;     // null hides the label
        public String value = "0";
        public String unit = null;      // null / empty hides the unit
        public boolean decimal = false;
        public double min = 0;
        public double max = Double.MAX_VALUE;
    }

    private static final class State {
        String previous;
        final double min, max;
        State(String previous, double min, double max) {
            this.previous = previous;
            this.min = min;
            this.max = max;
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
        e.setText(o.value);
        e.setTextColor(t.ink);
        e.setInputType(InputType.TYPE_CLASS_NUMBER
                | (o.decimal ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        e.setSingleLine(true);
        e.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        e.setSelectAllOnFocus(true);
        GradientDrawable bg = Ui.outlined(t.card, t.faint, 8, c);
        e.setBackground(bg);
        int unitPad = o.unit == null || o.unit.isEmpty() ? Ui.dp(c, 10) : Ui.dp(c, 38);
        e.setPadding(Ui.dp(c, 10), Ui.dp(c, 10), unitPad, Ui.dp(c, 10));
        e.setTag(new State(o.value, o.min, o.max));
        e.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) restore(e);
        });
        frame.addView(e, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        if (o.unit != null && !o.unit.isEmpty()) {
            TextView u = Ui.text(c, o.unit, 14, t.muted, false);
            FrameLayout.LayoutParams ulp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            ulp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            ulp.rightMargin = Ui.dp(c, 10);
            u.setLayoutParams(ulp);
            frame.addView(u);
        }
        root.addView(frame);
        return root;
    }

    /** The EditText inside a field built here, for reading the value. */
    public static EditText findEditText(android.view.View root) {
        if (root instanceof EditText) return (EditText) root;
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                EditText found = findEditText(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    /** Validate a numeric field built here; restore the previous value. */
    public static void restore(EditText e) {
        Object tag = e.getTag();
        if (!(tag instanceof State)) return;
        State st = (State) tag;
        String raw = e.getText().toString().trim();
        try {
            double v = Double.parseDouble(raw);
            if (Double.isNaN(v) || Double.isInfinite(v) || v < st.min || v > st.max) {
                throw new NumberFormatException();
            }
            st.previous = raw;
        } catch (NumberFormatException ex) {
            e.setText(st.previous);
        }
    }
}
