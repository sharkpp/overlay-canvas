import net.sharkpp.android.overlaycanvas.Json;
import net.sharkpp.android.overlaycanvas.Model;

import java.util.Map;

/** Host-side tests for the pure model: matching, snapping, JSON round-trip. */
public final class TestMain {
    private static int passed = 0;

    private static void check(boolean cond, String name) {
        if (!cond) throw new AssertionError("FAILED: " + name);
        passed++;
        System.out.println("ok - " + name);
    }

    public static void main(String[] args) {
        // ---- canvas matching: orientation
        Model.CanvasDef both = new Model.CanvasDef();
        both.orientation = Model.ORIENT_BOTH;
        check(both.matches(false, "com.example.app", "own"), "both matches portrait");
        check(both.matches(true, "com.example.app", "own"), "both matches landscape");

        Model.CanvasDef portrait = new Model.CanvasDef();
        portrait.orientation = Model.ORIENT_PORTRAIT;
        check(portrait.matches(false, "com.example.app", "own"), "portrait matches portrait");
        check(!portrait.matches(true, "com.example.app", "own"), "portrait hidden in landscape");

        Model.CanvasDef landscape = new Model.CanvasDef();
        landscape.orientation = Model.ORIENT_LANDSCAPE;
        check(landscape.matches(true, "com.example.app", "own"), "landscape matches landscape");
        check(!landscape.matches(false, "com.example.app", "own"), "landscape hidden in portrait");

        // ---- canvas matching: apps
        check(both.matches(false, null, "own"),
                "all-app canvas shows when foreground unknown");
        check(!both.matches(false, "own", "own"),
                "all-app canvas hides over own settings");
        Model.CanvasDef targeted = new Model.CanvasDef();
        targeted.apps.add("com.example.game");
        check(targeted.matches(false, "com.example.game", "own"),
                "targeted canvas shows for its app");
        check(!targeted.matches(false, "com.example.other", "own"),
                "targeted canvas hides for other apps");
        check(!targeted.matches(false, null, "own"),
                "targeted canvas hides when foreground unknown");
        targeted.apps.add("own");
        check(targeted.matches(false, "own", "own"),
                "explicitly targeting own app shows over settings");

        // ---- WebAPK targeting (runs inside Chrome; class name tells it apart)
        Model.CanvasDef webapk = new Model.CanvasDef();
        webapk.apps.add("org.chromium.webapk.abc123");
        check(webapk.matches(false, "com.android.chrome",
                        "org.chromium.chrome.browser.webapps.WebApkActivity", "own"),
                "webapk canvas shows for WebApkActivity");
        check(webapk.matches(false, "com.android.chrome",
                        "org.chromium.chrome.browser.webapps.WebappActivity", "own"),
                "webapk canvas shows for WebappActivity");
        check(!webapk.matches(false, "com.android.chrome",
                        "org.chromium.chrome.browser.ChromeTabbedActivity", "own"),
                "webapk canvas hides for ordinary Chrome");
        check(!webapk.matches(false, "com.android.chrome", null, "own"),
                "webapk canvas hides when class unknown");
        check(!webapk.matches(false, "com.example.other",
                        "org.chromium.chrome.browser.webapps.WebApkActivity", "own"),
                "webapk class outside Chrome does not match");
        check(webapk.matches(false, "org.chromium.webapk.abc123", null, "own"),
                "webapk exact package still matches");
        Model.CanvasDef chromeOnly = new Model.CanvasDef();
        chromeOnly.apps.add("com.android.chrome");
        check(chromeOnly.matches(false, "com.android.chrome",
                        "org.chromium.chrome.browser.webapps.WebApkActivity", "own"),
                "chrome-targeted canvas also shows over WebAPK (reported as Chrome)");
        check(Model.isWebApkPackage("org.chromium.webapk.x"), "webapk package prefix");
        check(!Model.isWebApkPackage("com.android.chrome"), "chrome is not webapk pkg");
        check(!Model.isWebApkForeground(null, "WebApkActivity"),
                "webapk foreground needs Chrome package");

        Model.CanvasDef disabled = new Model.CanvasDef();
        disabled.enabled = false;
        check(!disabled.matches(false, "com.example.app", "own"),
                "disabled canvas never matches");

        // ---- snapping / clamping
        check(Model.snap(37, 25, true) == 25, "snap 37 -> 25 (grid 25)");
        check(Model.snap(38, 25, true) == 50, "snap 38 -> 50 (grid 25)");
        check(Model.snap(37, 25, false) == 37, "snap off keeps value");
        Model.WidgetDef w = new Model.WidgetDef(Model.TYPE_CLOCK);
        w.x = 990; w.y = -50; w.w = 400; w.h = 10; w.alpha = 300;
        w.clampGeometry();
        check(w.x == 600 && w.y == 0 && w.h == 24 && w.alpha == 100,
                "geometry clamped into canvas");

        // ---- colour helpers
        check(Model.parseHex("#40C4FF", 0) == 0xFF40C4FF, "parse #RRGGBB");
        check(Model.parseHex("zzz", 0xFF112233) == 0xFF112233, "parse invalid falls back");
        check("#40C4FF".equals(Model.hex(0xFF40C4FF)), "hex round-trip");
        check(Model.withAlphaPercent(0xFF40C4FF, 50) == 0x7F40C4FF, "alpha percent");

        // ---- JSON round-trip of a full config
        Model.Config config = Model.Config.defaultConfig();
        config.setupDone = true;
        config.gridSnap = false;
        config.gridSize = 10;
        Model.CanvasDef extra = new Model.CanvasDef();
        extra.name = "ゲーム用 \"横\" キャンバス\n改行";
        extra.orientation = Model.ORIENT_LANDSCAPE;
        extra.apps.add("com.example.game");
        Model.WidgetDef image = new Model.WidgetDef(Model.TYPE_IMAGE);
        image.imageFile = "img-test.bin";
        image.imageFit = Model.FIT_CROP;
        image.imageData = "aGVsbG8=";
        image.fgColor = 0xFFFF80AB;
        extra.widgets.add(image);
        Model.WidgetDef clock = new Model.WidgetDef(Model.TYPE_CLOCK);
        clock.clockFormats.clear();
        clock.clockFormats.add("HH:mm:ss");
        clock.clockFormats.add("");
        clock.clockFormats.add("yyyy年M月d日");
        extra.widgets.add(clock);
        config.canvases.add(extra);

        String json = Json.write(config.toMap(true));
        Map<String, Object> parsed = Json.asMap(Json.parse(json));
        Model.Config back = Model.Config.fromMap(parsed);
        check(back.setupDone && !back.gridSnap && back.gridSize == 10,
                "config flags round-trip");
        check(back.canvases.size() == 2, "canvas count round-trip");
        Model.CanvasDef backExtra = back.canvases.get(1);
        check(backExtra.name.equals(extra.name), "canvas name with quotes/newline round-trip");
        check(Model.ORIENT_LANDSCAPE.equals(backExtra.orientation), "orientation round-trip");
        check(backExtra.apps.size() == 1
                && "com.example.game".equals(backExtra.apps.get(0)), "apps round-trip");
        Model.WidgetDef backImage = backExtra.widgets.get(0);
        check("img-test.bin".equals(backImage.imageFile)
                && Model.FIT_CROP.equals(backImage.imageFit)
                && "aGVsbG8=".equals(backImage.imageData)
                && backImage.fgColor == 0xFFFF80AB, "image widget round-trip incl. data");
        Model.WidgetDef backClock = backExtra.widgets.get(1);
        check(backClock.clockFormats.size() == 3
                && "yyyy年M月d日".equals(backClock.clockFormats.get(2)),
                "clock formats round-trip");

        clock.outlineWidth = 25;
        clock.outlineColor = 0xFF112233;
        String outlineJson = Json.write(config.toMap(false));
        Model.WidgetDef backOutline = Model.Config.fromMap(
                Json.asMap(Json.parse(outlineJson))).canvases.get(1).widgets.get(1);
        check(backOutline.outlineWidth == 25 && backOutline.outlineColor == 0xFF112233,
                "text outline round-trip");
        // Old configs without outline fields get the readable default.
        Map<String, Object> legacy = Json.asMap(Json.parse(
                "{\"canvases\":[{\"widgets\":[{\"type\":\"clock\"}]}]}"));
        Model.WidgetDef legacyWidget =
                Model.Config.fromMap(legacy).canvases.get(0).widgets.get(0);
        check(legacyWidget.outlineWidth == 12, "legacy config gets default outline");

        // Export without image data must not embed it.
        String local = Json.write(config.toMap(false));
        check(!local.contains("aGVsbG8="), "local save excludes image data");

        // Copy gets fresh ids.
        Model.CanvasDef copy = extra.copy();
        check(!copy.id.equals(extra.id)
                && !copy.widgets.get(0).id.equals(extra.widgets.get(0).id),
                "canvas copy has fresh ids");

        // Text fit: shrink only, by the tighter dimension.
        check(Model.textFitScale(100, 20, 1, 200, 40) == 1f, "text fit keeps size when roomy");
        check(Math.abs(Model.textFitScale(200, 20, 1, 100, 40) - 0.5f) < 0.001f,
                "text fit shrinks by width");
        check(Math.abs(Model.textFitScale(100, 20, 2, 200, 20) - 0.5f) < 0.001f,
                "text fit shrinks by height/lines");
        check(Model.textFitScale(0, 20, 1, 100, 40) == 1f, "text fit guards empty measure");

        // Percent input validation (focus-loss restore rule).
        check(Model.parsePercent("12.5", 0f, 100f) == 12.5f, "percent parses");
        check(Model.parsePercent(" 3 ", 0f, 100f) == 3f, "percent trims");
        check(Model.parsePercent("", 0f, 100f) == null, "percent empty invalid");
        check(Model.parsePercent("abc", 0f, 100f) == null, "percent non-numeric invalid");
        check(Model.parsePercent("100.1", 0f, 100f) == null, "percent over range invalid");
        check(Model.parsePercent("-1", 0f, 100f) == null, "percent under range invalid");
        check(Model.parsePercent("0", 0.1f, 100f) == null, "percent size zero invalid");
        check(Model.parsePercent("NaN", 0f, 100f) == null, "percent NaN invalid");

        // Malformed JSON is rejected, not silently swallowed.
        boolean threw = false;
        try {
            Json.parse("{not json");
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        check(threw, "malformed JSON throws");

        System.out.println("ALL " + passed + " TESTS PASSED");
    }
}
