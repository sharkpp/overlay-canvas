package net.sharkpp.android.uikit;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Installed-app selection list: search by name / package, filter
 * (すべて / 選択済み / 未選択), icon + name + package rows, checkbox
 * selection saved the moment it is tapped.
 *
 * <p>Selected packages live in the caller's {@link Set}; the picker mutates
 * it in place and reports changes through {@link Listener}. Selected apps
 * stay visible under every filter except 未選択, so a selection never looks
 * like it vanished.
 *
 * <p>Apps whose picker has its own filter meaning (e.g. a group member
 * picker filtering by 所属中 / 設定済み, where a member must stay visible
 * under the default filter) pass custom {@code filterLabels} +
 * {@code filters} instead of bending the default three; the predicate
 * receives the entry and whether it is selected, so "selected always
 * visible except under 未所属" stays expressible. A {@link State} holder
 * keeps the search text / filter / system toggle across a rebuild
 * (light/dark switch, rotation), and {@code listHeightDp} embeds the
 * list at a fixed height inside a scrolling page.
 */
public final class AppPicker {
    private AppPicker() {}

    public static final class Entry {
        public String pkg;
        public String label;
        /** Extra name shown before the package (e.g. the launcher's real
         *  name when label is ホーム画面); also searched. Null hides it. */
        public String subLabel;
        public Drawable icon;
        public boolean system;
        /** Installed from Chrome (WebAPK), distinct from Chrome itself. */
        public boolean webApk;
        /** The home-screen (launcher) app; only set by
         *  {@link #loadLauncherAndHomeApps(Context)}. */
        public boolean home;
        /** Note appended after the package (e.g. Chromeで入れたアプリ),
         *  in the accent colour; replaces the WebAPK / system suffix. */
        public String note;
        /** Stay visible with the system-apps toggle off even when not
         *  selected (e.g. a configured system app under a 設定済み
         *  filter). The filter predicate and search still apply. */
        public boolean alwaysVisible;
    }

    /** One custom filter: does this entry show under it? */
    public interface EntryFilter {
        boolean visible(Entry entry, boolean selected);
    }

    /**
     * Search / filter / system-toggle state held by the caller, so a
     * rebuild (appearance switch) or rotation does not reset the
     * picker under the user's fingers. Set the initial values before
     * the first build; the picker keeps them updated afterwards.
     */
    public static final class State {
        public String query = "";
        public int filter = 0;
        public boolean showSystem = true;
    }

    public static final class Options {
        public boolean showCheckbox = true;
        public boolean showIcon = true;
        public boolean showPackage = true;
        public boolean showSearch = true;
        public boolean showFilter = true;
        public boolean includeSystem = true;
        public boolean singleSelect = false;
        /** Custom filter chips; null keeps すべて/選択済み/未選択.
         *  {@code filters} must have the same length. */
        public String[] filterLabels = null;
        public EntryFilter[] filters = null;
        /** Show a システムアプリも表示 checkbox under the chips; its
         *  initial value comes from {@code state} (or includeSystem). */
        public boolean showSystemToggle = false;
        public String systemToggleLabel = "システムアプリも表示";
        public String searchHint = "アプリ名・パッケージ名で検索";
        public String emptyText = "該当するアプリがありません";
        /** Count line prefix ("所属中" etc.); null keeps 選択中. */
        public String countLabel = null;
        /** Fixed list height in dp for embedding in a scrolling page
         *  (the list then claims its own drags); 0 fills the parent. */
        public int listHeightDp = 0;
        /** Caller-held search/filter/system state; null = internal. */
        public State state = null;
    }

    public interface Listener {
        void onSelectionChanged(Set<String> selected);
    }

    /** Launcher-visible apps, de-duplicated by package, sorted by label. */
    public static List<Entry> loadLauncherApps(Context ctx) {
        Map<String, Entry> byPkg = new HashMap<String, Entry>();
        collect(ctx, Intent.CATEGORY_LAUNCHER, byPkg);
        return sorted(byPkg);
    }

