package net.sharkpp.android.uikit;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Small programmatic-UI helpers shared by the screens of every app.
 *
 * <p>This is the common core that used to be copy-pasted as a per-app
 * {@code Ui.java}. Components that need more than a helper (header, drawer,
 * app picker, permission list, numeric field) live in their own classes in
 * this package and build on these primitives.
 */
public final class Ui {
    private Ui() {}

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static TextView text(Context c, String s, int sp, int color, boolean bold) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    public static Button button(Context c, String label, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        if (l != null) b.setOnClickListener(l);
        return b;
    }

    /** Button whose label colour follows the theme (light and dark). */
    public static Button button(Context c, Theme t, String label,
                                View.OnClickListener l) {
        Button b = button(c, label, l);
        b.setTextColor(t.ink);
        return b;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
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

    public static GradientDrawable rounded(int color, int radiusDp, Context c) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(c, radiusDp));
        return bg;
    }

    public static GradientDrawable outlined(int fill, int stroke, int radiusDp, Context c) {
        GradientDrawable bg = rounded(fill, radiusDp, c);
        bg.setStroke(Math.max(1, dp(c, 1)), stroke);
        return bg;
    }

    /** White rounded card with the standard padding and bottom margin. */
    public static LinearLayout card(Context c, Theme t) {
        LinearLayout card = column(c);
        card.setBackground(rounded(t.card, 12, c));
        card.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        LinearLayout.LayoutParams lp = matchWrap();
        lp.bottomMargin = dp(c, 10);
        card.setLayoutParams(lp);
        return card;
    }

    public static View divider(Context c, Theme t) {
        View v = new View(c);
        v.setBackgroundColor(t.divider);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1)));
        lp.topMargin = dp(c, 6);
        lp.bottomMargin = dp(c, 6);
        v.setLayoutParams(lp);
        return v;
    }

    /**
     * Title at the top inside a card: 16sp, ink, bold, with a small
     * bottom margin. This is the standard place for a group/section
     * title (common screen rule: titles live inside the card, not as a
     * heading above it). When a description belongs under the title,
     * or the group should fold, use {@link Group} instead.
     */
    public static TextView cardTitle(Context c, Theme t, String s) {
        TextView tv = text(c, s, 16, t.ink, true);
        tv.setPadding(0, 0, 0, dp(c, 6));
        return tv;
    }

    /**
     * Small section heading above a group of rows.
     *
     * @deprecated Group/section titles belong inside the card
     * ({@link #cardTitle} or {@link Group}); a heading above the card
     * is not used. Kept only so older code keeps compiling.
     */
    @Deprecated
    public static TextView sectionTitle(Context c, Theme t, String s) {
        TextView tv = text(c, s, 13, t.accent, true);
        tv.setPadding(dp(c, 2), dp(c, 10), dp(c, 2), dp(c, 6));
        return tv;
    }

    /** Label + optional description on the left, a control on the right. */
    public static LinearLayout settingRow(Context c, Theme t, String label,
                                          String description, View control,
                                          boolean dense) {
        LinearLayout r = row(c);
        int vPad = dense ? 4 : 8;
        r.setPadding(0, dp(c, vPad), 0, dp(c, vPad));
        LinearLayout texts = column(c);
        texts.setLayoutParams(weight());
        texts.addView(text(c, label, 15, t.ink, false));
        if (description != null && !description.isEmpty()) {
            TextView d = text(c, description, 12, t.muted, false);
            d.setPadding(0, dp(c, 2), dp(c, 8), 0);
            texts.addView(d);
        }
        r.addView(texts);
        if (control != null) r.addView(control);
        return r;
    }

    public interface BoolListener {
        void onChange(boolean value);
    }

    public static LinearLayout switchRow(Context c, Theme t, String label,
                                         String description, boolean initial,
                                         boolean dense, final BoolListener l) {
        final Switch sw = new Switch(c);
        sw.setChecked(initial);
        LinearLayout r = settingRow(c, t, label, description, sw, dense);
        sw.setOnCheckedChangeListener((v, checked) -> {
            if (l != null) l.onChange(checked);
        });
        r.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        return r;
    }

    public static LinearLayout checkRow(Context c, Theme t, String label,
                                        String description, boolean initial,
                                        boolean dense, final BoolListener l) {
        final CheckBox cb = new CheckBox(c);
        cb.setChecked(initial);
        LinearLayout r = settingRow(c, t, label, description, cb, dense);
        cb.setOnCheckedChangeListener((v, checked) -> {
            if (l != null) l.onChange(checked);
        });
        r.setOnClickListener(v -> cb.setChecked(!cb.isChecked()));
        return r;
    }

    /** Row that shows a current value and a chevron; tapping opens something. */
    public static LinearLayout valueRow(Context c, Theme t, String label,
                                        String value, boolean dense,
                                        View.OnClickListener l) {
        LinearLayout right = row(c);
        TextView v = text(c, value, 14, t.muted, false);
        v.setPadding(0, 0, dp(c, 6), 0);
        right.addView(v);
        right.addView(text(c, "›", 20, t.faint, false));
        LinearLayout r = settingRow(c, t, label, null, right, dense);
        if (l != null) r.setOnClickListener(l);
        return r;
    }

    /**
     * A titled group of rows inside a card. Optionally collapsible: tapping
     * the title folds the body away (the chevron shows the state).
     */
    public static final class Group {
        public final LinearLayout root;
        public final LinearLayout body;
        private final TextView chevron;
        private boolean expanded = true;

        public Group(Context c, Theme t, String title, String description,
                     boolean showTitle, boolean collapsible, boolean dense) {
            root = card(c, t);
            body = column(c);
            chevron = text(c, "▾", 16, t.muted, false);
            if (showTitle) {
                LinearLayout head = row(c);
                LinearLayout texts = column(c);
                texts.setLayoutParams(weight());
                TextView titleView = cardTitle(c, t, title);
                titleView.setPadding(0, 0, 0, 0);
                texts.addView(titleView);
                if (description != null && !description.isEmpty()) {
                    TextView d = text(c, description, 12, t.muted, false);
                    d.setPadding(0, dp(c, 2), 0, 0);
                    texts.addView(d);
                }
                head.addView(texts);
                if (collapsible) {
                    head.addView(chevron);
                    head.setOnClickListener(v -> setExpanded(!expanded));
                }
                head.setPadding(0, 0, 0, dp(c, dense ? 2 : 6));
                root.addView(head);
            }
            root.addView(body);
        }

        public void add(View rowView, boolean dividerBefore, Context c, Theme t) {
            if (dividerBefore && body.getChildCount() > 0) {
                body.addView(divider(c, t));
            }
            body.addView(rowView);
        }

        public void setExpanded(boolean e) {
            expanded = e;
            body.setVisibility(e ? View.VISIBLE : View.GONE);
            chevron.setText(e ? "▾" : "▸");
        }

        public boolean isExpanded() {
            return expanded;
        }
    }

    /** A selectable pill, used for tab bars and single-choice options. */
    public static TextView chip(Context c, Theme t, String label, boolean selected,
                                View.OnClickListener l) {
        TextView tv = text(c, label, 14, selected ? t.onAccent : t.ink, selected);
        tv.setBackground(rounded(selected ? t.accent : t.accentSoft, 16, c));
        tv.setPadding(dp(c, 14), dp(c, 7), dp(c, 14), dp(c, 7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(c, 8);
        tv.setLayoutParams(lp);
        if (l != null) tv.setOnClickListener(l);
        return tv;
    }

    /**
     * A switch carrying its own label, for screens that read the state
     * back at save time. When a description belongs under the label,
     * use {@link #switchRow} instead.
     */
    public static Switch toggle(Context c, Theme t, String label,
                                boolean checked) {
        Switch sw = new Switch(c);
        sw.setText(label);
        sw.setChecked(checked);
        sw.setTextSize(15);
        sw.setTextColor(t.ink);
        sw.setPadding(0, dp(c, 6), 0, dp(c, 6));
        return sw;
    }

    /** A checkbox carrying its own label (see {@link #toggle}). */
    public static CheckBox check(Context c, Theme t, String label,
                                 boolean checked) {
        CheckBox cb = new CheckBox(c);
        cb.setText(label);
        cb.setChecked(checked);
        cb.setTextSize(15);
        cb.setTextColor(t.ink);
        return cb;
    }

    /** Drop-down with the framework item layouts (theme-following). */
    public static Spinner spinner(Context c, String[] items, int selected) {
        Spinner sp = new Spinner(c);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(c,
                android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(adapter);
        if (selected >= 0 && selected < items.length) {
            sp.setSelection(selected);
        }
        return sp;
    }

    /** Run {@code onChange} whenever a filter / sort spinner changes. */
    public static void onSpinnerSelected(Spinner sp,
                                         final Runnable onChange) {
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(
                    AdapterView<?> parent, View view, int pos, long id) {
                onChange.run();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    /**
     * Give a plain EditText the boxed look of the numeric fields, so
     * an empty field still reads as an input field in both
     * appearances. Focus thickens the border in the accent colour.
     */
    public static EditText boxed(final Context c, final Theme t,
                                 final EditText et) {
        et.setBackground(fieldBackground(c, t, false));
        et.setPadding(dp(c, 10), dp(c, 8), dp(c, 10), dp(c, 8));
        et.setMinHeight(dp(c, 48));
        et.setTextColor(t.ink);
        et.setHintTextColor(t.faint);
        et.setOnFocusChangeListener((v, hasFocus) ->
                et.setBackground(fieldBackground(c, t, hasFocus)));
        return et;
    }

    private static GradientDrawable fieldBackground(Context c, Theme t,
                                                    boolean focused) {
        GradientDrawable bg = rounded(t.card, 8, c);
        bg.setStroke(dp(c, focused ? 2 : 1),
                focused ? t.accent : t.faint);
        return bg;
    }

    /** Single-line text input with the boxed look. */
    public static EditText textField(Context c, Theme t, String value,
                                     String hint) {
        EditText et = new EditText(c);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setText(value);
        et.setHint(hint);
        return boxed(c, t, et);
    }

    /** Search field that reports every edit (shared list filtering). */
    public static EditText searchField(Context c, Theme t, String hint,
                                       final Runnable onChange) {
        EditText et = textField(c, t, "", hint);
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(
                    CharSequence s, int st, int count, int after) {}
            @Override public void onTextChanged(
                    CharSequence s, int st, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                onChange.run();
            }
        });
        return et;
    }

    /** Numeric code field (passcode / multiplication answer). */
    public static EditText codeField(Context c, Theme t, String hint,
                                     boolean password) {
        EditText et = new EditText(c);
        et.setInputType(InputType.TYPE_CLASS_NUMBER
                | (password ? InputType.TYPE_NUMBER_VARIATION_PASSWORD : 0));
        et.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        et.setHint(hint);
        return boxed(c, t, et);
    }

    /** Activity helper kept for older call sites. */
    public static int dp(Activity a, int v) {
        return dp((Context) a, v);
    }
}
