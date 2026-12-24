package net.sharkpp.android.overlaycanvas;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.sharkpp.android.uikit.AppHeader;
import net.sharkpp.android.uikit.AppPicker;
import net.sharkpp.android.uikit.Ui;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pick target apps for a canvas; selecting none means "all apps".
 * Uses ui-kit's AppPicker (search / filter / checkbox rows). The home
 * screen is included as a selectable target via
 * {@link AppPicker#loadLauncherAndHomeApps}, and WebAPKs appear as
 * their own packages (foreground matching distinguishes them from
 * ordinary Chrome by usage-event class name; see Model).
 */
public final class AppPickerActivity extends BaseActivity {
    public static final String EXTRA_CANVAS_ID = "canvasId";

    /** Icons are loaded with the entries; cache across rebuilds. */
    private static List<AppPicker.Entry> entriesCache;

    private Store store;
    private Model.Config config;
    private Model.CanvasDef canvas;
    private TextView summary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        config = store.load();
        canvas = config.findCanvas(getIntent().getStringExtra(EXTRA_CANVAS_ID));
        if (canvas == null) {
            finish();
            return;
        }
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (canvas != null && syncAppearanceOnResume()) buildUi();
    }

    @Override
    protected void onAppearanceRebuild() {
        // Selection is saved on every tap, so rebuilding only loses
        // the picker's transient search text / filter.
        buildUi();
    }

    private void buildUi() {
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(theme.page);
        AppHeader.Options ho = new AppHeader.Options();
        ho.title = "表示するアプリ";
        ho.showMenu = false;
        ho.showBack = true;
        ho.onBack = new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        };
        root.addView(AppHeader.build(this, theme, ho));

        LinearLayout head = Ui.column(this);
        head.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), 0);
        summary = Ui.text(this, "", 14, theme.ink, true);
        head.addView(summary);
        if (!Perms.hasUsageAccess(this)) {
            TextView warn = Ui.text(this,
                    "⚠ アプリ指定を有効にするには「使用状況へのアクセス」が必要です。",
                    12, theme.warn, false);
            head.addView(warn);
            head.addView(Ui.button(this, theme, "使用状況へのアクセスを許可する",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            startActivity(Perms.usageIntent());
                        }
                    }), Ui.matchWrap());
        }
        root.addView(head);

        if (entriesCache == null) {
            entriesCache = AppPicker.loadLauncherAndHomeApps(this);
        }
        // LinkedHashSet keeps the saved selection order, which the
        // canvas list shows first-three of.
        final Set<String> selected = new LinkedHashSet<String>(canvas.apps);
        AppPicker.Options o = new AppPicker.Options();
        o.includeSystem = true;
        View picker = AppPicker.build(this, theme, entriesCache, selected, o,
                new AppPicker.Listener() {
                    @Override
                    public void onSelectionChanged(Set<String> sel) {
                        canvas.apps = new ArrayList<String>(sel);
                        store.save(config);
                        OverlayService.refresh(AppPickerActivity.this);
                        updateSummary();
                    }
                });
        LinearLayout pickerWrap = Ui.column(this);
        pickerWrap.setPadding(Ui.dp(this, 14), Ui.dp(this, 8),
                Ui.dp(this, 14), Ui.dp(this, 14));
        pickerWrap.addView(picker, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(pickerWrap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        updateSummary();
    }

    private void updateSummary() {
        summary.setText(canvas.apps.isEmpty()
                ? "登録なし = 全てのアプリで表示"
                : canvas.apps.size() + "件のアプリで表示");
    }
}
