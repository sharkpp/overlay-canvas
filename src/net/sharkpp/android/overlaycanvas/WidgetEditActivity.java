package net.sharkpp.android.overlaycanvas;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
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

import java.util.ArrayList;
import java.util.List;

/** Per-widget settings: appearance, type-specific options, exact geometry. */
public final class WidgetEditActivity extends Activity {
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

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.PAGE);
        root.addView(Ui.appBar(this, widget.typeLabel() + "ウィジェット",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { finish(); }
                }));
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 24));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        body.addView(previewCard());
        body.addView(typeCard());
        body.addView(appearanceCard());
        body.addView(geometryCard());
        initializing = false;
        refreshPreview();
    }

    private void save() {
        widget.clampGeometry();
        store.save(config);
        OverlayService.refresh(this);
        if (!initializing) refreshPreview();
    }

    // -------------------------------------------------------------- preview

    private LinearLayout previewCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "プレビュー", 13, Ui.MUTED, true));
        previewBox = new FrameLayout(this);
        previewBox.setBackgroundColor(0xFF37474F);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 240));
        lp.topMargin = Ui.dp(this, 6);
        card.addView(previewBox, lp);
        card.addView(Ui.button(this, "キャンバス全体を全画面プレビュー",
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
        LinearLayout card = Ui.card(this);
        if (Model.TYPE_CLOCK.equals(widget.type)) {
            card.addView(Ui.text(this, "表示フォーマット（最大3行）", 15, Ui.INK, true));
            card.addView(Ui.text(this,
                    "行ごとに書式を選べます。カスタムでは yyyy/MM/dd HH:mm のような書式を直接書けます。",
                    12, Ui.MUTED, false));
            for (int slot = 0; slot < 3; slot++) {
                card.addView(clockSlot(slot));
            }
        } else if (Model.TYPE_BATTERY.equals(widget.type)) {
            card.addView(Ui.text(this, "バッテリー表示", 15, Ui.INK, true));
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
            card.addView(Ui.text(this, "ネットワーク表示", 15, Ui.INK, true));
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
                        12, Ui.WARN, false));
                card.addView(Ui.button(this, "位置情報を許可する", new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        requestPermissions(new String[]{
                                android.Manifest.permission.ACCESS_FINE_LOCATION}, 1);
                    }
                }), Ui.matchWrap());
            }
        } else if (Model.TYPE_NOTIFICATIONS.equals(widget.type)) {
            card.addView(Ui.text(this, "通知アイコン表示", 15, Ui.INK, true));
            if (!Perms.hasNotificationListener(this)) {
                card.addView(Ui.text(this,
                        "⚠ 「通知へのアクセス」が未許可のため、このウィジェットは表示できません。",
                        13, Ui.WARN, false));
                card.addView(Ui.button(this, "通知へのアクセスを許可する",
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
            card.addView(Ui.text(this, "画像", 15, Ui.INK, true));
            card.addView(Ui.text(this,
                    widget.imageFile.isEmpty() ? "未設定" : "設定済み（配置画面で拡大できます。"
                            + "粗さは元画像の解像度次第です）",
                    13, Ui.MUTED, false));
            card.addView(Ui.button(this, "画像を選ぶ", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("image/*");
                    startActivityForResult(i, REQ_IMAGE);
                }
            }), Ui.matchWrap());
            card.addView(Ui.text(this, "収め方", 13, Ui.MUTED, true));
            RadioGroup fits = new RadioGroup(this);
            fits.setOrientation(RadioGroup.HORIZONTAL);
            final String[] values = {Model.FIT_CONTAIN, Model.FIT_CROP, Model.FIT_STRETCH};
            final String[] labels = {"全体表示", "切り抜き", "引き伸ばし"};
            for (int i = 0; i < values.length; i++) {
                RadioButton rb = new RadioButton(this);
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
        box.addView(Ui.text(this, (slot + 1) + "行目", 13, Ui.MUTED, true));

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
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "見た目", 15, Ui.INK, true));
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
                    12, Ui.MUTED, false));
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
                13, Ui.MUTED, true);
        box.addView(head);

        LinearLayout swatches = Ui.row(this);
        for (final int color : PALETTE) {
            Button b = new Button(this);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(color);
            bg.setCornerRadius(Ui.dp(this, 6));
            bg.setStroke(1, 0xFFB0BEC5);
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
        hex.setSingleLine(true);
        hex.setHint("#RRGGBB");
        hex.setText(Model.hex(current));
        hexRow.addView(hex, Ui.weight());
        hexRow.addView(Ui.button(this, "色を適用", new View.OnClickListener() {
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
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "位置と大きさ（画面に対する%）", 15, Ui.INK, true));
        card.addView(Ui.text(this,
                "配置画面でのドラッグでも変えられます。ここでは数値で細かく指定できます。",
                12, Ui.MUTED, false));
        final EditText x = percentField(widget.x, 0f, 100f);
        final EditText y = percentField(widget.y, 0f, 100f);
        final EditText w = percentField(widget.w, 0.1f, 100f);
        final EditText h = percentField(widget.h, 0.1f, 100f);
        LinearLayout row1 = Ui.row(this);
        row1.addView(labeled("左端 X", x), Ui.weight());
        row1.addView(labeled("上端 Y", y), Ui.weight());
        card.addView(row1);
        LinearLayout row2 = Ui.row(this);
        row2.addView(labeled("幅", w), Ui.weight());
        row2.addView(labeled("高さ", h), Ui.weight());
        card.addView(row2);
        card.addView(Ui.button(this, "位置と大きさを反映", new View.OnClickListener() {
            @Override public void onClick(View v) {
                widget.x = parsePercent(x, widget.x);
                widget.y = parsePercent(y, widget.y);
                widget.w = parsePercent(w, widget.w);
                widget.h = parsePercent(h, widget.h);
                save();
                // Reflect clamping back into the fields (and their
                // restore-on-invalid previous values).
                setPercentField(x, widget.x);
                setPercentField(y, widget.y);
                setPercentField(w, widget.w);
                setPercentField(h, widget.h);
                Toast.makeText(WidgetEditActivity.this, "反映しました",
                        Toast.LENGTH_SHORT).show();
            }
        }), Ui.matchWrap());
        return card;
    }

    private LinearLayout labeled(String label, EditText field) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(Ui.text(this, label, 12, Ui.MUTED, false));
        // Unit shown in grey inside the field (shared numeric-field rule).
        FrameLayout frame = new FrameLayout(this);
        frame.addView(field, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        TextView unit = Ui.text(this, "%", 14, Ui.MUTED, false);
        unit.setClickable(false);
        unit.setFocusable(false);
        FrameLayout.LayoutParams unitLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        unitLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        unitLp.rightMargin = Ui.dp(this, 8);
        frame.addView(unit, unitLp);
        box.addView(frame, Ui.matchWrap());
        return box;
    }

    /**
     * Numeric percent field per the shared rule: right-aligned, clearable
     * while focused, and on focus loss an empty/invalid value restores
     * the previous one (kept in the tag).
     */
    private EditText percentField(int normalized, final float min, final float max) {
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        et.setPadding(Ui.dp(this, 8), et.getPaddingTop(),
                Ui.dp(this, 30), et.getPaddingBottom());
        setPercentField(et, normalized);
        et.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) return;
                Float value = Model.parsePercent(et.getText().toString(), min, max);
                if (value == null) {
                    et.setText(String.valueOf(et.getTag()));
                } else {
                    String formatted = formatPercent(value);
                    et.setText(formatted);
                    et.setTag(formatted);
                }
            }
        });
        return et;
    }

    private void setPercentField(EditText et, int normalized) {
        String formatted = formatPercent(normalized / 10f);
        et.setText(formatted);
        et.setTag(formatted);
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
        final TextView head = Ui.text(this, label + ": " + value + unit, 13, Ui.MUTED, true);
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
                label + ": " + (value / 10f) + "dp", 13, Ui.MUTED, true);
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

    private CheckBox check(String label, boolean checked,
                           CompoundButton.OnCheckedChangeListener listener) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setChecked(checked);
        cb.setOnCheckedChangeListener(listener);
        return cb;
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
        if (!initializing) refreshPreview();
    }
}
