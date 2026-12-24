package net.sharkpp.android.overlaycanvas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.util.List;

/**
 * Placement editor: drag to move, corner handle to resize, pinch (or the
 * zoom buttons) to magnify for fine placement, optional grid snapping.
 * Geometry stays in the model's normalized 0..1000 coordinates.
 *
 * <p>The canvas surface keeps fixed dark colours in both light and
 * dark appearance: it stands in for another app's screen, and widget
 * colours (chosen by the user) must judge the same here, in the
 * preview, and on the real overlay. Only the surrounding chrome
 * (header / toolbar) follows the app theme.
 */
public final class EditorView extends View {
    public interface Listener {
        void onGeometryChanged();
        void onSelectionChanged(Model.WidgetDef selected);
    }

    private Model.CanvasDef canvasDef;
    private final Store store;
    private Listener listener;
    /** Width/height of the previewed screen (portrait < 1 < landscape). */
    private float aspect = 0.46f;
    public boolean gridSnap = true;
    /** True while the real overlay preview is drawn over this editor. */
    public boolean previewOverlayActive = false;
    public int gridSize = 25;

    private float zoom = 1f;
    private float panX = 0f, panY = 0f;
    private String selectedId = null;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector scaler;

    private static final int DRAG_NONE = 0, DRAG_MOVE = 1, DRAG_RESIZE = 2, DRAG_PAN = 3;
    private int dragMode = DRAG_NONE;
    private float lastX, lastY;
    private float downX, downY;
    private int origX, origY, origW, origH;
    private boolean scaling = false;

    public EditorView(Context ctx, Store store) {
        super(ctx);
        this.store = store;
        setBackgroundColor(0xFF263238);
        scaler = new ScaleGestureDetector(ctx,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScaleBegin(ScaleGestureDetector d) {
                        scaling = true;
                        dragMode = DRAG_NONE;
                        return true;
                    }

                    @Override
                    public boolean onScale(ScaleGestureDetector d) {
                        setZoom(zoom * d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                        return true;
                    }

                    @Override
                    public void onScaleEnd(ScaleGestureDetector d) {
                        scaling = false;
                    }
                });
    }

    public void setCanvasDef(Model.CanvasDef def, float aspect) {
        this.canvasDef = def;
        this.aspect = aspect;
        if (selectedId != null && find(selectedId) == null) selectedId = null;
        invalidate();
    }

    public void setAspect(float aspect) {
        this.aspect = aspect;
        resetView();
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public Model.WidgetDef selected() {
        return selectedId == null ? null : find(selectedId);
    }

    public void select(String id) {
        selectedId = id;
        invalidate();
        if (listener != null) listener.onSelectionChanged(selected());
    }

    private Model.WidgetDef find(String id) {
        if (canvasDef == null) return null;
        for (Model.WidgetDef w : canvasDef.widgets) if (w.id.equals(id)) return w;
        return null;
    }

    // ------------------------------------------------------------- geometry

    /** The on-screen rectangle of the whole canvas, after zoom and pan. */
    private RectF canvasRect() {
        float vw = getWidth(), vh = getHeight();
        float baseW, baseH;
        if (vw / vh > aspect) {
            baseH = vh * 0.94f;
            baseW = baseH * aspect;
        } else {
            baseW = vw * 0.94f;
            baseH = baseW / aspect;
        }
        float w = baseW * zoom, h = baseH * zoom;
        float left = (vw - w) / 2f + panX;
        float top = (vh - h) / 2f + panY;
        return new RectF(left, top, left + w, top + h);
    }

    private RectF widgetRect(Model.WidgetDef def, RectF c) {
        return new RectF(
                c.left + def.x / 1000f * c.width(),
                c.top + def.y / 1000f * c.height(),
                c.left + (def.x + def.w) / 1000f * c.width(),
                c.top + (def.y + def.h) / 1000f * c.height());
    }

    public float zoom() {
        return zoom;
    }

    public void setZoom(float z) {
        setZoom(z, getWidth() / 2f, getHeight() / 2f);
    }

    private void setZoom(float z, float focusX, float focusY) {
        float newZoom = Math.max(1f, Math.min(6f, z));
        if (newZoom == zoom) return;
        RectF before = canvasRect();
        float fx = (focusX - before.left) / before.width();
        float fy = (focusY - before.top) / before.height();
        zoom = newZoom;
        RectF after = canvasRect();
        panX += focusX - (after.left + fx * after.width());
        panY += focusY - (after.top + fy * after.height());
        if (zoom <= 1.01f) { panX = 0; panY = 0; }
        invalidate();
    }

    public void resetView() {
        zoom = 1f;
        panX = 0;
        panY = 0;
        invalidate();
    }

    public void nudgeSelected(int dx, int dy) {
        Model.WidgetDef w = selected();
        if (w == null) return;
        w.x += dx;
        w.y += dy;
        w.clampGeometry();
        changed();
    }

    public void resizeSelected(int dw, int dh) {
        Model.WidgetDef w = selected();
        if (w == null) return;
        w.w += dw;
        w.h += dh;
        w.clampGeometry();
        changed();
    }

    private void changed() {
        invalidate();
        if (listener != null) listener.onGeometryChanged();
    }

    // ---------------------------------------------------------------- draw

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (canvasDef == null) return;
        RectF c = canvasRect();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF102027);
        canvas.drawRect(c, paint);

