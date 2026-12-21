package net.sharkpp.android.overlaycanvas;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;

/**
 * Hamburger-drawer navigation per the shared Android screen structure:
 * キャンバス一覧 (dashboard) / 共通設定 / 初期設定 (separate activity) /
 * バージョン情報, plus デバッグ once developer mode is enabled by
 * double-tapping the icon on the version page. Per-canvas settings are a
 * sub-screen of the list; placement and widget editing are activities.
 */
public final class MainActivity extends Activity {
    private static final int SCREEN_LIST = 0;
    private static final int SCREEN_CANVAS = 1;
    private static final int SCREEN_COMMON = 2;
    private static final int SCREEN_VERSION = 3;
    private static final int SCREEN_LICENSE = 4;
    private static final int SCREEN_DEBUG = 5;

    private static final String VERSION = "0.3.3";
    private static final String REPO_URL = "https://github.com/sharkpp/overlay-canvas";

    private static final int REQ_EXPORT = 1001;
    private static final int REQ_IMPORT = 1002;

    private Store store;
    private Model.Config config;
    private int screen = SCREEN_LIST;
    private String canvasId = null;
    private LinearLayout body;
    private TextView titleView;
    private TextView navButton;
    private FrameLayout drawerRoot;
    private LinearLayout drawerPanel;
    private long lastIconTap = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        config = store.load();
        if (!config.setupDone) {
            startActivity(new Intent(this, SetupActivity.class));
            finish();
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.PAGE);
        LinearLayout bar = Ui.appBar(this, "かさねキャンバス",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (screen == SCREEN_CANVAS || screen == SCREEN_LICENSE) {
                            goBack();
                        } else {
                            setDrawerOpen(true);
                        }
                    }
                });
        navButton = (TextView) bar.getChildAt(0);
        titleView = (TextView) bar.getChildAt(1);
        root.addView(bar);
        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 24));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout frame = new FrameLayout(this);
        frame.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        drawerRoot = buildDrawer();
        frame.addView(drawerRoot, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(frame);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (body == null) return; // redirected to setup
        config = store.load();
        maybeAutoStart();
        rebuild();
    }

    @Override
    public void onBackPressed() {
        if (!goBack()) super.onBackPressed();
    }

    private boolean goBack() {
        if (drawerRoot != null && drawerRoot.getVisibility() == View.VISIBLE) {
            setDrawerOpen(false);
            return true;
        }
        if (screen == SCREEN_LICENSE) {
            screen = SCREEN_VERSION;
            rebuild();
            return true;
        }
        if (screen != SCREEN_LIST) {
            screen = SCREEN_LIST;
            canvasId = null;
            rebuild();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------- drawer

    private FrameLayout buildDrawer() {
        FrameLayout drawer = new FrameLayout(this);
        drawer.setVisibility(View.GONE);
        View scrim = new View(this);
        scrim.setBackgroundColor(0x66000000);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setDrawerOpen(false); }
        });
        drawer.addView(scrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setBackgroundColor(Ui.CARD);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Ui.dp(this, 280), FrameLayout.LayoutParams.MATCH_PARENT);
        lp.gravity = Gravity.START;
        drawer.addView(drawerPanel, lp);
        return drawer;
    }

    private void setDrawerOpen(boolean open) {
        if (open) rebuildDrawerItems();
        drawerRoot.setVisibility(open ? View.VISIBLE : View.GONE);
    }

    private void rebuildDrawerItems() {
        drawerPanel.removeAllViews();
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Ui.ACCENT);
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 16));
        ImageView icon = new ImageView(this);
        try {
            icon.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName()));
        } catch (Exception ignored) {
        }
        header.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        TextView name = Ui.text(this, "かさねキャンバス", 17, 0xFFFFFFFF, true);
        name.setPadding(0, Ui.dp(this, 8), 0, 0);
        header.addView(name);
        header.addView(Ui.text(this, "v" + VERSION, 12, 0xFFBBDEFB, false));
        drawerPanel.addView(header);

        drawerPanel.addView(drawerItem("キャンバス一覧", screen == SCREEN_LIST,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showScreen(SCREEN_LIST); }
                }));
        drawerPanel.addView(drawerItem("共通設定", screen == SCREEN_COMMON,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showScreen(SCREEN_COMMON); }
                }));
        drawerPanel.addView(drawerItem("初期設定", false,
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        setDrawerOpen(false);
                        Intent i = new Intent(MainActivity.this, SetupActivity.class);
                        i.putExtra(SetupActivity.EXTRA_FROM_SETTINGS, true);
                        startActivity(i);
                    }
                }));
        drawerPanel.addView(drawerItem("バージョン情報", screen == SCREEN_VERSION,
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showScreen(SCREEN_VERSION); }
                }));
        if (store.developerMode()) {
            drawerPanel.addView(drawerItem("デバッグ", screen == SCREEN_DEBUG,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { showScreen(SCREEN_DEBUG); }
                    }));
        }
    }

    private TextView drawerItem(String label, boolean selected,
                                View.OnClickListener listener) {
        TextView item = Ui.text(this, label, 16,
                selected ? Ui.ACCENT : Ui.INK, selected);
        item.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 14));
        if (selected) item.setBackgroundColor(0xFFE3F2FD);
        item.setOnClickListener(listener);
        return item;
    }

    private void showScreen(int target) {
        screen = target;
        if (target == SCREEN_LIST) canvasId = null;
        setDrawerOpen(false);
        rebuild();
    }

    private void maybeAutoStart() {
        if (config.overlayEnabled && !OverlayService.running && Perms.canOverlay(this)) {
            OverlayService.start(this);
        }
    }

    private void save() {
        store.save(config);
        OverlayService.refresh(this);
    }

    private void rebuild() {
        body.removeAllViews();
        if (screen == SCREEN_CANVAS) {
            Model.CanvasDef c = config.findCanvas(canvasId);
            if (c == null) {
                screen = SCREEN_LIST;
                rebuildList();
                return;
            }
            titleView.setText("キャンバスの設定");
            rebuildCanvas(c);
        } else if (screen == SCREEN_COMMON) {
            titleView.setText("共通設定");
            rebuildCommon();
        } else if (screen == SCREEN_VERSION) {
            titleView.setText("バージョン情報");
            rebuildVersion();
        } else if (screen == SCREEN_LICENSE) {
            titleView.setText("ライセンス表示");
            rebuildLicense();
        } else if (screen == SCREEN_DEBUG) {
            titleView.setText("デバッグ");
            rebuildDebug();
        } else {
            titleView.setText("かさねキャンバス");
            rebuildList();
        }
        boolean subScreen = screen == SCREEN_CANVAS || screen == SCREEN_LICENSE;
        navButton.setText(subScreen ? "‹" : "☰");
        navButton.setTextSize(subScreen ? 30 : 22);
    }

    // ------------------------------------------------------------ list

    private void rebuildList() {
        body.addView(statusCard());

        body.addView(Ui.text(this, "キャンバス", 17, Ui.INK, true));
        TextView hint = Ui.text(this,
                "カードをタップするとキャンバスの編集画面が開きます。"
                        + "条件（向き・アプリ）に合うキャンバスがすべて重なって表示されます。"
                        + "並び順が重なり順です（下のものが手前）。",
                12, Ui.MUTED, false);
        hint.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        body.addView(hint);

        if (config.canvases.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.text(this, "キャンバスがありません。下のボタンから追加してください。",
                    14, Ui.MUTED, false));
            body.addView(empty);
        }
        for (int i = 0; i < config.canvases.size(); i++) {
            body.addView(canvasCard(config.canvases.get(i), i));
        }

        Button add = Ui.button(this, "＋ キャンバスを追加", new View.OnClickListener() {
            @Override public void onClick(View v) { addCanvas(); }
        });
        body.addView(add, Ui.matchWrap());

    }

    private LinearLayout statusCard() {
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(this, "オーバーレイ表示", 16, Ui.INK, true));
        String status;
        if (!Perms.canOverlay(this)) {
            status = "「他のアプリの上に表示」が未許可のため表示できません";
        } else if (config.overlayEnabled) {
            status = OverlayService.running ? "表示中（この画面では隠れています）" : "オン（開始中…）";
        } else {
            status = "オフ";
        }
        texts.addView(Ui.text(this, status, 13,
                Perms.canOverlay(this) ? Ui.MUTED : Ui.WARN, false));
        row.addView(texts, Ui.weight());
        Switch sw = new Switch(this);
        sw.setChecked(config.overlayEnabled && Perms.canOverlay(this));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                if (checked && !Perms.canOverlay(MainActivity.this)) {
                    startActivity(Perms.overlayIntent(MainActivity.this));
                    b.setChecked(false);
                    return;
                }
                config.overlayEnabled = checked;
                save();
                if (checked) OverlayService.start(MainActivity.this);
                else OverlayService.stop(MainActivity.this);
                rebuild();
            }
        });
        row.addView(sw);
        card.addView(row);
        String previewId = store.previewCanvasId();
        Model.CanvasDef preview = previewId == null ? null : config.findCanvas(previewId);
        if (preview != null) {
            LinearLayout previewRow = Ui.row(this);
            previewRow.setPadding(0, Ui.dp(this, 8), 0, 0);
            previewRow.addView(Ui.text(this,
                    "プレビュー表示中: " + preview.name
                            + "（向き・アプリを問わずこのキャンバスだけ表示）",
                    13, Ui.WARN, true), Ui.weight());
            previewRow.addView(Ui.button(this, "プレビュー終了",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            store.setPreviewCanvasId(null);
                            OverlayService.refresh(MainActivity.this);
                            rebuild();
                        }
                    }));
            card.addView(previewRow);
        }
        return card;
    }

    private LinearLayout canvasCard(final Model.CanvasDef c, final int index) {
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.TOP);

        boolean landscape = Model.ORIENT_LANDSCAPE.equals(c.orientation);
        ThumbnailView thumb = new ThumbnailView(this, c, store);
        LinearLayout.LayoutParams thumbLp = landscape
                ? new LinearLayout.LayoutParams(Ui.dp(this, 110), Ui.dp(this, 58))
                : new LinearLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 110));
        thumbLp.rightMargin = Ui.dp(this, 12);
        row.addView(thumb, thumbLp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(this, c.name, 16, Ui.INK, true));
        texts.addView(Ui.text(this, "向き: " + c.orientationLabel(), 13, Ui.MUTED, false));
        texts.addView(Ui.text(this, "使われる場面: " + usageLabel(c), 13, Ui.MUTED, false));
        texts.addView(Ui.text(this, "ウィジェット: " + c.widgets.size() + "個",
                13, Ui.MUTED, false));
        if (!c.apps.isEmpty() && !Perms.hasUsageAccess(this)) {
            texts.addView(Ui.text(this,
                    "⚠ 使用状況へのアクセスが未許可のため、このキャンバスは表示されません",
                    12, Ui.WARN, false));
        }
        row.addView(texts, Ui.weight());

        Switch sw = new Switch(this);
        sw.setChecked(c.enabled);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                c.enabled = checked;
                save();
            }
        });
        row.addView(sw);
        card.addView(row);

        LinearLayout buttons = Ui.row(this);
        buttons.setPadding(0, Ui.dp(this, 8), 0, 0);
        buttons.addView(Ui.button(this, "キャンバスを編集", new View.OnClickListener() {
            @Override public void onClick(View v) {
                canvasId = c.id;
                screen = SCREEN_CANVAS;
                rebuild();
            }
        }), Ui.weight());
        buttons.addView(Ui.button(this, "配置", new View.OnClickListener() {
            @Override public void onClick(View v) { openPlacement(c); }
        }), Ui.weight());
        buttons.addView(Ui.button(this, "↑", new View.OnClickListener() {
            @Override public void onClick(View v) { moveCanvas(index, -1); }
        }));
        buttons.addView(Ui.button(this, "↓", new View.OnClickListener() {
            @Override public void onClick(View v) { moveCanvas(index, 1); }
        }));
        buttons.addView(Ui.button(this, "複製", new View.OnClickListener() {
            @Override public void onClick(View v) {
                config.canvases.add(index + 1, c.copy());
                save();
                rebuild();
            }
        }));
        buttons.addView(Ui.button(this, "削除", new View.OnClickListener() {
            @Override public void onClick(View v) { confirmDeleteCanvas(c); }
        }));
        card.addView(buttons);
        // Tapping anywhere else on the card also opens the editor.
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                canvasId = c.id;
                screen = SCREEN_CANVAS;
                rebuild();
            }
        });
        return card;
    }

    private String usageLabel(Model.CanvasDef c) {
        if (c.apps.isEmpty()) return "全てのアプリ";
        StringBuilder sb = new StringBuilder();
        int shown = Math.min(3, c.apps.size());
        for (int i = 0; i < shown; i++) {
            if (i > 0) sb.append("、");
            sb.append(Apps.labelFor(this, c.apps.get(i)));
        }
        if (c.apps.size() > shown) sb.append(" 他").append(c.apps.size() - shown).append("件");
        return sb.toString() + " のとき";
    }

    private void moveCanvas(int index, int dir) {
        int to = index + dir;
        if (to < 0 || to >= config.canvases.size()) return;
        Model.CanvasDef c = config.canvases.remove(index);
        config.canvases.add(to, c);
        save();
        rebuild();
    }

    private void addCanvas() {
        final String[] labels = {"縦・横 両方", "縦向きのみ", "横向きのみ"};
        final String[] values = {Model.ORIENT_BOTH, Model.ORIENT_PORTRAIT, Model.ORIENT_LANDSCAPE};
        new AlertDialog.Builder(this)
                .setTitle("新しいキャンバスの向き")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        Model.CanvasDef c = new Model.CanvasDef();
                        c.orientation = values[which];
                        c.name = "キャンバス" + (config.canvases.size() + 1);
                        Model.WidgetDef clock = new Model.WidgetDef(Model.TYPE_CLOCK);
                        c.widgets.add(clock);
                        config.canvases.add(c);
                        save();
                        canvasId = c.id;
                        screen = SCREEN_CANVAS;
                        rebuild();
                    }
                })
                .show();
    }

    private void confirmDeleteCanvas(final Model.CanvasDef c) {
        new AlertDialog.Builder(this)
                .setTitle("キャンバスを削除")
                .setMessage("「" + c.name + "」を削除しますか？")
                .setPositiveButton("削除", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        config.canvases.remove(c);
                        save();
                        rebuild();
                    }
                })
                .setNegativeButton("キャンセル", null)
                .show();
    }

    private void openPlacement(Model.CanvasDef c) {
        Intent i = new Intent(this, PlacementActivity.class);
        i.putExtra(PlacementActivity.EXTRA_CANVAS_ID, c.id);
        startActivity(i);
    }

    // ------------------------------------------------------------ canvas

    /** Editing preview: full-screen, or forced onto other apps. */
    private LinearLayout previewCard(final Model.CanvasDef c) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "プレビュー", 15, Ui.INK, true));
        boolean landscape = Model.ORIENT_LANDSCAPE.equals(c.orientation);
        ThumbnailView thumb = new ThumbnailView(this, c, store);
        LinearLayout.LayoutParams thumbLp = landscape
                ? new LinearLayout.LayoutParams(Ui.dp(this, 260), Ui.dp(this, 140))
                : new LinearLayout.LayoutParams(Ui.dp(this, 140), Ui.dp(this, 260));
        thumbLp.gravity = Gravity.CENTER_HORIZONTAL;
        thumbLp.topMargin = Ui.dp(this, 6);
        thumbLp.bottomMargin = Ui.dp(this, 6);
        card.addView(thumb, thumbLp);
        card.addView(Ui.button(this, "全画面でプレビュー", new View.OnClickListener() {
            @Override public void onClick(View v) { openPreview(c); }
        }), Ui.matchWrap());
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 6), 0, 0);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(this, "他のアプリの上でプレビュー", 14, Ui.INK, false));
        texts.addView(Ui.text(this,
                "オンの間、このキャンバスだけが向き・アプリを問わず表示されます。"
                        + "ゲームなどに切り替えて確認できます。",
                12, Ui.MUTED, false));
        row.addView(texts, Ui.weight());
        Switch sw = new Switch(this);
        sw.setChecked(c.id.equals(store.previewCanvasId()));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                setPreview(c, checked, b);
            }
        });
        row.addView(sw);
        card.addView(row);
        return card;
    }

    private void openPreview(Model.CanvasDef c) {
        Intent i = new Intent(this, PreviewActivity.class);
        i.putExtra(PreviewActivity.EXTRA_CANVAS_ID, c.id);
        startActivity(i);
    }

    private void setPreview(Model.CanvasDef c, boolean checked, CompoundButton toggle) {
        if (checked && !Perms.canOverlay(this)) {
            startActivity(Perms.overlayIntent(this));
            toggle.setChecked(false);
            return;
        }
        store.setPreviewCanvasId(checked ? c.id : null);
        if (checked) {
            OverlayService.start(this);
            Toast.makeText(this, "プレビュー表示中です。アプリを切り替えて確認できます",
                    Toast.LENGTH_SHORT).show();
        } else {
            OverlayService.refresh(this);
        }
    }

    private void rebuildCanvas(final Model.CanvasDef c) {
        body.addView(previewCard(c));
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "名前", 13, Ui.MUTED, true));
        EditText name = new EditText(this);
        name.setText(c.name);
        name.setSingleLine(true);
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void afterTextChanged(Editable s) {
                c.name = s.toString();
                save();
            }
        });
        card.addView(name, Ui.matchWrap());

        card.addView(Ui.text(this, "端末の向き", 13, Ui.MUTED, true));
        RadioGroup orient = new RadioGroup(this);
        orient.setOrientation(RadioGroup.HORIZONTAL);
        final String[] values = {Model.ORIENT_PORTRAIT, Model.ORIENT_LANDSCAPE, Model.ORIENT_BOTH};
        final String[] labels = {"縦向き", "横向き", "両方（自動回転）"};
        for (int i = 0; i < values.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setText(labels[i]);
            rb.setId(i + 1);
            rb.setChecked(values[i].equals(c.orientation));
            orient.addView(rb);
        }
        orient.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup g, int checkedId) {
                c.orientation = values[checkedId - 1];
                save();
            }
        });
        card.addView(orient);

        card.addView(Ui.text(this, "表示するアプリ", 13, Ui.MUTED, true));
        card.addView(Ui.text(this, c.apps.isEmpty()
                        ? "登録なし = 全てのアプリで表示"
                        : usageLabel(c),
                14, Ui.INK, false));
        if (!c.apps.isEmpty() && !Perms.hasUsageAccess(this)) {
            TextView warn = Ui.text(this,
                    "⚠ 前面アプリの判定には「使用状況へのアクセス」が必要です。",
                    12, Ui.WARN, false);
            card.addView(warn);
            card.addView(Ui.button(this, "使用状況へのアクセスを許可する",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            startActivity(Perms.usageIntent());
                        }
                    }), Ui.matchWrap());
        }
        card.addView(Ui.button(this, "アプリを選択…", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(MainActivity.this, AppPickerActivity.class);
                i.putExtra(AppPickerActivity.EXTRA_CANVAS_ID, c.id);
                startActivity(i);
            }
        }), Ui.matchWrap());
        body.addView(card);

        Button placement = Ui.button(this, "配置を編集（ドラッグ・拡大・グリッド）",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { openPlacement(c); }
                });
        body.addView(placement, Ui.matchWrap());

        TextView head = Ui.text(this, "ウィジェット", 17, Ui.INK, true);
        head.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 8));
        body.addView(head);

        if (c.widgets.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.text(this, "ウィジェットがありません。追加してください。",
                    14, Ui.MUTED, false));
            body.addView(empty);
        }
        for (int i = 0; i < c.widgets.size(); i++) {
            body.addView(widgetRow(c, c.widgets.get(i), i));
        }
        body.addView(Ui.button(this, "＋ ウィジェットを追加", new View.OnClickListener() {
            @Override public void onClick(View v) { addWidget(c); }
        }), Ui.matchWrap());
    }

    private LinearLayout widgetRow(final Model.CanvasDef c,
                                   final Model.WidgetDef w, final int index) {
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.row(this);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(this, w.typeLabel(), 15, Ui.INK, true));
        texts.addView(Ui.text(this, widgetSummary(w), 12, Ui.MUTED, false));
        String unavailable = unavailableReason(w.type);
        if (unavailable != null) {
            texts.addView(Ui.text(this, "⚠ " + unavailable, 12, Ui.WARN, false));
        }
        row.addView(texts, Ui.weight());
        row.addView(Ui.button(this, "編集", new View.OnClickListener() {
            @Override public void onClick(View v) { openWidgetEdit(c, w); }
        }));
        card.addView(row);
        LinearLayout buttons = Ui.row(this);
        buttons.addView(Ui.button(this, "↑", new View.OnClickListener() {
            @Override public void onClick(View v) { moveWidget(c, index, -1); }
        }), Ui.weight());
        buttons.addView(Ui.button(this, "↓", new View.OnClickListener() {
            @Override public void onClick(View v) { moveWidget(c, index, 1); }
        }), Ui.weight());
        buttons.addView(Ui.button(this, "複製", new View.OnClickListener() {
            @Override public void onClick(View v) {
                c.widgets.add(index + 1, w.copy());
                save();
                rebuild();
            }
        }), Ui.weight());
        buttons.addView(Ui.button(this, "削除", new View.OnClickListener() {
            @Override public void onClick(View v) {
                c.widgets.remove(w);
                save();
                rebuild();
            }
        }), Ui.weight());
        card.addView(buttons);
        return card;
    }

    private String widgetSummary(Model.WidgetDef w) {
        String pos = "位置 " + (w.x / 10) + "%, " + (w.y / 10)
                + "% / 大きさ " + (w.w / 10) + "% × " + (w.h / 10) + "%";
        if (Model.TYPE_CLOCK.equals(w.type)) {
            StringBuilder sb = new StringBuilder();
            for (String f : w.clockFormats) {
                if (f == null || f.length() == 0) continue;
                if (sb.length() > 0) sb.append(" / ");
                sb.append(WidgetView.formatClock(f, System.currentTimeMillis()));
            }
            return sb + "　" + pos;
        }
        if (Model.TYPE_IMAGE.equals(w.type)) {
            return (w.imageFile.isEmpty() ? "画像未設定" : "画像設定済み") + "　" + pos;
        }
        return pos;
    }

    /** Why a widget type cannot work right now, or null when it can. */
    private String unavailableReason(String type) {
        if (Model.TYPE_NOTIFICATIONS.equals(type) && !Perms.hasNotificationListener(this)) {
            return "通知へのアクセスが未許可のため表示できません";
        }
        return null;
    }

    private void moveWidget(Model.CanvasDef c, int index, int dir) {
        int to = index + dir;
        if (to < 0 || to >= c.widgets.size()) return;
        Model.WidgetDef w = c.widgets.remove(index);
        c.widgets.add(to, w);
        save();
        rebuild();
    }

    private void addWidget(final Model.CanvasDef c) {
        final String[] types = {Model.TYPE_CLOCK, Model.TYPE_BATTERY, Model.TYPE_NETWORK,
                Model.TYPE_NOTIFICATIONS, Model.TYPE_IMAGE};
        String[] labels = new String[types.length];
        for (int i = 0; i < types.length; i++) {
            labels[i] = new Model.WidgetDef(types[i]).typeLabel();
            String reason = unavailableReason(types[i]);
            if (reason != null) labels[i] += "（要許可）";
        }
        new AlertDialog.Builder(this)
                .setTitle("ウィジェットを追加")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        String type = types[which];
                        if (Model.TYPE_NOTIFICATIONS.equals(type)
                                && !Perms.hasNotificationListener(MainActivity.this)) {
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("通知へのアクセスが必要です")
                                    .setMessage("通知アイコンウィジェットには「通知へのアクセス」の許可が必要です。"
                                            + "許可画面を開きますか？（ウィジェット自体は先に追加できます）")
                                    .setPositiveButton("許可画面を開く",
                                            new DialogInterface.OnClickListener() {
                                                @Override
                                                public void onClick(DialogInterface dd, int w) {
                                                    addWidgetOfType(c, type);
                                                    startActivity(Perms.notificationListenerIntent());
                                                }
                                            })
                                    .setNegativeButton("追加だけする",
                                            new DialogInterface.OnClickListener() {
                                                @Override
                                                public void onClick(DialogInterface dd, int w) {
                                                    addWidgetOfType(c, type);
                                                }
                                            })
                                    .show();
                            return;
                        }
                        addWidgetOfType(c, type);
                    }
                })
                .show();
    }

    private void addWidgetOfType(Model.CanvasDef c, String type) {
        Model.WidgetDef w = new Model.WidgetDef(type);
        // Cascade new widgets so they do not stack exactly on each other.
        int offset = (c.widgets.size() % 5) * 40;
        w.x = Model.clamp(w.x + offset, 0, Model.GRID - w.w);
        w.y = Model.clamp(w.y + offset, 0, Model.GRID - w.h);
        c.widgets.add(w);
        save();
        openWidgetEdit(c, w);
    }

    private void openWidgetEdit(Model.CanvasDef c, Model.WidgetDef w) {
        Intent i = new Intent(this, WidgetEditActivity.class);
        i.putExtra(WidgetEditActivity.EXTRA_CANVAS_ID, c.id);
        i.putExtra(WidgetEditActivity.EXTRA_WIDGET_ID, w.id);
        startActivity(i);
    }

    // ------------------------------------------------------------ common

    private void rebuildCommon() {
        LinearLayout backup = Ui.card(this);
        backup.addView(Ui.text(this, "設定のバックアップ", 16, Ui.INK, true));
        backup.addView(Ui.text(this,
                "キャンバスとウィジェットの設定（画像を含む）をJSONファイルに保存／復元します。",
                13, Ui.MUTED, false));
        backup.addView(Ui.button(this, "エクスポート", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/json");
                i.putExtra(Intent.EXTRA_TITLE, "overlaycanvas-settings.json");
                startActivityForResult(i, REQ_EXPORT);
            }
        }), Ui.matchWrap());
        backup.addView(Ui.button(this, "インポート", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                startActivityForResult(i, REQ_IMPORT);
            }
        }), Ui.matchWrap());
        body.addView(backup);

        LinearLayout perms = Ui.card(this);
        perms.addView(Ui.text(this, "許可の状態", 16, Ui.INK, true));
        perms.addView(permRow("他のアプリの上に表示（必須）", Perms.canOverlay(this),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(Perms.overlayIntent(MainActivity.this));
                    }
                }));
        perms.addView(permRow("使用状況へのアクセス（アプリ指定）", Perms.hasUsageAccess(this),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(Perms.usageIntent());
                    }
                }));
        perms.addView(permRow("通知へのアクセス（通知アイコン）",
                Perms.hasNotificationListener(this),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startActivity(Perms.notificationListenerIntent());
                    }
                }));
        perms.addView(permRow("位置情報（Wi-Fi名）", Perms.hasLocation(this),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        requestPermissions(new String[]{
                                android.Manifest.permission.ACCESS_FINE_LOCATION}, 3);
                    }
                }));
        body.addView(perms);

    }


    // ------------------------------------------------- version / license

    private void rebuildVersion() {
        LinearLayout card = Ui.card(this);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView icon = new ImageView(this);
        try {
            icon.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName()));
        } catch (Exception ignored) {
        }
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 96), Ui.dp(this, 96));
        iconLp.gravity = Gravity.CENTER_HORIZONTAL;
        iconLp.topMargin = Ui.dp(this, 8);
        icon.setLayoutParams(iconLp);
        // Double-tapping the icon enables developer mode (shared rule);
        // the debug page then appears in the hamburger menu.
        icon.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                long now = System.currentTimeMillis();
                if (now - lastIconTap < 400) {
                    lastIconTap = 0;
                    if (!store.developerMode()) {
                        store.setDeveloperMode(true);
                        Toast.makeText(MainActivity.this,
                                "開発者モードを有効にしました（メニューに「デバッグ」が追加されます）",
                                Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(MainActivity.this,
                                "開発者モードは有効です", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    lastIconTap = now;
                }
            }
        });
        card.addView(icon);
        TextView name = Ui.text(this, "かさねキャンバス", 20, Ui.INK, true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Ui.dp(this, 10), 0, 0);
        card.addView(name, Ui.matchWrap());
        TextView sub = Ui.text(this, "Overlay Canvas", 13, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        card.addView(sub, Ui.matchWrap());
        TextView version = Ui.text(this, "バージョン " + VERSION, 15, Ui.INK, false);
        version.setGravity(Gravity.CENTER);
        version.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        card.addView(version, Ui.matchWrap());
        body.addView(card);

        LinearLayout links = Ui.card(this);
        links.addView(Ui.text(this, "リポジトリ", 13, Ui.MUTED, true));
        TextView repo = Ui.text(this, REPO_URL + "（公開予定）", 14, Ui.ACCENT, false);
        repo.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        repo.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)));
            }
        });
        links.addView(repo);
        links.addView(Ui.button(this, "ライセンス表示", new View.OnClickListener() {
            @Override public void onClick(View v) { showScreen(SCREEN_LICENSE); }
        }), Ui.matchWrap());
        body.addView(links);
    }

    private void rebuildLicense() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "かさねキャンバス (Overlay Canvas)", 16, Ui.INK, true));
        TextView mit = Ui.text(this,
                "MIT License\n\n"
                        + "Copyright (c) 2026 sharkpp\n\n"
                        + "Permission is hereby granted, free of charge, to any person obtaining a copy "
                        + "of this software and associated documentation files (the \"Software\"), to deal "
                        + "in the Software without restriction, including without limitation the rights "
                        + "to use, copy, modify, merge, publish, distribute, sublicense, and/or sell "
                        + "copies of the Software, and to permit persons to whom the Software is "
                        + "furnished to do so, subject to the following conditions:\n\n"
                        + "The above copyright notice and this permission notice shall be included in all "
                        + "copies or substantial portions of the Software.\n\n"
                        + "THE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR "
                        + "IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, "
                        + "FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE "
                        + "AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER "
                        + "LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, "
                        + "OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE "
                        + "SOFTWARE.",
                12, Ui.MUTED, false);
        mit.setPadding(0, Ui.dp(this, 6), 0, 0);
        card.addView(mit);
        body.addView(card);

        LinearLayout third = Ui.card(this);
        third.addView(Ui.text(this, "サードパーティ", 16, Ui.INK, true));
        third.addView(Ui.text(this,
                "外部ライブラリは使用していません（Android SDK のみ）。",
                13, Ui.MUTED, false));
        body.addView(third);
    }

    // ------------------------------------------------------------- debug

    /** Diagnostics; only reachable in developer mode. */
    private void rebuildDebug() {
        LinearLayout state = Ui.card(this);
        state.addView(Ui.text(this, "状態", 16, Ui.INK, true));
        int widgetCount = 0;
        for (Model.CanvasDef c : config.canvases) widgetCount += c.widgets.size();
        String previewId = store.previewCanvasId();
        Model.CanvasDef preview = previewId == null ? null : config.findCanvas(previewId);
        android.graphics.Point size = new android.graphics.Point();
        getWindowManager().getDefaultDisplay().getRealSize(size);
        state.addView(Ui.text(this,
                "オーバーレイサービス: " + (OverlayService.running ? "動作中" : "停止中") + "\n"
                        + "オーバーレイ表示設定: " + (config.overlayEnabled ? "オン" : "オフ") + "\n"
                        + "プレビュー中キャンバス: "
                        + (preview == null ? "なし" : preview.name) + "\n"
                        + "キャンバス: " + config.canvases.size() + "件 / ウィジェット: "
                        + widgetCount + "個\n"
                        + "前面アプリ（推定）: " + debugForeground() + "\n"
                        + "物理画面: " + size.x + " × " + size.y + " px\n"
                        + "設定バージョン: " + store.version(),
                13, Ui.MUTED, false));
        state.addView(Ui.button(this, "表示を更新", new View.OnClickListener() {
            @Override public void onClick(View v) { rebuild(); }
        }), Ui.matchWrap());
        body.addView(state);

        LinearLayout perms = Ui.card(this);
        perms.addView(Ui.text(this, "許可", 16, Ui.INK, true));
        perms.addView(Ui.text(this,
                "他のアプリの上に表示: " + yesNo(Perms.canOverlay(this)) + "\n"
                        + "使用状況へのアクセス: " + yesNo(Perms.hasUsageAccess(this)) + "\n"
                        + "通知へのアクセス: " + yesNo(Perms.hasNotificationListener(this)) + "\n"
                        + "位置情報: " + yesNo(Perms.hasLocation(this)) + "\n"
                        + "通知の表示: " + yesNo(!Perms.needsPostNotifications(this)),
                13, Ui.MUTED, false));
        body.addView(perms);

        LinearLayout actions = Ui.card(this);
        actions.addView(Ui.text(this, "操作", 16, Ui.INK, true));
        actions.addView(Ui.button(this, "オーバーレイを再起動", new View.OnClickListener() {
            @Override public void onClick(View v) {
                OverlayService.stop(MainActivity.this);
                config.overlayEnabled = true;
                save();
                OverlayService.start(MainActivity.this);
                Toast.makeText(MainActivity.this, "再起動しました", Toast.LENGTH_SHORT).show();
                rebuild();
            }
        }), Ui.matchWrap());
        actions.addView(Ui.button(this, "プレビューを終了", new View.OnClickListener() {
            @Override public void onClick(View v) {
                store.setPreviewCanvasId(null);
                OverlayService.refresh(MainActivity.this);
                rebuild();
            }
        }), Ui.matchWrap());
        actions.addView(Ui.button(this, "開発者モードを無効化", new View.OnClickListener() {
            @Override public void onClick(View v) {
                store.setDeveloperMode(false);
                Toast.makeText(MainActivity.this,
                        "開発者モードを無効にしました", Toast.LENGTH_SHORT).show();
                showScreen(SCREEN_LIST);
            }
        }), Ui.matchWrap());
        body.addView(actions);
    }

    private String yesNo(boolean v) {
        return v ? "許可済み" : "未許可";
    }

    /** Foreground package + class; the class distinguishes WebAPK from Chrome. */
    private String debugForeground() {
        if (!Perms.hasUsageAccess(this)) return "（使用状況へのアクセス未許可）";
        try {
            android.app.usage.UsageStatsManager usm = (android.app.usage.UsageStatsManager)
                    getSystemService(USAGE_STATS_SERVICE);
            if (usm == null) return "不明";
            long now = System.currentTimeMillis();
            android.app.usage.UsageEvents events =
                    usm.queryEvents(now - 10 * 60 * 1000, now);
            android.app.usage.UsageEvents.Event e =
                    new android.app.usage.UsageEvents.Event();
            String fg = null;
            String fgClass = null;
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                if (e.getEventType()
                                == android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND
                        || e.getEventType()
                                == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED) {
                    fg = e.getPackageName();
                    fgClass = e.getClassName();
                }
            }
            if (fg == null) return "不明";
            return fg + "\n前面クラス: " + (fgClass == null ? "不明" : fgClass)
                    + "\nWebAPK前面判定: "
                    + (Model.isWebApkForeground(fg, fgClass) ? "WebAPK" : "WebAPKではない");
        } catch (Exception ex) {
            return "取得失敗";
        }
    }

    private LinearLayout permRow(String label, boolean granted, View.OnClickListener action) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        row.addView(Ui.text(this, label, 14, Ui.INK, false), Ui.weight());
        if (granted) {
            row.addView(Ui.text(this, "許可済み ✓", 13, Ui.OK, true));
        } else {
            row.addView(Ui.button(this, "許可する", action));
        }
        return row;
    }

    // -------------------------------------------------------- import/export

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (requestCode == REQ_EXPORT) {
                OutputStream out = getContentResolver().openOutputStream(uri);
                if (out == null) throw new IllegalStateException("ファイルを開けません");
                try {
                    out.write(store.exportJson(config).getBytes(Charset.forName("UTF-8")));
                } finally {
                    out.close();
                }
                Toast.makeText(this, "エクスポートしました", Toast.LENGTH_SHORT).show();
            } else if (requestCode == REQ_IMPORT) {
                InputStream in = getContentResolver().openInputStream(uri);
                if (in == null) throw new IllegalStateException("ファイルを開けません");
                String json;
                try {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                    json = new String(bos.toByteArray(), Charset.forName("UTF-8"));
                } finally {
                    in.close();
                }
                final Model.Config imported = store.importJson(json);
                new AlertDialog.Builder(this)
                        .setTitle("インポート")
                        .setMessage("キャンバス" + imported.canvases.size()
                                + "件の設定で現在の設定を置き換えますか？")
                        .setPositiveButton("置き換える", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                config = imported;
                                save();
                                maybeAutoStart();
                                screen = SCREEN_LIST;
                                rebuild();
                                Toast.makeText(MainActivity.this,
                                        "インポートしました", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("キャンセル", null)
                        .show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "失敗しました: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
