package net.sharkpp.android.overlaycanvas;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pure model (no Android types) so it can be unit-tested on a plain JVM.
 *
 * A "canvas" (キャンバス) is one full-screen arrangement of widgets.
 * Widget positions are normalized to 0..1000 on both axes, so a canvas
 * set to "both" orientations simply stretches with the screen rotation.
 */
public final class Model {
    private Model() {}

    public static final int GRID = 1000;

    // Widget types
    public static final String TYPE_CLOCK = "clock";
    public static final String TYPE_BATTERY = "battery";
    public static final String TYPE_NETWORK = "network";
    public static final String TYPE_NOTIFICATIONS = "notifications";
    public static final String TYPE_IMAGE = "image";

    // Canvas orientations
    public static final String ORIENT_PORTRAIT = "portrait";
    public static final String ORIENT_LANDSCAPE = "landscape";
    public static final String ORIENT_BOTH = "both";

    // Image fit modes
    public static final String FIT_CONTAIN = "contain";
    public static final String FIT_CROP = "crop";
    public static final String FIT_STRETCH = "stretch";

    /** Clock format presets offered in the editor (pattern, label). */
    public static final String[][] CLOCK_PRESETS = {
            {"", "なし"},
            {"HH:mm", "時:分 (13:05)"},
            {"HH:mm:ss", "時:分:秒 (13:05:09)"},
            {"a h:mm", "午前/午後 時:分"},
            {"yyyy/MM/dd", "年月日"},
            {"yyyy/MM/dd (E)", "年月日 (曜日)"},
            {"MM/dd", "月/日"},
            {"MM/dd (E)", "月/日 (曜日)"},
            {"MM/dd HH:mm", "月/日 時:分"},
            {"E曜日", "曜日"},
    };

    public static String newId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    public static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    /**
     * Scale factor (<= 1) that shrinks text measured at its configured
     * size to fit the widget box. Shared by the real widget rendering and
     * the placement editor / thumbnail, so editing looks like the preview
     * and text is never clipped by a too-small widget.
     */
    public static float textFitScale(float maxLineWidth, float lineHeight, int lines,
                                     float availWidth, float availHeight) {
        if (maxLineWidth <= 0 || lineHeight <= 0 || lines <= 0
                || availWidth <= 0 || availHeight <= 0) {
            return 1f;
        }
        float scale = Math.min(availWidth / maxLineWidth,
                availHeight / (lineHeight * lines));
        return Math.min(1f, scale);
    }

    /** WebAPK packages are org.chromium.webapk.* (installed by Chrome). */
    public static boolean isWebApkPackage(String pkg) {
        return pkg != null && pkg.startsWith("org.chromium.webapk.");
    }

    /**
     * A WebAPK is foreground when Chrome is the reported foreground
     * package and the activity class is Chrome's WebAPK host activity.
     * Ordinary Chrome tabs use other classes, so they do not match.
     */
    public static boolean isWebApkForeground(String fgPkg, String fgClass) {
        if (!"com.android.chrome".equals(fgPkg) || fgClass == null) return false;
        return fgClass.contains("WebApkActivity")
                || fgClass.contains("WebappActivity");
    }