    /**
     * Launcher-visible apps plus the home-screen (launcher) app, for
     * pickers where "the home screen" itself is a selectable target
     * (for example an overlay shown only on the home screen). The
     * launcher has no LAUNCHER entry of its own, so HOME packages are
     * collected too; only the current default home app is labelled
     * "（ホーム画面）" with {@link Entry#home} set (other HOME packages
     * keep their plain label). A package already present as a launcher
     * app is not duplicated. Needs a {@code <queries>} declaration for
     * MAIN + HOME as well as MAIN + LAUNCHER, or the real launcher
     * stays invisible (and the default home resolves to a fallback).
     */
    public static List<Entry> loadLauncherAndHomeApps(Context ctx) {
        Map<String, Entry> byPkg = new HashMap<String, Entry>();
        collect(ctx, Intent.CATEGORY_LAUNCHER, byPkg);
        collect(ctx, Intent.CATEGORY_HOME, byPkg);
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo info = ctx.getPackageManager().resolveActivity(
                    home, PackageManager.MATCH_DEFAULT_ONLY);
            if (info != null && info.activityInfo != null) {
                Entry e = byPkg.get(info.activityInfo.packageName);
                if (e != null) {
                    e.home = true;
                    if (!e.label.endsWith("（ホーム画面）")) {
                        e.label = e.label + "（ホーム画面）";
                    }
                }
            }
        } catch (Exception ignored) {}
        return sorted(byPkg);
    }

    private static void collect(Context ctx, String category,
                                Map<String, Entry> byPkg) {
        PackageManager pm = ctx.getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(category);
        for (ResolveInfo ri : pm.queryIntentActivities(intent, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (byPkg.containsKey(pkg)) continue;
            Entry e = new Entry();
            e.pkg = pkg;
            CharSequence label = ri.loadLabel(pm);
            e.label = label == null ? pkg : label.toString();
            try { e.icon = ri.loadIcon(pm); } catch (Exception ignored) {}
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                e.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            } catch (Exception ignored) {}
            e.webApk = pkg.startsWith("org.chromium.webapk.");
            byPkg.put(pkg, e);
        }
    }

    private static List<Entry> sorted(Map<String, Entry> byPkg) {
        List<Entry> out = new ArrayList<Entry>(byPkg.values());
        Collections.sort(out, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return out;
    }

    private static final String[] FILTERS = {"すべて", "選択済み", "未選択"};

    public static View build(final Context c, final Theme t,
                             final List<Entry> entries,
                             final Set<String> selected,
                             final Options o, final Listener l) {
        LinearLayout root = Ui.column(c);
        final State state = o.state != null ? o.state : new State();
        if (o.state == null) state.showSystem = o.includeSystem;
        final String[] labels = o.filterLabels != null
                ? o.filterLabels : FILTERS;
        if (state.filter < 0 || state.filter >= labels.length) {
            state.filter = 0;
        }
        final LinearLayout list = Ui.column(c);
        final TextView count = Ui.text(c, "", 12, t.muted, false);
        count.setPadding(Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2), Ui.dp(c, 2));

        final Runnable rebuild = new Runnable() {
            @Override public void run() {
                list.removeAllViews();
                String q = state.query.trim().toLowerCase(Locale.ROOT);
                int shown = 0;
                for (final Entry e : entries) {
                    boolean isSel = selected.contains(e.pkg);
                    if (!state.showSystem && e.system && !isSel
                            && !e.alwaysVisible) continue;
                    if (o.filters != null) {
                        if (!o.filters[state.filter].visible(e, isSel)) {
                            continue;
                        }
                    } else {
                        if (state.filter == 1 && !isSel) continue;
                        if (state.filter == 2 && isSel) continue;
                    }
                    if (!q.isEmpty()
                            && !e.label.toLowerCase(Locale.ROOT).contains(q)
                            && !e.pkg.toLowerCase(Locale.ROOT).contains(q)
                            && (e.subLabel == null || !e.subLabel
                                    .toLowerCase(Locale.ROOT).contains(q))) continue;
                    shown++;
                    if (shown > 1) list.addView(Ui.divider(c, t));
                    list.addView(row(c, t, e, isSel, o, selected, l, this));
                }
                if (shown == 0) {
                    TextView none = Ui.text(c, o.emptyText, 14, t.muted, false);
                    none.setPadding(Ui.dp(c, 4), Ui.dp(c, 16),
                            Ui.dp(c, 4), Ui.dp(c, 16));
                    list.addView(none);
                }
                count.setText(o.countLabel != null
                        ? o.countLabel + " " + selected.size()
                                + "件 ／ 表示 " + shown + "件"
                        : "選択中 " + selected.size()
                                + " 件 / 表示 " + shown + " 件");
            }
        };

        if (o.showSearch) {
            EditText search = new EditText(c);
            search.setHint(o.searchHint);
            search.setTextColor(t.ink);
            search.setHintTextColor(t.faint);
            search.setSingleLine(true);
            search.setBackground(Ui.outlined(t.card, t.faint, 8, c));
            search.setPadding(Ui.dp(c, 12), Ui.dp(c, 10),
                    Ui.dp(c, 12), Ui.dp(c, 10));
            search.setText(state.query);
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int n) {
                    state.query = s.toString();
                    rebuild.run();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
            root.addView(search);
        }

        if (o.showFilter) {
            final LinearLayout chips = Ui.row(c);
            chips.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 2));
            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                chips.addView(Ui.chip(c, t, labels[i],
                        i == state.filter, v -> {
                    state.filter = idx;
                    for (int j = 0; j < chips.getChildCount(); j++) {
                        TextView chip = (TextView) chips.getChildAt(j);
                        boolean sel = j == idx;
                        chip.setTextColor(sel ? t.onAccent : t.ink);
                        chip.setBackground(Ui.rounded(
                                sel ? t.accent : t.accentSoft, 16, c));
                    }
                    rebuild.run();
                }));
            }
            final HorizontalScrollView hsv = new HorizontalScrollView(c);
            hsv.setHorizontalScrollBarEnabled(false);
            hsv.addView(chips);
            root.addView(hsv);
            // With many custom filters the selected chip can start
            // off-screen; scroll it into view so the current filter
            // is visible at a glance.
            if (state.filter > 0) {
                hsv.post(() -> {
                    View chip = chips.getChildAt(state.filter);
                    if (chip != null) {
                        hsv.scrollTo(Math.max(0,
                                chip.getLeft() - Ui.dp(c, 16)), 0);
                    }
                });
            }
        }

        if (o.showSystemToggle) {
            root.addView(Ui.checkRow(c, t, o.systemToggleLabel, null,
                    state.showSystem, true, checked -> {
                        state.showSystem = checked;
                        rebuild.run();
                    }));
        }

        root.addView(count);
        ScrollView scroll = o.listHeightDp > 0
                ? new InnerScrollView(c) : new ScrollView(c);
        scroll.setFillViewport(true);
        scroll.addView(list);
        if (o.listHeightDp > 0) {
            root.addView(scroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    Ui.dp(c, o.listHeightDp)));
        } else {
            root.addView(scroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        rebuild.run();
        return root;
    }

    /**
     * ScrollView nested inside a scrolling page. The disallow must be
     * requested in dispatchTouchEvent: an OnTouchListener on the
     * ScrollView itself never runs while a clickable row consumes the
     * touch, so the outer page would intercept the drag and the inner
     * list would not scroll at all. Claiming the gesture from
     * ACTION_DOWN keeps the whole drag on this list; row taps still
     * work because clicks are delivered as usual.
     */
    private static final class InnerScrollView extends ScrollView {
        InnerScrollView(Context c) {
            super(c);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (getParent() != null) {
                if (action == MotionEvent.ACTION_DOWN
                        || action == MotionEvent.ACTION_MOVE) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                } else if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }
            }
            return super.dispatchTouchEvent(event);
        }
    }

    private static View row(final Context c, Theme t, final Entry e, boolean isSel,
                            final Options o, final Set<String> selected,
                            final Listener l, final Runnable rebuild) {
        LinearLayout r = Ui.row(c);
        r.setPadding(Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 8));
        if (isSel) r.setBackgroundColor(t.accentSoft);

        if (o.showIcon) {
            ImageView icon = new ImageView(c);
            if (e.icon != null) icon.setImageDrawable(e.icon);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    Ui.dp(c, 40), Ui.dp(c, 40));
            ilp.rightMargin = Ui.dp(c, 12);
            icon.setLayoutParams(ilp);
            r.addView(icon);
        }

        LinearLayout texts = Ui.column(c);
        texts.setLayoutParams(Ui.weight());
        texts.addView(Ui.text(c, e.label, 15, t.ink, false));
        if (o.showPackage) {
            boolean noted = e.note != null && !e.note.isEmpty();
            String sub = (e.subLabel == null || e.subLabel.isEmpty()
                    ? "" : e.subLabel + " / ") + e.pkg
                    + (noted ? " ・ " + e.note
                            : e.webApk ? "（WebAPK）"
                            : e.system ? "（システム）" : "");
            texts.addView(Ui.text(c, sub, 11,
                    noted ? t.accent : t.muted, noted));
        }
        r.addView(texts);

        final CheckBox cb = new CheckBox(c);
        cb.setChecked(isSel);
        if (o.showCheckbox) r.addView(cb);

        View.OnClickListener toggle = v -> {
            if (selected.contains(e.pkg)) {
                selected.remove(e.pkg);
            } else {
                if (o.singleSelect) selected.clear();
                selected.add(e.pkg);
            }
            if (l != null) l.onSelectionChanged(selected);
            rebuild.run();
        };
        r.setOnClickListener(toggle);
        cb.setOnClickListener(toggle);
        return r;
    }
}
