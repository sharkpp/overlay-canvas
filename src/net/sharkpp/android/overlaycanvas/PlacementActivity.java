package net.sharkpp.android.overlaycanvas;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import net.sharkpp.android.uikit.AppHeader;
import net.sharkpp.android.uikit.Ui;

/**
 * Full-screen placement editor for one canvas: drag / resize / pinch zoom,
 * grid snapping toggle, fine nudge buttons. Changes save immediately.
 */
public final class PlacementActivity extends BaseActivity {
    public static final String EXTRA_CANVAS_ID = "canvasId";

    private Store store;
    private Model.Config config;
    private Model.CanvasDef canvas;
    private EditorView editor;
    private TextView selectedLabel;
    private TextView zoomLabel;
    private boolean previewLandscape;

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
        previewLandscape = Model.ORIENT_LANDSCAPE.equals(canvas.orientation);

        editor = new EditorView(this, store);
        editor.gridSnap = config.gridSnap;
        editor.gridSize = config.gridSize;
        editor.setCanvasDef(canvas, aspect());
        editor.setListener(new EditorView.Listener() {
            @Override public void onGeometryChanged() {
                save();
                updateSelectedLabel();
            }

            @Override public void onSelectionChanged(Model.WidgetDef selected) {
                updateSelectedLabel();
            }
        });
        buildUi();
    }

    /**
     * Header + toolbar around the editor. The EditorView instance is
     * kept across rebuilds (appearance switch, resume), so zoom, pan
     * and selection survive; its canvas surface keeps fixed dark
     * colours in both appearances (see BaseActivity).
     */
    private void buildUi() {
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(theme.page);
        AppHeader.Options ho = new AppHeader.Options();
        ho.title = "配置: " + canvas.name;
        ho.showMenu = false;
        ho.showBack = true;
        ho.onBack = new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        };
        root.addView(AppHeader.build(this, theme, ho));
        if (editor.getParent() != null) {
            ((android.view.ViewGroup) editor.getParent()).removeView(editor);
        }
        root.addView(editor, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(toolbar());
        setContentView(root);
        updateSelectedLabel();
        updateZoomLabel();
    }

    @Override
    protected void onAppearanceRebuild() {
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (editor == null) return;
        syncAppearanceOnResume();
        // Widget edits may have changed definitions while we were away.
        String selectedId = editor.selected() == null ? null : editor.selected().id;
        config = store.load();
        Model.CanvasDef fresh = config.findCanvas(canvas.id);
        if (fresh != null) {
            canvas = fresh;
            editor.gridSnap = config.gridSnap;
            editor.gridSize = config.gridSize;
            editor.setCanvasDef(canvas, aspect());
            if (selectedId != null) editor.select(selectedId);
        }
        buildUi();
    }

    private float aspect() {
        // Physical display aspect (including cutout / hidden bars), the
        // same rectangle the overlay and full-screen preview map onto.
        android.graphics.Point size = new android.graphics.Point();
        getWindowManager().getDefaultDisplay().getRealSize(size);
        float portrait = Math.min(size.x, size.y)
                / (float) Math.max(size.x, size.y);
        return previewLandscape ? 1f / portrait : portrait;
    }

    private void save() {
        store.save(config);
        OverlayService.refresh(this);
    }

    private LinearLayout toolbar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(theme.card);
        bar.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 10));

        selectedLabel = Ui.text(this, "", 13, theme.ink, true);
        bar.addView(selectedLabel);

        LinearLayout row1 = Ui.row(this);
        row1.addView(Ui.text(this, "グリッドにスナップ", 13, theme.ink, false));
        Switch snap = new Switch(this);
        snap.setChecked(config.gridSnap);
        snap.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                config.gridSnap = checked;
                editor.gridSnap = checked;
                save();
                editor.invalidate();
            }
        });
        row1.addView(snap);
        final int[] grids = {10, 25, 50};
        final String[] gridLabels = {"細かい", "標準", "粗い"};
        for (int i = 0; i < grids.length; i++) {
            final int grid = grids[i];
            TextView chip = Ui.chip(this, theme, gridLabels[i],
                    config.gridSize == grid, new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            config.gridSize = grid;
                            editor.gridSize = grid;
                            save();
                            editor.invalidate();
                            buildUi();
                        }
                    });
            chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 5),
                    Ui.dp(this, 10), Ui.dp(this, 5));
            row1.addView(chip);
        }
        bar.addView(row1);

        LinearLayout row2 = Ui.row(this);
        row2.addView(Ui.text(this, "拡大", 13, theme.ink, false));
        row2.addView(Ui.button(this, theme, "−", new View.OnClickListener() {
            @Override public void onClick(View v) {
                editor.setZoom(editor.zoom() / 1.4f);
                updateZoomLabel();
            }
        }), Ui.weight());
        zoomLabel = Ui.text(this, "100%", 13, theme.muted, false);
        row2.addView(zoomLabel);
        row2.addView(Ui.button(this, theme, "＋", new View.OnClickListener() {
            @Override public void onClick(View v) {
                editor.setZoom(editor.zoom() * 1.4f);
                updateZoomLabel();
            }
        }), Ui.weight());
        row2.addView(Ui.button(this, theme, "全体表示", new View.OnClickListener() {
            @Override public void onClick(View v) {
                editor.resetView();
                updateZoomLabel();
            }
        }), Ui.weight());
        if (Model.ORIENT_BOTH.equals(canvas.orientation)) {
            row2.addView(Ui.button(this, theme, "縦/横 切替", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    previewLandscape = !previewLandscape;
                    editor.setAspect(aspect());
                    updateZoomLabel();
                    updateSelectedLabel();
                }
            }), Ui.weight());
        }
        bar.addView(row2);

        LinearLayout row3 = Ui.row(this);
        row3.addView(Ui.text(this, "微調整", 13, theme.ink, false));
        final int step = 5;
        row3.addView(nudgeButton("←", -step, 0), Ui.weight());
        row3.addView(nudgeButton("↑", 0, -step), Ui.weight());
        row3.addView(nudgeButton("↓", 0, step), Ui.weight());
        row3.addView(nudgeButton("→", step, 0), Ui.weight());
        row3.addView(Ui.button(this, theme, "小さく", new View.OnClickListener() {
            @Override public void onClick(View v) { editor.resizeSelected(-10, -10); }
        }), Ui.weight());
        row3.addView(Ui.button(this, theme, "大きく", new View.OnClickListener() {
            @Override public void onClick(View v) { editor.resizeSelected(10, 10); }
        }), Ui.weight());
        bar.addView(row3);

        LinearLayout row4 = Ui.row(this);
        row4.addView(Ui.button(this, theme, "選択中を編集", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Model.WidgetDef sel = editor.selected();
                if (sel == null) return;
                Intent i = new Intent(PlacementActivity.this, WidgetEditActivity.class);
                i.putExtra(WidgetEditActivity.EXTRA_CANVAS_ID, canvas.id);
                i.putExtra(WidgetEditActivity.EXTRA_WIDGET_ID, sel.id);
                startActivity(i);
            }
        }), Ui.weight());
        row4.addView(Ui.button(this, theme, "複製", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Model.WidgetDef sel = editor.selected();
                if (sel == null) return;
                Model.WidgetDef copy = sel.copy();
                canvas.widgets.add(copy);
                save();
                editor.invalidate();
                editor.select(copy.id);
            }
        }), Ui.weight());
        row4.addView(Ui.button(this, theme, "削除", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Model.WidgetDef sel = editor.selected();
                if (sel == null) return;
                canvas.widgets.remove(sel);
                save();
                editor.select(null);
                editor.invalidate();
            }
        }), Ui.weight());
        bar.addView(row4);

        LinearLayout row5 = Ui.row(this);
        row5.addView(Ui.button(this, theme, "全画面プレビュー", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(PlacementActivity.this, PreviewActivity.class);
                i.putExtra(PreviewActivity.EXTRA_CANVAS_ID, canvas.id);
                startActivity(i);
            }
        }), Ui.weight());
        row5.addView(Ui.text(this, "他アプリ上でプレビュー", 13, theme.ink, false));
        Switch previewSwitch = new Switch(this);
        previewSwitch.setChecked(canvas.id.equals(store.previewCanvasId()));
        editor.previewOverlayActive = previewSwitch.isChecked();
        previewSwitch.setOnCheckedChangeListener(
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton b, boolean checked) {
                        if (checked && !Perms.canOverlay(PlacementActivity.this)) {
                            startActivity(Perms.overlayIntent(PlacementActivity.this));
                            buildUi();
                            return;
                        }
                        store.setPreviewCanvasId(checked ? canvas.id : null);
                        editor.previewOverlayActive = checked;
                        editor.invalidate();
                        if (checked) OverlayService.start(PlacementActivity.this);
                        else OverlayService.refresh(PlacementActivity.this);
                    }
                });
        row5.addView(previewSwitch);
        bar.addView(row5);

        TextView hint = Ui.text(this,
                "ドラッグで移動、右下の■で拡大縮小、ピンチで拡大して細かく配置できます。"
                        + "拡大中は空き場所のドラッグで表示位置をずらせます。",
                11, theme.muted, false);
        bar.addView(hint);
        return bar;
    }

    private Button nudgeButton(String label, final int dx, final int dy) {
        return Ui.button(this, theme, label, new View.OnClickListener() {
            @Override public void onClick(View v) { editor.nudgeSelected(dx, dy); }
        });
    }

    private void updateZoomLabel() {
        if (zoomLabel != null) {
            zoomLabel.setText(Math.round(editor.zoom() * 100) + "%");
        }
    }

    private void updateSelectedLabel() {
        if (selectedLabel == null) return;
        Model.WidgetDef sel = editor.selected();
        String orient = previewLandscape ? "横向きプレビュー" : "縦向きプレビュー";
        if (sel == null) {
            selectedLabel.setText(orient + " / ウィジェットをタップして選択");
        } else {
            selectedLabel.setText(orient + " / " + sel.typeLabel()
                    + "  位置 " + (sel.x / 10f) + "%, " + (sel.y / 10f)
                    + "%  大きさ " + (sel.w / 10f) + "% × " + (sel.h / 10f) + "%");
        }
    }
}
