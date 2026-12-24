package net.sharkpp.android.overlaycanvas;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.HashMap;
import java.util.Map;

/**
 * App labels for canvas target summaries. The selectable app list
 * itself comes from ui-kit's AppPicker
 * (loadLauncherAndHomeApps, home screen included).
 */
public final class Apps {
    private Apps() {}

    private static final Map<String, String> labelCache = new HashMap<String, String>();

    public static String labelFor(Context ctx, String pkg) {
        String cached = labelCache.get(pkg);
        if (cached != null) return cached;
        try {
            PackageManager pm = ctx.getPackageManager();
            CharSequence label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            String s = label == null ? pkg : label.toString();
            // Keep the home-screen marker the picker shows, so a
            // home-screen target reads the same in summaries.
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = pm.resolveActivity(home, 0);
            if (ri != null && pkg.equals(ri.activityInfo.packageName)) {
                s = s + "（ホーム画面）";
            }
            labelCache.put(pkg, s);
            return s;
        } catch (Exception e) {
            return pkg;
        }
    }
}
