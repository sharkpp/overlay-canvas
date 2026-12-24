package net.sharkpp.android.overlaycanvas;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import net.sharkpp.android.uikit.AppHeader;
import net.sharkpp.android.uikit.PermissionCheck;
import net.sharkpp.android.uikit.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * First-run setup, kept separate from the settings screens.
 * Only the overlay permission is required; the rest unlock specific
 * widgets / canvas targeting and can be granted later from settings.
 */
public final class SetupActivity extends BaseActivity {
    public static final String EXTRA_FROM_SETTINGS = "fromSettings";

    private Store store;
    private LinearLayout body;
    private ScrollView scrollView;
    private boolean fromSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        fromSettings = getIntent().getBooleanExtra(EXTRA_FROM_SETTINGS, false);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncAppearanceOnResume();
        buildUi();
    }

    @Override
    protected void onAppearanceRebuild() {
        buildUi();
    }

    private void buildUi() {
        final int scrollY = scrollView == null ? 0 : scrollView.getScrollY();
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(theme.page);
        AppHeader.Options ho = new AppHeader.Options();
        ho.title = "初期設定";
        ho.showMenu = false;
        ho.showBack = fromSettings;
        ho.onBack = new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        };
        root.addView(AppHeader.build(this, theme, ho));
        scrollView = new ScrollView(this);
        body = Ui.column(this);
        body.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        scrollView.addView(body);
        root.addView(scrollView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        rebuild();
        if (scrollY > 0) {
            scrollView.post(new Runnable() {
                @Override public void run() { scrollView.scrollTo(0, scrollY); }
            });
        }
    }

    private void rebuild() {
        body.removeAllViews();

        LinearLayout intro = Ui.card(this, theme);
        intro.addView(Ui.text(this, "かさねキャンバスへようこそ", 18, theme.ink, true));
        TextView desc = Ui.text(this,
                "時計・バッテリー・ネットワーク・通知アイコン・画像のウィジェットを、"
                        + "「キャンバス」という画面単位で自由に配置して、他のアプリの上に重ねて表示します。\n\n"
                        + "キャンバスごとに縦向き／横向き、表示するアプリを指定できます。"
                        + "まずは必要な許可を確認しましょう。必須なのは最初の1つだけで、"
                        + "残りは使いたい機能に応じて後からでも許可できます。",
                14, theme.muted, false);
        desc.setPadding(0, Ui.dp(this, 6), 0, 0);
        intro.addView(desc);
        body.addView(intro);

        List<PermissionCheck.Item> items = new ArrayList<PermissionCheck.Item>();
        items.add(permItem("overlay", "他のアプリの上に表示（必須）",
                "オーバーレイ表示そのものに必要です。これがないと何も表示できません。",
                Perms.canOverlay(this)));
        items.add(permItem("usage", "使用状況へのアクセス（アプリ指定用）",
                "キャンバスを「特定のアプリのときだけ表示」にする場合に、前面のアプリを判定するために必要です。"
                        + "全アプリ表示だけなら不要です。",
                Perms.hasUsageAccess(this)));
        items.add(permItem("notificationListener", "通知へのアクセス（通知アイコン用）",
                "通知アイコンウィジェットで、届いている通知のアイコンを表示するために必要です。",
                Perms.hasNotificationListener(this)));
        if (Build.VERSION.SDK_INT >= 33) {
            items.add(permItem("postNotifications", "通知の表示（常駐通知用）",
                    "オーバーレイ表示中の常駐通知（停止ボタン付き）を出すために必要です。",
                    !Perms.needsPostNotifications(this)));
        }
        items.add(permItem("location", "位置情報（Wi-Fi名の表示用）",
                "ネットワークウィジェットでWi-FiのSSID（ネットワーク名）を表示する場合に必要です。"
                        + "許可しなくても「Wi-Fi」という種別は表示できます。",
                Perms.hasLocation(this)));

        LinearLayout perms = Ui.card(this, theme);
        PermissionCheck.Options po = new PermissionCheck.Options();
        po.collapseWhenAllOk = false;
        perms.addView(PermissionCheck.build(this, theme, items, po,
                new PermissionCheck.Listener() {
                    @Override public void onAction(PermissionCheck.Item item) {
                        requestPermission(item.id);
                    }
                }));
        body.addView(perms);

        Button finishButton = Ui.button(this, theme,
                fromSettings ? "設定に戻る" : "設定を始める",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { finishSetup(); }
                });
        finishButton.setEnabled(Perms.canOverlay(this));
        if (!Perms.canOverlay(this)) {
            TextView note = Ui.text(this,
                    "「他のアプリの上に表示」を許可すると進めます。",
                    13, theme.warn, false);
            note.setPadding(0, 0, 0, Ui.dp(this, 6));
            body.addView(note);
        }
        body.addView(finishButton, Ui.matchWrap());
    }

    private PermissionCheck.Item permItem(String id, String label, String desc,
                                          boolean granted) {
        PermissionCheck.Item item = new PermissionCheck.Item(id, label, desc,
                granted ? PermissionCheck.State.OK : PermissionCheck.State.NG);
        item.actionLabel = "許可する";
        return item;
    }

    private void requestPermission(String id) {
        if ("overlay".equals(id)) {
            startActivity(Perms.overlayIntent(this));
        } else if ("usage".equals(id)) {
            startActivity(Perms.usageIntent());
        } else if ("notificationListener".equals(id)) {
            startActivity(Perms.notificationListenerIntent());
        } else if ("postNotifications".equals(id)) {
            requestPermissions(
                    new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        } else if ("location".equals(id)) {
            requestPermissions(
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 2);
        }
    }

    private void finishSetup() {
        Model.Config config = store.load();
        config.setupDone = true;
        if (config.canvases.isEmpty()) {
            config.canvases.addAll(Model.Config.defaultConfig().canvases);
        }
        config.overlayEnabled = true;
        store.save(config);
        if (Perms.canOverlay(this)) OverlayService.start(this);
        if (fromSettings) {
            finish();
        } else {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }
        Toast.makeText(this, "初期設定が完了しました", Toast.LENGTH_SHORT).show();
    }
}