    /**
     * Parse a percent input; null when empty, non-numeric, or out of
     * range. Numeric fields validate with this on focus loss and restore
     * the previous value when it returns null (shared numeric-field rule:
     * right-aligned, clearable while focused, unit shown inside in grey).
     */
    public static Float parsePercent(String text, float min, float max) {
        if (text == null) return null;
        String t = text.trim();
        if (t.length() == 0) return null;
        try {
            float v = Float.parseFloat(t);
            if (Float.isNaN(v) || Float.isInfinite(v) || v < min || v > max) {
                return null;
            }
            return v;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Snap a normalized coordinate to the grid when snapping is on. */
    public static int snap(int v, int gridSize, boolean enabled) {
        if (!enabled || gridSize <= 0) return v;
        return Math.round(v / (float) gridSize) * gridSize;
    }

    // -------------------------------------------------------------- widget

    public static final class WidgetDef {
        public String id = newId();
        public String type = TYPE_CLOCK;
        /** Normalized geometry, 0..1000. */
        public int x = 350, y = 40, w = 300, h = 90;
        /** Whole-widget opacity, 0..100 (%). */
        public int alpha = 100;
        /** Text / icon colour (ARGB). */
        public int fgColor = 0xFFFFFFFF;
        /** Background colour (ARGB, alpha part ignored) and its opacity %. */
        public int bgColor = 0xFF000000;
        public int bgAlpha = 35;
        public int textSizeSp = 20;
        public int cornerDp = 12;
        /** Text outline width in tenths of a dp (12 = 1.2dp); 0 = none. */
        public int outlineWidth = 12;
        public int outlineColor = 0xFF000000;

        // clock: up to 3 format lines (SimpleDateFormat patterns)
        public List<String> clockFormats = new ArrayList<String>();

        // battery
        public boolean showPercent = true;
        public boolean showIndicator = true;
        public boolean showCharging = true;

        // network
        public boolean showLabel = true;
        public boolean showSsid = true;

        // notifications
        public int maxIcons = 6;
        public boolean showCount = true;
        public boolean showWhenEmpty = false;

        // image: file name under files/images; imageData only in export JSON
        public String imageFile = "";
        public String imageFit = FIT_CONTAIN;
        public String imageData = "";

        public WidgetDef() {}

        public WidgetDef(String type) {
            this.type = type;
            if (TYPE_CLOCK.equals(type)) {
                clockFormats.add("HH:mm");
                clockFormats.add("yyyy/MM/dd (E)");
                w = 360; h = 130; textSizeSp = 28;
            } else if (TYPE_BATTERY.equals(type)) {
                w = 240; h = 70;
            } else if (TYPE_NETWORK.equals(type)) {
                w = 300; h = 70;
            } else if (TYPE_NOTIFICATIONS.equals(type)) {
                w = 340; h = 70;
            } else if (TYPE_IMAGE.equals(type)) {
                w = 300; h = 300; bgAlpha = 0;
            }
        }

        public String typeLabel() {
            if (TYPE_CLOCK.equals(type)) return "時計";
            if (TYPE_BATTERY.equals(type)) return "バッテリー";
            if (TYPE_NETWORK.equals(type)) return "ネットワーク";
            if (TYPE_NOTIFICATIONS.equals(type)) return "通知アイコン";
            if (TYPE_IMAGE.equals(type)) return "画像";
            return type;
        }

        public void clampGeometry() {
            w = clamp(w, 30, GRID);
            h = clamp(h, 24, GRID);
            x = clamp(x, 0, GRID - w);
            y = clamp(y, 0, GRID - h);
            alpha = clamp(alpha, 5, 100);
            bgAlpha = clamp(bgAlpha, 0, 100);
            textSizeSp = clamp(textSizeSp, 8, 96);
            outlineWidth = clamp(outlineWidth, 0, 40);
            cornerDp = clamp(cornerDp, 0, 48);
            maxIcons = clamp(maxIcons, 1, 16);
        }

        public Map<String, Object> toMap(boolean includeImageData) {
            clampGeometry();
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("id", id);
            m.put("type", type);
            m.put("x", x); m.put("y", y); m.put("w", w); m.put("h", h);
            m.put("alpha", alpha);
            m.put("fgColor", hex(fgColor));
            m.put("bgColor", hex(bgColor));
            m.put("bgAlpha", bgAlpha);
            m.put("textSizeSp", textSizeSp);
            m.put("cornerDp", cornerDp);
            m.put("outlineWidth", outlineWidth);
            m.put("outlineColor", hex(outlineColor));
            if (TYPE_CLOCK.equals(type)) {
                List<Object> f = new ArrayList<Object>();
                for (String s : clockFormats) f.add(s);
                m.put("clockFormats", f);
            } else if (TYPE_BATTERY.equals(type)) {
                m.put("showPercent", showPercent);
                m.put("showIndicator", showIndicator);
                m.put("showCharging", showCharging);
            } else if (TYPE_NETWORK.equals(type)) {
                m.put("showLabel", showLabel);
                m.put("showSsid", showSsid);
            } else if (TYPE_NOTIFICATIONS.equals(type)) {
                m.put("maxIcons", maxIcons);
                m.put("showCount", showCount);
                m.put("showWhenEmpty", showWhenEmpty);
            } else if (TYPE_IMAGE.equals(type)) {
                m.put("imageFile", imageFile);
                m.put("imageFit", imageFit);
                if (includeImageData && imageData != null && imageData.length() > 0) {
                    m.put("imageData", imageData);
                }
            }
            return m;
        }

        public static WidgetDef fromMap(Map<String, Object> m) {
            WidgetDef w = new WidgetDef();
            w.id = Json.str(m, "id", newId());
            w.type = Json.str(m, "type", TYPE_CLOCK);
            w.x = Json.num(m, "x", 350);
            w.y = Json.num(m, "y", 40);
            w.w = Json.num(m, "w", 300);
            w.h = Json.num(m, "h", 90);
            w.alpha = Json.num(m, "alpha", 100);
            w.fgColor = parseHex(Json.str(m, "fgColor", "#FFFFFF"), 0xFFFFFFFF);
            w.bgColor = parseHex(Json.str(m, "bgColor", "#000000"), 0xFF000000);
            w.bgAlpha = Json.num(m, "bgAlpha", 35);
            w.textSizeSp = Json.num(m, "textSizeSp", 20);
            w.cornerDp = Json.num(m, "cornerDp", 12);
            // Configs from before outlines existed get a readable default.
            w.outlineWidth = Json.num(m, "outlineWidth", 12);
            w.outlineColor = parseHex(Json.str(m, "outlineColor", "#000000"), 0xFF000000);
            for (Object o : Json.asList(m.get("clockFormats"))) {
                if (o instanceof String) w.clockFormats.add((String) o);
            }
            w.showPercent = Json.bool(m, "showPercent", true);
            w.showIndicator = Json.bool(m, "showIndicator", true);
            w.showCharging = Json.bool(m, "showCharging", true);
            w.showLabel = Json.bool(m, "showLabel", true);
            w.showSsid = Json.bool(m, "showSsid", true);
            w.maxIcons = Json.num(m, "maxIcons", 6);
            w.showCount = Json.bool(m, "showCount", true);
            w.showWhenEmpty = Json.bool(m, "showWhenEmpty", false);
            w.imageFile = Json.str(m, "imageFile", "");
            w.imageFit = Json.str(m, "imageFit", FIT_CONTAIN);
            w.imageData = Json.str(m, "imageData", "");
            w.clampGeometry();
            return w;
        }

        public WidgetDef copy() {
            WidgetDef c = fromMap(toMap(true));
            c.id = newId();
            c.x = clamp(c.x + 25, 0, GRID - c.w);
            c.y = clamp(c.y + 25, 0, GRID - c.h);
            return c;
        }
    }

    // -------------------------------------------------------------- canvas

    public static final class CanvasDef {
        public String id = newId();
        public String name = "新しいキャンバス";
        public String orientation = ORIENT_BOTH;
        public boolean enabled = true;
        /** Target packages; empty means "all apps". */
        public List<String> apps = new ArrayList<String>();
        public List<WidgetDef> widgets = new ArrayList<WidgetDef>();

        public String orientationLabel() {
            if (ORIENT_PORTRAIT.equals(orientation)) return "縦向き";
            if (ORIENT_LANDSCAPE.equals(orientation)) return "横向き";
            return "縦・横 両方";
        }

        /**
         * Whether this canvas should be on screen now.
         * fgPkg may be null when the foreground app is unknown (no usage
         * access); app-restricted canvases then stay hidden.
         * Our own settings screen hides all-app canvases so editing is not
         * covered, unless the user explicitly targeted our own package.
         *
         * WebAPKs (org.chromium.webapk.*) run inside Chrome, so usage
         * events report com.android.chrome as the foreground package.
         * They are told apart from ordinary Chrome by the event class
         * name (WebApkActivity / WebappActivity; confirmed on device in
         * Scoot Back! v0.7.4, 2026-12-21). Which WebAPK it is cannot be
         * distinguished — the class name is shared — so a canvas
         * targeting any WebAPK matches while any WebAPK is foreground.
         */
        public boolean matches(boolean landscape, String fgPkg, String fgClass,
                               String ownPkg) {
            if (!enabled) return false;
            if (ORIENT_PORTRAIT.equals(orientation) && landscape) return false;
            if (ORIENT_LANDSCAPE.equals(orientation) && !landscape) return false;
            if (apps.isEmpty()) {
                return fgPkg == null || !fgPkg.equals(ownPkg);
            }
            if (fgPkg == null) return false;
            if (apps.contains(fgPkg)) return true;
            if (isWebApkForeground(fgPkg, fgClass)) {
                for (String app : apps) {
                    if (isWebApkPackage(app)) return true;
                }
            }
            return false;
        }

        public boolean matches(boolean landscape, String fgPkg, String ownPkg) {
            return matches(landscape, fgPkg, null, ownPkg);
        }

        public Map<String, Object> toMap(boolean includeImageData) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("id", id);
            m.put("name", name);
            m.put("orientation", orientation);
            m.put("enabled", enabled);
            List<Object> a = new ArrayList<Object>();
            for (String s : apps) a.add(s);
            m.put("apps", a);
            List<Object> ws = new ArrayList<Object>();
            for (WidgetDef w : widgets) ws.add(w.toMap(includeImageData));
            m.put("widgets", ws);
            return m;
        }

        public static CanvasDef fromMap(Map<String, Object> m) {
            CanvasDef c = new CanvasDef();
            c.id = Json.str(m, "id", newId());
            c.name = Json.str(m, "name", "キャンバス");
            c.orientation = Json.str(m, "orientation", ORIENT_BOTH);
            c.enabled = Json.bool(m, "enabled", true);
            for (Object o : Json.asList(m.get("apps"))) {
                if (o instanceof String) c.apps.add((String) o);
            }
            for (Object o : Json.asList(m.get("widgets"))) {
                c.widgets.add(WidgetDef.fromMap(Json.asMap(o)));
            }
            return c;
        }

        public CanvasDef copy() {
            CanvasDef c = fromMap(toMap(true));
            c.id = newId();
            c.name = name + " のコピー";
            for (WidgetDef w : c.widgets) w.id = newId();
            return c;
        }
    }

    // -------------------------------------------------------------- config

    public static final class Config {
        public boolean setupDone = false;
        public boolean overlayEnabled = true;
        public boolean gridSnap = true;
        /** Grid pitch in normalized units (10 / 25 / 50). */
        public int gridSize = 25;
        public List<CanvasDef> canvases = new ArrayList<CanvasDef>();

        public CanvasDef findCanvas(String id) {
            for (CanvasDef c : canvases) if (c.id.equals(id)) return c;
            return null;
        }

        public Map<String, Object> toMap(boolean includeImageData) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("app", "overlay-canvas");
            m.put("version", 1);
            m.put("setupDone", setupDone);
            m.put("overlayEnabled", overlayEnabled);
            m.put("gridSnap", gridSnap);
            m.put("gridSize", gridSize);
            List<Object> cs = new ArrayList<Object>();
            for (CanvasDef c : canvases) cs.add(c.toMap(includeImageData));
            m.put("canvases", cs);
            return m;
        }

        public static Config fromMap(Map<String, Object> m) {
            Config c = new Config();
            c.setupDone = Json.bool(m, "setupDone", false);
            c.overlayEnabled = Json.bool(m, "overlayEnabled", true);
            c.gridSnap = Json.bool(m, "gridSnap", true);
            c.gridSize = clamp(Json.num(m, "gridSize", 25), 5, 100);
            for (Object o : Json.asList(m.get("canvases"))) {
                c.canvases.add(CanvasDef.fromMap(Json.asMap(o)));
            }
            return c;
        }

        /** First-run sample: clock + battery + notifications, all apps. */
        public static Config defaultConfig() {
            Config c = new Config();
            CanvasDef canvas = new CanvasDef();
            canvas.name = "いつもの表示";
            canvas.orientation = ORIENT_BOTH;
            WidgetDef clock = new WidgetDef(TYPE_CLOCK);
            clock.x = 30; clock.y = 30;
            canvas.widgets.add(clock);
            WidgetDef battery = new WidgetDef(TYPE_BATTERY);
            battery.x = 730; battery.y = 30; battery.w = 240;
            canvas.widgets.add(battery);
            WidgetDef notif = new WidgetDef(TYPE_NOTIFICATIONS);
            notif.x = 30; notif.y = 180;
            canvas.widgets.add(notif);
            c.canvases.add(canvas);
            return c;
        }
    }

    // --------------------------------------------------------------- colour

    public static String hex(int argb) {
        return String.format("#%06X", argb & 0xFFFFFF);
    }

    /** Accepts #RRGGBB or #AARRGGBB. */
    public static int parseHex(String s, int def) {
        if (s == null) return def;
        String t = s.trim();
        if (t.startsWith("#")) t = t.substring(1);
        try {
            long v = Long.parseLong(t, 16);
            if (t.length() == 6) return (int) (0xFF000000L | v);
            if (t.length() == 8) return (int) v;
            return def;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /** Colour with its alpha replaced by a 0..100 percentage. */
    public static int withAlphaPercent(int argb, int percent) {
        int a = clamp(percent, 0, 100) * 255 / 100;
        return (a << 24) | (argb & 0xFFFFFF);
    }
}
