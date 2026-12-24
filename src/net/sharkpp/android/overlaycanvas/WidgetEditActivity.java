package net.sharkpp.android.overlaycanvas;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import net.sharkpp.android.uikit.AppHeader;
import net.sharkpp.android.uikit.NumericField;
import net.sharkpp.android.uikit.Ui;

import java.util.ArrayList;
import java.util.List;

/** Per-widget settings: appearance, type-specific options, exact geometry. */
public final class WidgetEditActivity extends BaseActivity {
    public static final String EXTRA_CANVAS_ID = "canvasId";
    public static final String EXTRA_WIDGET_ID = "widgetId";
    private static final int REQ_IMAGE = 2001;

    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFF000000, 0xFFFF5252, 0xFFFF9800, 0xFFFFCA28,
            0xFF69F0AE, 0xFF40C4FF, 0xFF448AFF, 0xFFB388FF, 0xFFFF80AB,
    };

    private Store store;
    private Model.Config config;
    private Model.CanvasDef canvas;
    private Model.WidgetDef widget;
    private FrameLayout previewBox;
    private boolean initializing = true;
    private ScrollView scrollView;
    private final EditText[] geometryFields = new EditText[4];
    private final List<EditText> hexFields = new ArrayList<EditText>();
    // Unsaved field texts carried across an appearance rebuild.
    private String[] pendingGeometryTexts;
    private List<String> pendingHexTexts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        config = store.load();
        canvas = config.findCanvas(getIntent().getStringExtra(EXTRA_CANVAS_ID));
        if (canvas != null) {
            String wid = getIntent().getStringExtra(EXTRA_WIDGET_ID);
            for (Model.WidgetDef w : canvas.widgets) {
                if (w.id.equals(wid)) widget = w;
            }
        }
        if (widget == null) {
            finish();
            return;
        }

        buildUi();
    }

    @Override
    protected void onAppearanceRebuild() {
        rebuildPreservingEdits();
    }

    /** Rebuild with the current theme, keeping unsaved field texts
     *  (geometry / colour code) and scroll position. Everything else
     *  is saved the moment it changes, so it rebuilds from the model. */
    private void rebuildPreservingEdits() {
        pendingGeometryTexts = new String[4];
        for (int i = 0; i < 4; i++) {
            pendingGeometryTexts[i] = geometryFields[i] == null
                    ? null : geometryFields[i].getText().toString();
        }
        pendingHexTexts = new ArrayList<String>();
        for (EditText hex : hexFields) {
            pendingHexTexts.add(hex.getText().toString());
        }
        buildUi();
    }

    private void buildUi() {
        initializing = true;
        hexFields.clear();
        final int scrollY = scrollView == null ? 0 : scrollView.getScrollY();
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(theme.page);
        AppHeader.Options ho = new AppHeader.Options();
        ho.title = widget.typeLabel() + "ウィジェット";
        ho.showMenu = false;
        ho.showBack = true;
        ho.onBack = new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        };
        root.addView(AppHeader.build(this, theme, ho));
        scrollView = new ScrollView(this);
        LinearLayout body = Ui.column(this);
        body.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 24));
        scrollView.addView(body);
        root.addView(scrollView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        body.addView(previewCard());
        body.addView(typeCard());
        body.addView(appearanceCard());
        body.addView(geometryCard());
        pendingGeometryTexts = null;
        pendingHexTexts = null;
        initializing = false;
        refreshPreview();
        if (scrollY > 0) {
            scrollView.post(new Runnable() {
                @Override public void run() { scrollView.scrollTo(0, scrollY); }
            });
        }
    }

    private void save() {
        widget.clampGeometry();
        store.save(config);
        OverlayService.refresh(this);
        if (!initializing) refreshPreview();
    }

    // -------------------------------------------------------------- preview

    private LinearLayout previewCard() {
        LinearLayout card = Ui.card(this, theme);
        card.addView(Ui.text(this, "プレビュー", 13, theme.muted, true));
        previewBox = new FrameLayout(this);
        // Fixed dark stand-in screen in both appearances, so widget
        // colours judge as they will on the real overlay.
        previewBox.setBackgroundColor(0xFF37474F);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 240));
        lp.topMargin = Ui.dp(this, 6);
        card.addView(previewBox, lp);
        card.addView(Ui.button(this, theme, "キャンバス全体を全画面プレビュー",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Intent i = new Intent(WidgetEditActivity.this,
                                PreviewActivity.class);
                        i.putExtra(PreviewActivity.EXTRA_CANVAS_ID, canvas.id);
                        startActivity(i);
                    }
                }), Ui.matchWrap());
        return card;
    }

    private void refreshPreview() {
        if (previewBox == null) return;
        previewBox.removeAllViews();
        WidgetView wv = new WidgetView(this, widget, store);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int w = Math.max(Ui.dp(this, 24), widget.w * screenW / Model.GRID);
        int h = Math.max(Ui.dp(this, 16),
                Math.min(Ui.dp(this, 220), widget.h * screenH / Model.GRID));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.min(w, screenW - Ui.dp(this, 60)), h);
        lp.gravity = Gravity.CENTER;
        previewBox.addView(wv, lp);
        WidgetView.State s = WidgetView.State.sample();
        s.notificationAccess = Perms.hasNotificationListener(this);
        if (s.notificationAccess) {
            s.notifications = NotificationListener.snapshot(getPackageName());
        }
        wv.update(s);
    }

    // ------------------------------------------------------------ type card

    private LinearLayout typeCard() {
        LinearLayout card = Ui.card(this, theme);
        if (Model.TYPE_CLOCK.equals(widget.type)) {
            card.addView(Ui.text(this, "表示フォーマット（最大3行）", 15, theme.ink, true));
            card.addView(Ui.text(this,
                    "行ごとに書式を選べます。カスタムでは yyyy/MM/dd HH:mm のような書式を直接書けます。",
                    12, theme.muted, false));
            for (int slot = 0; slot < 3; slot++) {
                card.addView(clockSlot(slot));
            }
        } else if (Model.TYPE_BATTERY.equals(widget.type)) {
            card.addView(Ui.text(this, "バッテリー表示", 15, theme.ink, true));
            card.addView(check("残り%を表示", widget.showPercent,
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                            widget.showPercent = v; save();
                        }
                    }));
            card.addView(check("インジケータ（電池アイコン）を表示", widget.showIndicator,
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                            widget.showIndicator = v; save();
                        }
                    }));
            card.addView(check("充電中を表示", widget.showCharging,
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                            widget.showCharging = v; save();
                        }
                    }));
        } else if (Model.TYPE_NETWORK.equals(widget.type)) {
            card.addView(Ui.text(this, "ネットワーク表示", 15, theme.ink, true));
            card.addView(check("種別（Wi-Fi / モバイル等）を表示", widget.showLabel,
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                            widget.showLabel = v; save();
                        }
                    }));
            card.addView(check("Wi-Fi名（SSID）を表示", widget.showSsid,
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                            widget.showSsid = v; save();
                        }
                    }));
            if (!Perms.hasLocation(this)) {
                card.addView(Ui.text(this,
                        "SSIDの取得には位置情報の許可が必要です（種別だけなら不要）。",
                        12, theme.warn, false));
                card.addView(Ui.button(this, theme, "位置情報を許可する", new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        requestPermissions(new String[]{
                                android.Manifest.permission.ACCESS_FINE_LOCATION}, 1);
                    }
                }), Ui.matchWrap());
            }
        } else if (Model.TYPE_NOTIFICATIONS.equals(widget.type)) {
            card.addView(Ui.text(this, "通知アイコン表示", 15, theme.ink, true));
            if (!Perms.hasNotificationListener(this)) {
                card.addView(Ui.text(this,
                        "⚠ 「通知へのアクセス」が未許可のため、このウィジェットは表示できません。",
                        13, theme.warn, false));
                card.addView(Ui.button(this, theme, "通知へのアクセスを許可する",
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                startActivity(Perms.notificationListenerIntent());
                            }
                        }), Ui.matchWrap());
            }
            card.addView(slider("最大アイコン数", widget.maxIcons, 1, 16, "個",
                    new SliderListener() {
                        @Override public void onChange(int v) {
                            widget.maxIcons = v; save();
                        }
                    }));
            card.addView(check("あふれた分を +N で表示", widget.showCount,
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                            widget.showCount = v; save();
                        }
                    }));
            card.addView(check("通知がないとき「通知なし」と表示", widget.showWhenEmpty,
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                            widget.showWhenEmpty = v; save();
                        }
                    }));
        } else if (Model.TYPE_IMAGE.equals(widget.type)) {
            card.addView(Ui.text(this, "画像", 15, theme.ink, true));
            card.addView(Ui.text(this,
                    widget.imageFile.isEmpty() ? "未設定" : "設定済み（配置画面で拡大できます。"
                            + "粗さは元画像の解像度次第です）",
                    13, theme.muted, false));
            card.addView(Ui.button(this, theme, "画像を選ぶ", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("image/*");
                    startActivityForResult(i, REQ_IMAGE);
                }
            }), Ui.matchWrap());
            card.addView(Ui.text(this, "収め方", 13, theme.muted, true));
            RadioGroup fits = new RadioGroup(this);
            fits.setOrientation(RadioGroup.HORIZONTAL);
            final String[] values = {Model.FIT_CONTAIN, Model.FIT_CROP, Model.FIT_STRETCH};
            final String[] labels = {"全体表示", "切り抜き", "引き伸ばし"};
            for (int i = 0; i < values.length; i++) {
                RadioButton rb = new RadioButton(this);
                rb.setTextColor(theme.ink);
                rb.setText(labels[i]);
                rb.setId(i + 1);
                rb.setChecked(values[i].equals(widget.imageFit));
                fits.addView(rb);
            }
            fits.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(RadioGroup g, int checkedId) {
                    widget.imageFit = values[checkedId - 1];
                    save();
                }
            });
            card.addView(fits);
        }
        return card;
    }

    private LinearLayout clockSlot(final int slot) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(this, 8), 0, 0);
        box.addView(Ui.text(this, (slot + 1) + "行目", 13, theme.muted, true));

        String current = slot < widget.clockFormats.size()
                ? widget.clockFormats.get(slot) : "";
        List<String> labels = new ArrayList<String>();
        int selected = Model.CLOCK_PRESETS.length; // custom
        for (int i = 0; i < Model.CLOCK_PRESETS.length; i++) {
            labels.add(Model.CLOCK_PRESETS[i][1]);
            if (Model.CLOCK_PRESETS[i][0].equals(current)) selected = i;
        }
        labels.add("カスタム書式…");

        final EditText custom = new EditText(this);
        custom.setTextColor(theme.ink);
        custom.setHintTextColor(theme.faint);
        custom.setSingleLine(true);
        custom.setHint("例: yyyy年M月d日 HH:mm");
        custom.setText(selected == Model.CLOCK_PRESETS.length ? current : "");
        custom.setVisibility(selected == Model.CLOCK_PRESETS.length
                ? View.VISIBLE : View.GONE);
        custom.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void afterTextChanged(Editable s) {
                if (!initializing && custom.getVisibility() == View.VISIBLE) {
                    setClockFormat(slot, s.toString());
                }
            }
        });

        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_dropdown_item, labels));
        spinner.setSelection(selected);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (pos == Model.CLOCK_PRESETS.length) {
                    custom.setVisibility(View.VISIBLE);
                    if (!initializing) setClockFormat(slot, custom.getText().toString());
                } else {
                    custom.setVisibility(View.GONE);
                    if (!initializing) setClockFormat(slot, Model.CLOCK_PRESETS[pos][0]);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        box.addView(spinner, Ui.matchWrap());
        box.addView(custom, Ui.matchWrap());
        return box;
    }

    private void setClockFormat(int slot, String pattern) {
        while (widget.clockFormats.size() <= slot) widget.clockFormats.add("");
        widget.clockFormats.set(slot, pattern);
        save();
    }

    // ------------------------------------------------------- appearance card

    private LinearLayout appearanceCard() {
        LinearLayout card = Ui.card(this, theme);
        card.addView(Ui.text(this, "見た目", 15, theme.ink, true));
        card.addView(slider("透明度（全体）", widget.alpha, 5, 100, "%",
                new SliderListener() {
                    @Override public void onChange(int v) { widget.alpha = v; save(); }
                }));
        card.addView(colorPicker("文字・アイコンの色", widget.fgColor,
                new ColorListener() {
                    @Override public void onColor(int argb) { widget.fgColor = argb; save(); }
                }));
        card.addView(colorPicker("背景色", widget.bgColor, new ColorListener() {
            @Override public void onColor(int argb) { widget.bgColor = argb; save(); }
        }));
        card.addView(slider("背景の濃さ", widget.bgAlpha, 0, 100, "%",
                new SliderListener() {
                    @Override public void onChange(int v) { widget.bgAlpha = v; save(); }
                }));
        if (!Model.TYPE_IMAGE.equals(widget.type)) {
            card.addView(slider("文字サイズ", widget.textSizeSp, 8, 72, "sp",
                    new SliderListener() {
                        @Override public void onChange(int v) {
                            widget.textSizeSp = v; save();
                        }
                    }));
        }
        if (!Model.TYPE_IMAGE.equals(widget.type)) {
            card.addView(Ui.text(this,
                    "文字はウィジェットの大きさに収まるよう自動で縮小されます"
                            + "（大きくしたいときはウィジェット自体を広げてください）。",
                    12, theme.muted, false));
            card.addView(sliderTenths("文字の縁取りの太さ", widget.outlineWidth, 0, 40,
                    new SliderListener() {
                        @Override public void onChange(int v) {
                            widget.outlineWidth = v; save();
                        }
                    }));
            card.addView(colorPicker("縁取りの色", widget.outlineColor,
                    new ColorListener() {
                        @Override public void onColor(int argb) {
                            widget.outlineColor = argb; save();
                        }
                    }));
        }
        card.addView(slider("角の丸み", widget.cornerDp, 0, 48, "dp",
                new SliderListener() {
                    @Override public void onChange(int v) { widget.cornerDp = v; save(); }
                }));
        return card;
    }

    private interface ColorListener {
        void onColor(int argb);
    }

    private LinearLayout colorPicker(String label, final int current,
                                     final ColorListener listener) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(this, 8), 0, 0);
        final TextView head = Ui.text(this, label + "  " + Model.hex(current),
                13, theme.muted, true);
        box.addView(head);

        LinearLayout swatches = Ui.row(this);
        for (final int color : PALETTE) {
            Button b = new Button(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(color);
            bg.setCornerRadius(Ui.dp(this, 6));
            bg.setStroke(1, theme.faint);
            b.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, Ui.dp(this, 36), 1f);
            lp.rightMargin = Ui.dp(this, 4);
            b.setLayoutParams(lp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    head.setText(label + "  " + Model.hex(color));
                    listener.onColor(color);
                }
            });
            swatches.addView(b);
        }
        box.addView(swatches);

        LinearLayout hexRow = Ui.row(this);
        final EditText hex = new EditText(this);
        hex.setTextColor(theme.ink);
        hex.setHintTextColor(theme.faint);
        hex.setSingleLine(true);
        hex.setHint("#RRGGBB");
        hex.setText(Model.hex(current));
        if (pendingHexTexts != null && hexFields.size() < pendingHexTexts.size()) {
            hex.setText(pendingHexTexts.get(hexFields.size()));
        }
        hexFields.add(hex);
        hexRow.addView(hex, Ui.weight());
        hexRow.addView(Ui.button(this, theme, "色を適用", new View.OnClickListener() {
            @Override public void onClick(View v) {
                int parsed = Model.parseHex(hex.getText().toString(), Integer.MIN_VALUE);
                if (parsed == Integer.MIN_VALUE) {
                    Toast.makeText(WidgetEditActivity.this,
                            "#RRGGBB の形で入力してください", Toast.LENGTH_SHORT).show();
                    return;
                }
                head.setText(label + "  " + Model.hex(parsed));
                listener.onColor(parsed);
            }
        }));
        box.addView(hexRow);
        return box;
    }

    // --------------------------------------------------------- geometry card

    private LinearLayout geometryCard() {
        LinearLayout card = Ui.card(this, theme);
        card.addView(Ui.text(this, "位置と大きさ（画面に対する%）", 15, theme.ink, true));
        card.addView(Ui.text(this,
                "配置画面でのドラッグでも変えられます。ここでは数値で細かく指定できます。",
                12, theme.muted, false));
        LinearLayout row1 = Ui.row(this);
        row1.addView(percentField(0, "左端 X", widget.x, 0f, 100f), Ui.weight());
        row1.addView(percentField(1, "上端 Y", widget.y, 0f, 100f), Ui.weight());
        card.addView(row1);
        LinearLayout row2 = Ui.row(this);
        row2.addView(percentField(2, "幅", widget.w, 0.1f, 100f), Ui.weight());
        row2.addView(percentField(3, "高さ", widget.h, 0.1f, 100f), Ui.weight());
        card.addView(row2);
        card.addView(Ui.button(this, theme, "位置と大きさを反映", new View.OnClickListener() {
            @Override public void onClick(View v) {
                for (EditText field : geometryFields) {
                    NumericField.restore(field);
                }
                widget.x = parsePercent(geometryFields[0], widget.x);
                widget.y = parsePercent(geometryFields[1], widget.y);
                widget.w = parsePercent(geometryFields[2], widget.w);
                widget.h = parsePercent(geometryFields[3], widget.h);
                save();
                // Reflect clamping back into the fields (and their
                // restore-on-invalid previous values).
                setPercentField(geometryFields[0], widget.x);
                setPercentField(geometryFields[1], widget.y);
                setPercentField(geometryFields[2], widget.w);
                setPercentField(geometryFields[3], widget.h);
                Toast.makeText(WidgetEditActivity.this, "反映しました",
                        Toast.LENGTH_SHORT).show();
            }
        }), Ui.matchWrap());
        return card;
    }

    /**
     * Numeric percent field via ui-kit NumericField (shared rule:
     * right-aligned, clearable while focused, previous value restored
     * on focus loss when empty/invalid/out of range, % in grey inside
     * the field).
     */
    private LinearLayout percentField(int index, String label, int normalized,
                                      float min, float max) {
        NumericField.Options o = new NumericField.Options();
        o.label = label;
        o.value = formatPercent(normalized / 10f);
        o.unit = "%";
        o.decimal = true;
        o.min = min;
        o.max = max;
        LinearLayout field = NumericField.build(this, theme, o);
        EditText edit = NumericField.findEditText(field);
        geometryFields[index] = edit;
        if (pendingGeometryTexts != null && pendingGeometryTexts[index] != null) {
            edit.setText(pendingGeometryTexts[index]);
        }
        return field;
    }

    private void setPercentField(EditText et, int normalized) {
        et.setText(formatPercent(normalized / 10f));
        NumericField.restore(et);
    }

    private String formatPercent(float value) {
        float rounded = Math.round(value * 10f) / 10f;
        if (rounded == Math.floor(rounded)) {
            return String.valueOf((int) rounded);
        }
        return String.format(java.util.Locale.US, "%.1f", rounded);
    }

    private int parsePercent(EditText et, int fallback) {
        try {
            return Math.round(Float.parseFloat(et.getText().toString()) * 10f);
        } catch (Exception e) {
            return fallback;
        }
    }

    // --------------------------------------------------------------- helpers

    private interface SliderListener {
        void onChange(int value);
    }

    private LinearLayout slider(String label, int value, final int min, int max,
                                final String unit, final SliderListener listener) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(this, 6), 0, 0);
        final TextView head = Ui.text(this, label + ": " + value + unit, 13, theme.muted, true);
        box.addView(head);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(value - min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int v = min + progress;
                head.setText(label + ": " + v + unit);
                if (fromUser) listener.onChange(v);
            }

            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        box.addView(bar, Ui.matchWrap());
        return box;
    }

    /** Slider whose value is in tenths (e.g. outline width 12 = 1.2dp). */
    private LinearLayout sliderTenths(String label, int value, final int min, int max,
                                      final SliderListener listener) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(this, 6), 0, 0);
        final TextView head = Ui.text(this,
                label + ": " + (value / 10f) + "dp", 13, theme.muted, true);
        box.addView(head);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(value - min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                int v = min + progress;
                head.setText(label + ": " + (v / 10f) + "dp"
                        + (v == 0 ? "（なし）" : ""));
                if (fromUser) listener.onChange(v);
            }

            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        box.addView(bar, Ui.matchWrap());
        return box;
    }

    private LinearLayout check(String label, boolean checked,
                               final CompoundButton.OnCheckedChangeListener listener) {
        return Ui.checkRow(this, theme, label, null, checked, true,
                new Ui.BoolListener() {
                    @Override public void onChange(boolean value) {
                        listener.onCheckedChanged(null, value);
                    }
                });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_IMAGE || resultCode != RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        try {
            widget.imageFile = store.importImage(uri);
            save();
            Toast.makeText(this, "画像を設定しました", Toast.LENGTH_SHORT).show();
            recreate();
        } catch (Exception e) {
            Toast.makeText(this, "画像を設定できませんでした: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (syncAppearanceOnResume()) {
            rebuildPreservingEdits();
        } else if (!initializing) {
            refreshPreview();
        }
    }
}
