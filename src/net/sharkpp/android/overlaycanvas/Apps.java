package net.sharkpp.android.overlaycanvas;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Launchable apps (plus the home launcher) for canvas targeting. */
public final class Apps {
    private Apps() {}

    public static final class Entry {
        public String pkg;
        public String label;
        public Drawable icon;
    }

    private static List<Entry> cache;
    private static final Map<String, String> labelCache = new HashMap<String, String>();

    public static synchronized List<Entry> list(Context ctx) {
        if (cache != null) return cache;
        Map<String, Entry> byPkg = new HashMap<String, Entry>();
        PackageManager pm = ctx.getPackageManager();
        collect(ctx, pm, Intent.CATEGORY_LAUNCHER, byPkg);
        // The launcher itself has no LAUNCHER entry; add HOME apps so the
        // home screen can be targeted too. Needs the <queries> declaration.
        collect(ctx, pm, Intent.CATEGORY_HOME, byPkg);
        List<Entry> out = new ArrayList<Entry>(byPkg.values());
        Collections.sort(out, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        cache = out;
        return out;
    }

    private static void collect(Context ctx, PackageManager pm, String category,
                                Map<String, Entry> byPkg) {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(category);
        for (ResolveInfo ri : pm.queryIntentActivities(intent, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (byPkg.containsKey(pkg)) continue;
            Entry e = new Entry();
            e.pkg = pkg;
            CharSequence label = ri.loadLabel(pm);
            e.label = label == null ? pkg : label.toString();
            if (Intent.CATEGORY_HOME.equals(category)) {
                e.label = e.label + "（ホーム画面）";
            }
            try {
                e.icon = ri.loadIcon(pm);
            } catch (Exception ignored) {
            }
            byPkg.put(pkg, e);
            labelCache.put(pkg, e.label);
        }
    }

    public static String labelFor(Context ctx, String pkg) {
        String cached = labelCache.get(pkg);
        if (cached != null) return cached;
        try {
            PackageManager pm = ctx.getPackageManager();
            CharSequence label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            String s = label == null ? pkg : label.toString();
            labelCache.put(pkg, s);
            return s;
        } catch (Exception e) {
            return pkg;
        }
    }
}