        if (gridSnap && gridSize > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1f);
            paint.setColor(0x33FFFFFF);
            for (int gx = gridSize; gx < Model.GRID; gx += gridSize) {
                float x = c.left + gx / 1000f * c.width();
                canvas.drawLine(x, c.top, x, c.bottom, paint);
            }
            for (int gy = gridSize; gy < Model.GRID; gy += gridSize) {
                float y = c.top + gy / 1000f * c.height();
                canvas.drawLine(c.left, y, c.right, y, paint);
            }
        }

        WidgetView.State sample = WidgetView.State.sample();
        // While the real preview overlay is on top, fade the editor's own
        // rendering so the two do not fight.
        int layer = -1;
        if (previewOverlayActive) {
            layer = canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), 70);
        }
        for (Model.WidgetDef def : canvasDef.widgets) {
            drawWidget(canvas, def, widgetRect(def, c), sample,
                    c.width() / referenceScreenWidth());
        }
        if (layer >= 0) canvas.restoreToCount(layer);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(0xFF90A4AE);
        canvas.drawRect(c, paint);

        Model.WidgetDef sel = selected();
        if (sel != null) {
            RectF r = widgetRect(sel, c);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(0xFFFFCA28);
            canvas.drawRect(r, paint);
            float hs = dp(14);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRect(r.right - hs / 2, r.bottom - hs / 2,
                    r.right + hs / 2, r.bottom + hs / 2, paint);
        }
    }

    /**
     * Physical screen width (px) for the previewed orientation. Editor
     * text is sized as real sp * (editor canvas width / this), matching
     * the overlay/preview rendering instead of fitting by eye.
     */
    float referenceScreenWidth() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int shortSide = Math.min(dm.widthPixels, dm.heightPixels);
        int longSide = Math.max(dm.widthPixels, dm.heightPixels);
        return aspect > 1f ? longSide : shortSide;
    }

    /** Shared with the settings-list thumbnail. scale = drawn canvas
     *  width / physical screen width for that orientation. */
    void drawWidget(Canvas canvas, Model.WidgetDef def, RectF r,
                    WidgetView.State sample, float scale) {
        float radius = Math.min(r.width(), r.height()) * 0.12f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Model.withAlphaPercent(def.bgColor, Math.max(def.bgAlpha, 25)));
        canvas.drawRoundRect(r, radius, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        paint.setColor(def.fgColor);
        canvas.drawRoundRect(r, radius, radius, paint);

        if (Model.TYPE_IMAGE.equals(def.type)) {
            Bitmap bmp = store == null ? null : store.bitmap(def.imageFile);
            if (bmp != null) {
                RectF dst = fitRect(bmp, r, def.imageFit);
                canvas.save();
                canvas.clipRect(r);
                canvas.drawBitmap(bmp, null, dst, paint);
                canvas.restore();
                return;
            }
        }

        String label = sampleLabel(def, sample);
        if (label.length() == 0) return;
        float density = getResources().getDisplayMetrics().density;
        float textSize = def.textSizeSp * density * scale;
        paint.setTextSize(textSize);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        String[] fitLines = label.split("\n");
        float maxWidth = 0;
        for (String line : fitLines) {
            maxWidth = Math.max(maxWidth, paint.measureText(line));
        }
        Paint.FontMetrics fm = paint.getFontMetrics();
        float outline = def.outlineWidth / 10f * density * scale * 2f;
        float widthFraction = Model.TYPE_BATTERY.equals(def.type) && def.showIndicator
                ? 0.55f : 1f;
        float fit = Model.textFitScale(maxWidth, fm.descent - fm.ascent,
                fitLines.length,
                r.width() * widthFraction - 16f * density * scale - outline,
                r.height() - 8f * density * scale - outline);
        textSize = Math.max(4f, textSize * fit);
        paint.setTextSize(textSize);
        paint.setTextAlign(Paint.Align.CENTER);
        String[] lines = label.split("\n");
        float lineH = textSize * 1.15f;
        float startY = r.centerY() - lineH * (lines.length - 1) / 2f + textSize * 0.35f;
        if (def.outlineWidth > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(def.outlineWidth / 10f * density * scale * 2f);
            paint.setColor(def.outlineColor);
            for (int i = 0; i < lines.length; i++) {
                canvas.drawText(lines[i], r.centerX(), startY + i * lineH, paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(def.fgColor);
        for (int i = 0; i < lines.length; i++) {
            canvas.drawText(lines[i], r.centerX(), startY + i * lineH, paint);
        }
    }

    private RectF fitRect(Bitmap bmp, RectF r, String fit) {
        if (Model.FIT_STRETCH.equals(fit)) return new RectF(r);
        float scaleX = r.width() / bmp.getWidth();
        float scaleY = r.height() / bmp.getHeight();
        float scale = Model.FIT_CROP.equals(fit)
                ? Math.max(scaleX, scaleY) : Math.min(scaleX, scaleY);
        float w = bmp.getWidth() * scale, h = bmp.getHeight() * scale;
        return new RectF(r.centerX() - w / 2, r.centerY() - h / 2,
                r.centerX() + w / 2, r.centerY() + h / 2);
    }

    static String sampleLabel(Model.WidgetDef def, WidgetView.State s) {
        if (Model.TYPE_CLOCK.equals(def.type)) {
            StringBuilder sb = new StringBuilder();
            List<String> formats = def.clockFormats.isEmpty()
                    ? java.util.Collections.singletonList("HH:mm") : def.clockFormats;
            for (String f : formats) {
                if (f == null || f.length() == 0) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append(WidgetView.formatClock(f, s.now));
            }
            return sb.toString();
        }
        if (Model.TYPE_BATTERY.equals(def.type)) {
            return (def.showIndicator ? "▭ " : "") + s.batteryPct + "%"
                    + (def.showCharging && s.charging ? " 充電中" : "");
        }
        if (Model.TYPE_NETWORK.equals(def.type)) {
            return s.networkLabel + (def.showSsid ? " " + s.ssid : "");
        }
        if (Model.TYPE_NOTIFICATIONS.equals(def.type)) {
            return "🔔 ● ● ●";
        }
        if (Model.TYPE_IMAGE.equals(def.type)) {
            return "画像";
        }
        return def.typeLabel();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------- touch

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        scaler.onTouchEvent(e);
        if (canvasDef == null) return true;
        RectF c = canvasRect();
        float x = e.getX(), y = e.getY();

        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                lastX = x;
                lastY = y;
                downX = x;
                downY = y;
                Model.WidgetDef cur = selected();
                if (cur != null) { origX = cur.x; origY = cur.y; origW = cur.w; origH = cur.h; }
                dragMode = DRAG_NONE;
                Model.WidgetDef sel = selected();
                if (sel != null) {
                    RectF r = widgetRect(sel, c);
                    float hs = dp(24);
                    if (Math.abs(x - r.right) < hs && Math.abs(y - r.bottom) < hs) {
                        dragMode = DRAG_RESIZE;
                        return true;
                    }
                }
                // Topmost widget wins.
                for (int i = canvasDef.widgets.size() - 1; i >= 0; i--) {
                    Model.WidgetDef def = canvasDef.widgets.get(i);
                    if (widgetRect(def, c).contains(x, y)) {
                        select(def.id);
                        origX = def.x; origY = def.y; origW = def.w; origH = def.h;
                        dragMode = DRAG_MOVE;
                        return true;
                    }
                }
                dragMode = DRAG_PAN;
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (scaling || e.getPointerCount() > 1) return true;
                float dx = x - lastX, dy = y - lastY;
                lastX = x;
                lastY = y;
                Model.WidgetDef sel = selected();
                if (dragMode == DRAG_MOVE && sel != null) {
                    // From the drag origin, so grid snapping does not eat
                    // small movements one event at a time.
                    sel.x = origX + Math.round((x - downX) / c.width() * Model.GRID);
                    sel.y = origY + Math.round((y - downY) / c.height() * Model.GRID);
                    if (gridSnap) {
                        sel.x = Model.snap(sel.x, gridSize, true);
                        sel.y = Model.snap(sel.y, gridSize, true);
                    }
                    sel.clampGeometry();
                    changed();
                } else if (dragMode == DRAG_RESIZE && sel != null) {
                    sel.w = origW + Math.round((x - downX) / c.width() * Model.GRID);
                    sel.h = origH + Math.round((y - downY) / c.height() * Model.GRID);
                    if (gridSnap) {
                        sel.w = Model.snap(sel.w, gridSize, true);
                        sel.h = Model.snap(sel.h, gridSize, true);
                    }
                    sel.clampGeometry();
                    changed();
                } else if (dragMode == DRAG_PAN && zoom > 1f) {
                    panX += dx;
                    panY += dy;
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragMode = DRAG_NONE;
                return true;
            default:
                return true;
        }
    }
}
