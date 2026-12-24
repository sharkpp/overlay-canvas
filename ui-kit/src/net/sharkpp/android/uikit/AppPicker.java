package net.sharkpp.android.uikit;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextWatcher;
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
 */
public final class AppPicker {
    private AppPicker() {}

    public static final class Entry {
        public String pkg;
        public String label;
        public Drawable icon;
        public boolean system;
        /** Installed from Chrome (WebAPK), distinct from Chrome itself. */
        public boolean webApk;
        /** The home-screen (launcher) app; only set by
         *  {@link #loadLauncherAndHomeApps(Context)}. */
        public boolean home;
    }

    public static final class Options {
        public boolean showCheckbox = true;
        public boolean showIcon = true;
        public boolean showPackage = true;
        public boolean showSearch = true;
        public boolean showFilter = true;
        public boolean includeSystem = true;
        public boolean singleSelect = false;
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
     * launcher has no LAUNCHER entry of its own, so it is collected
     * through the HOME category and labelled "（ホーム画面）" with
     * {@link Entry#home} set. A package already present as a launcher
     * app is not duplicated. Needs a {@code <queries>} declaration for
     * MAIN + HOME as well as MAIN + LAUNCHER, or the real launcher
     * stays invisible.
     */
    public static List<Entry> loadLauncherAndHomeApps(Context ctx) {
        Map<String, Entry> byPkg = new HashMap<String, Entry>();
        collect(ctx, Intent.CATEGORY_LAUNCHER, byPkg);
        collect(ctx, Intent.CATEGORY_HOME, byPkg);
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
            e.home = Intent.CATEGORY_HOME.equals(category);
            if (e.home) e.label = e.label + "（ホーム画面）";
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
        final String[] query = {""};
        final int[] filter = {0};
        final LinearLayout list = Ui.column(c);
        final TextView count = Ui.text(c, "", 12, t.muted, false);
        count.setPadding(Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2), Ui.dp(c, 2));

        final Runnable rebuild = new Runnable() {
            @Override public void run() {
                list.removeAllViews();
                String q = query[0].trim().toLowerCase(Locale.ROOT);
                int shown = 0;
                for (final Entry e : entries) {
                    boolean isSel = selected.contains(e.pkg);
                    if (!o.includeSystem && e.system && !isSel) continue;
                    if (filter[0] == 1 && !isSel) continue;
                    if (filter[0] == 2 && isSel) continue;
                    if (!q.isEmpty()
                            && !e.label.toLowerCase(Locale.ROOT).contains(q)
                            && !e.pkg.toLowerCase(Locale.ROOT).contains(q)) continue;
                    shown++;
                    if (shown > 1) list.addView(Ui.divider(c, t));
                    list.addView(row(c, t, e, isSel, o, selected, l, this));
                }
                if (shown == 0) {
                    TextView none = Ui.text(c, "該当するアプリがありません",
                            14, t.muted, false);
                    none.setPadding(Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16));
                    list.addView(none);
                }
                count.setText("選択中 " + selected.size() + " 件 / 表示 " + shown + " 件");
            }
        };

        if (o.showSearch) {
            EditText search = new EditText(c);
            search.setHint("アプリ名・パッケージ名で検索");
            search.setTextColor(t.ink);
            search.setHintTextColor(t.faint);
            search.setSingleLine(true);
            search.setBackground(Ui.outlined(t.card, t.faint, 8, c));
            search.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int n) {
                    query[0] = s.toString();
                    rebuild.run();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
            root.addView(search);
        }

        if (o.showFilter) {
            final LinearLayout chips = Ui.row(c);
            chips.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 2));
            for (int i = 0; i < FILTERS.length; i++) {
                final int idx = i;
                chips.addView(Ui.chip(c, t, FILTERS[i], i == 0, v -> {
                    filter[0] = idx;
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
            HorizontalScrollView hsv = new HorizontalScrollView(c);
            hsv.setHorizontalScrollBarEnabled(false);
            hsv.addView(chips);
            root.addView(hsv);
        }

        root.addView(count);
        ScrollView scroll = new ScrollView(c);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        rebuild.run();
        return root;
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
            String sub = e.pkg + (e.webApk ? "（WebAPK）" : e.system ? "（システム）" : "");
            texts.addView(Ui.text(c, sub, 11, t.muted, false));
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
