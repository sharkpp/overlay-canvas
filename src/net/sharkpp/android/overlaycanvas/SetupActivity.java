package net.sharkpp.android.overlaycanvas;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * First-run setup, kept separate from the settings screens.
 * Only the overlay permission is required; the rest unlock specific
 * widgets / canvas targeting and can be granted later from settings.
 */
public final class SetupActivity extends Activity {
    public static final String EXTRA_FROM_SETTINGS = "fromSettings";

    private Store store;
    private LinearLayout body;
    private Button finishButton;
    private boolean fromSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        fromSettings = getIntent().getBooleanExtra(EXTRA_FROM_SETTINGS, false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.PAGE);
        root.addView(Ui.appBar(this, "初期設定", fromSettings
                ? new View.OnClickListener() {
                    @Override public void onClick(View v) { finish(); }
                }
                : null));
        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        rebuild();
    }

    private void rebuild() {
        body.removeAllViews();

        LinearLayout intro = Ui.card(this);
        intro.addView(Ui.text(this, "かさねキャンバスへようこそ", 18, Ui.INK, true));
        TextView desc = Ui.text(this,
                "時計・バッテリー・ネットワーク・通知アイコン・画像のウィジェットを、"
                        + "「キャンバス」という画面単位で自由に配置して、他のアプリの上に重ねて表示します。\n\n"
                        + "キャンバスごとに縦向き／横向き、表示するアプリを指定できます。"
                        + "まずは必要な許可を確認しましょう。必須なのは最初の1つだけで、"
                        + "残りは使いたい機能に応じて後からでも許可できます。",
                14, Ui.MUTED, false);
        desc.setPadding(0, Ui.dp(this, 6), 0, 0);
        intro.addView(desc);
        body.addView(intro);

        body.addView(permissionCard(
                "他のアプリの上に表示（必須）",
                "オーバーレイ表示そのものに必要です。これがないと何も表示できません。",
                Perms.canOverlay(this),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(Perms.overlayIntent(SetupActivity.this));
                    }
                }));

        body.addView(permissionCard(
                "使用状況へのアクセス（アプリ指定用）",
                "キャンバスを「特定のアプリのときだけ表示」にする場合に、前面のアプリを判定するために必要です。"
                        + "全アプリ表示だけなら不要です。",
                Perms.hasUsageAccess(this),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(Perms.usageIntent());
                    }
                }));

        body.addView(permissionCard(
                "通知へのアクセス（通知アイコン用）",
                "通知アイコンウィジェットで、届いている通知のアイコンを表示するために必要です。",
                Perms.hasNotificationListener(this),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(Perms.notificationListenerIntent());
                    }
                }));

        if (Build.VERSION.SDK_INT >= 33) {
            body.addView(permissionCard(
                    "通知の表示（常駐通知用）",
                    "オーバーレイ表示中の常駐通知（停止ボタン付き）を出すために必要です。",
                    !Perms.needsPostNotifications(this),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            requestPermissions(
                                    new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
                        }
                    }));
        }

        body.addView(permissionCard(
                "位置情報（Wi-Fi名の表示用）",
                "ネットワークウィジェットでWi-FiのSSID（ネットワーク名）を表示する場合に必要です。"
                        + "許可しなくても「Wi-Fi」という種別は表示できます。",
                Perms.hasLocation(this),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        requestPermissions(
                                new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 2);
                    }
                }));

        finishButton = Ui.button(this,
                fromSettings ? "設定に戻る" : "設定を始める",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { finishSetup(); }
                });
        finishButton.setEnabled(Perms.canOverlay(this));
        if (!Perms.canOverlay(this)) {
            TextView note = Ui.text(this,
                    "「他のアプリの上に表示」を許可すると進めます。",
                    13, Ui.WARN, false);
            note.setPadding(0, 0, 0, Ui.dp(this, 6));
            body.addView(note);
        }
        body.addView(finishButton, Ui.matchWrap());
    }

    private LinearLayout permissionCard(String title, String desc, boolean granted,
                                        View.OnClickListener action) {
        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        TextView t = Ui.text(this, title, 15, Ui.INK, true);
        head.addView(t, Ui.weight());
        head.addView(Ui.text(this, granted ? "許可済み ✓" : "未許可",
                14, granted ? Ui.OK : Ui.WARN, true));
        card.addView(head);
        TextView d = Ui.text(this, desc, 13, Ui.MUTED, false);
        d.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        card.addView(d);
        if (!granted) {
            card.addView(Ui.button(this, "許可する", action), Ui.matchWrap());
        }
        return card;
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
