package net.sharkpp.android.overlaycanvas;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Persistence: the whole config as one JSON document in SharedPreferences,
 * widget images as files under files/images. Export embeds images as
 * base64 so an imported file restores them too.
 */
public final class Store {
    private static final String PREFS = "overlaycanvas";
    private static final String KEY_CONFIG = "config";
    private static final String KEY_VERSION = "configVersion";
    private static final String KEY_PREVIEW = "previewCanvasId";
    private static final String KEY_DEV_MODE = "developerMode";

    private final Context ctx;
    private final SharedPreferences prefs;
    private final Map<String, Bitmap> bitmapCache = new HashMap<String, Bitmap>();

    public Store(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public Model.Config load() {
        String json = prefs.getString(KEY_CONFIG, null);
        if (json == null) return Model.Config.defaultConfig();
        try {
            return Model.Config.fromMap(Json.asMap(Json.parse(json)));
        } catch (Exception e) {
            return Model.Config.defaultConfig();
        }
    }

    public void save(Model.Config config) {
        prefs.edit()
                .putString(KEY_CONFIG, Json.write(config.toMap(false)))
                .putLong(KEY_VERSION, System.currentTimeMillis())
                .apply();
    }

    /**
     * Canvas being previewed while editing: shown by the service
     * regardless of orientation / target app, until cleared.
     */
    public String previewCanvasId() {
        return prefs.getString(KEY_PREVIEW, null);
    }

    public void setPreviewCanvasId(String id) {
        SharedPreferences.Editor e = prefs.edit();
        if (id == null) e.remove(KEY_PREVIEW);
        else e.putString(KEY_PREVIEW, id);
        e.putLong(KEY_VERSION, System.currentTimeMillis());
        e.apply();
    }

    /**
     * Light/dark appearance (自動/ライト/ダーク), via ui-kit Appearance.
     * Device-local like developer mode: deliberately not part of the
     * exported config JSON, so importing settings does not change it.
     */
    public static net.sharkpp.android.uikit.Appearance.Mode appearanceMode(
            Context ctx) {
        return net.sharkpp.android.uikit.Appearance.load(
                ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
                "appearance");
    }

    public static void setAppearanceMode(
            Context ctx, net.sharkpp.android.uikit.Appearance.Mode mode) {
        net.sharkpp.android.uikit.Appearance.save(
                ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
                "appearance", mode);
    }

    /** Developer mode (double-tap the icon on the version page). */
    public boolean developerMode() {
        return prefs.getBoolean(KEY_DEV_MODE, false);
    }

    public void setDeveloperMode(boolean enabled) {
        prefs.edit().putBoolean(KEY_DEV_MODE, enabled).apply();
    }

    /** Changes on every save; the service polls it to pick up edits. */
    public long version() {
        return prefs.getLong(KEY_VERSION, 0L);
    }

    // --------------------------------------------------------------- images

    public File imageDir() {
        File dir = new File(ctx.getFilesDir(), "images");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /** Copy a picked image into app storage; returns the stored file name. */
    public String importImage(Uri uri) throws Exception {
        String name = "img-" + Model.newId() + ".bin";
        File out = new File(imageDir(), name);
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) throw new IllegalStateException("画像を開けませんでした");
        try {
            OutputStream os = new FileOutputStream(out);
            try {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            } finally {
                os.close();
            }
        } finally {
            in.close();
        }
        if (BitmapFactory.decodeFile(out.getAbsolutePath()) == null) {
            out.delete();
            throw new IllegalStateException("画像として読み込めませんでした");
        }
        return name;
    }

    public Bitmap bitmap(String imageFile) {
        if (imageFile == null || imageFile.length() == 0) return null;
        Bitmap cached = bitmapCache.get(imageFile);
        if (cached != null) return cached;
        File f = new File(imageDir(), imageFile);
        if (!f.exists()) return null;
        Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
        if (bmp != null) bitmapCache.put(imageFile, bmp);
        return bmp;
    }

    // -------------------------------------------------------- import/export

    /** Export JSON with widget images embedded as base64. */
    public String exportJson(Model.Config config) {
        for (Model.CanvasDef c : config.canvases) {
            for (Model.WidgetDef w : c.widgets) {
                if (Model.TYPE_IMAGE.equals(w.type)) {
                    w.imageData = readImageBase64(w.imageFile);
                }
            }
        }
        String json = Json.write(config.toMap(true));
        for (Model.CanvasDef c : config.canvases) {
            for (Model.WidgetDef w : c.widgets) w.imageData = "";
        }
        return json;
    }

    private String readImageBase64(String imageFile) {
        if (imageFile == null || imageFile.length() == 0) return "";
        File f = new File(imageDir(), imageFile);
        if (!f.exists()) return "";
        try {
            InputStream in = new FileInputStream(f);
            try {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
            } finally {
                in.close();
            }
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Parse imported JSON, write embedded images back to files, and return
     * the config. Throws IllegalArgumentException on a malformed file.
     */
    public Model.Config importJson(String json) throws Exception {
        Object parsed = Json.parse(json);
        Map<String, Object> map = Json.asMap(parsed);
        if (map.isEmpty() || !map.containsKey("canvases")) {
            throw new IllegalArgumentException("かさねキャンバスの設定ファイルではありません");
        }
        Model.Config config = Model.Config.fromMap(map);
        for (Model.CanvasDef c : config.canvases) {
            for (Model.WidgetDef w : c.widgets) {
                if (Model.TYPE_IMAGE.equals(w.type)
                        && w.imageData != null && w.imageData.length() > 0) {
                    byte[] bytes = Base64.decode(w.imageData, Base64.DEFAULT);
                    String name = "img-" + Model.newId() + ".bin";
                    File out = new File(imageDir(), name);
                    OutputStream os = new FileOutputStream(out);
                    try {
                        os.write(bytes);
                    } finally {
                        os.close();
                    }
                    w.imageFile = name;
                }
                w.imageData = "";
            }
        }
        // Importing should not silently skip the first-run setup on a
        // fresh install, nor resurrect it on a configured one.
        config.setupDone = load().setupDone;
        return config;
    }
}
