package net.sharkpp.android.overlaycanvas;

import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.sharkpp.android.uikit.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Full-screen preview of the canvas being edited, at real size and
 * position with live data. Background cycles dark / light / checker so
 * transparency and outlines can be judged against different scenes.
 * For checking over another app, use the "他アプリ上でプレビュー" toggle,
 * which forces this canvas onto the overlay instead.
 */
public final class PreviewActivity extends BaseActivity {
    public static final String EXTRA_CANVAS_ID = "canvasId";

    private Store store;
    private Model.CanvasDef canvas;
    private FrameLayout root;
    private final List<WidgetView> widgetViews = new ArrayList<WidgetView>();
    private int backgroundMode = 0; // 0 dark, 1 light, 2 checker
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            WidgetView.State state = LiveState.build(PreviewActivity.this);
            state.preview = true;
            for (WidgetView wv : widgetViews) wv.update(state);
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        Model.Config config = store.load();
        canvas = config.findCanvas(getIntent().getStringExtra(EXTRA_CANVAS_ID));
        if (canvas == null) {
            finish();
            return;
        }
        if (Model.ORIENT_PORTRAIT.equals(canvas.orientation)) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else if (Model.ORIENT_LANDSCAPE.equals(canvas.orientation)) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        }
        // True full screen including the cutout area, so y=0% is the
        // physical top edge just like the overlay over a fullscreen app.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowManager.LayoutParams attrs = getWindow().getAttributes();
            attrs.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            getWindow().setAttributes(attrs);
        }
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);

        root = new FrameLayout(this);
        applyBackground();
        setContentView(root);
        // Lay widgets out once the real size is known (and on rotation).
        root.post(new Runnable() {
            @Override public void run() { layoutWidgets(); }
        });
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int ol, int ot, int or, int ob) {
                if (r - l != or - ol || b - t != ob - ot) layoutWidgets();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncAppearanceOnResume();
        // Pick up edits made since the preview was opened.
        Model.Config config = store.load();
        Model.CanvasDef fresh = config.findCanvas(canvas.id);
        if (fresh != null) canvas = fresh;
        layoutWidgets();
        handler.post(tick);
    }

    @Override
    protected void onAppearanceRebuild() {
        // Background mode and canvas are kept in fields; only the
        // control bar's framework styling follows the appearance.
        // The preview backgrounds themselves (dark / light / checker)
        // are user-cycled stand-ins for other apps' screens and do
        // not follow the app theme.
        layoutWidgets();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    private void layoutWidgets() {
        if (root.getWidth() == 0) return;
        root.removeAllViews();
        widgetViews.clear();
        int w = root.getWidth();
        int h = root.getHeight();
        for (Model.WidgetDef def : canvas.widgets) {
            WidgetView wv = new WidgetView(this, def, store);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    Math.max(1, def.w * w / Model.GRID),
                    Math.max(1, def.h * h / Model.GRID));
            lp.leftMargin = def.x * w / Model.GRID;
            lp.topMargin = def.y * h / Model.GRID;
            root.addView(wv, lp);
            widgetViews.add(wv);
        }
        root.addView(controls());
        WidgetView.State state = LiveState.build(this);
        state.preview = true;
        for (WidgetView wv : widgetViews) wv.update(state);
    }

    private LinearLayout controls() {
        LinearLayout bar = Ui.row(this);
        // Fixed dark bar over the preview in both appearances, like
        // the editor canvas: it floats over a stand-in screen.
        bar.setBackgroundColor(0xCC212121);
        bar.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 22));
        TextView label = Ui.text(this, "プレビュー: " + canvas.name, 13, 0xFFFFFFFF, true);
        bar.addView(label, Ui.weight());
        android.widget.Button bgButton = Ui.button(this, "背景切替",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        backgroundMode = (backgroundMode + 1) % 3;
                        applyBackground();
                    }
                });
        bgButton.setTextColor(0xFFFFFFFF);
        bar.addView(bgButton);
        android.widget.Button closeButton = Ui.button(this, "閉じる",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { finish(); }
                });
        closeButton.setTextColor(0xFFFFFFFF);
        bar.addView(closeButton);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        bar.setLayoutParams(lp);
        return bar;
    }

    private void applyBackground() {
        if (backgroundMode == 0) {
            root.setBackgroundColor(0xFF263238);
        } else if (backgroundMode == 1) {
            root.setBackgroundColor(0xFFECEFF1);
        } else {
            int cell = Ui.dp(this, 16);
            Bitmap bmp = Bitmap.createBitmap(cell * 2, cell * 2, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint paint = new Paint();
            paint.setColor(0xFFFFFFFF);
            c.drawRect(0, 0, cell * 2, cell * 2, paint);
            paint.setColor(0xFFB0BEC5);
            c.drawRect(0, 0, cell, cell, paint);
            c.drawRect(cell, cell, cell * 2, cell * 2, paint);
            BitmapDrawable drawable = new BitmapDrawable(getResources(), bmp);
            drawable.setTileModeXY(android.graphics.Shader.TileMode.REPEAT,
                    android.graphics.Shader.TileMode.REPEAT);
            root.setBackground(drawable);
        }
    }
}
