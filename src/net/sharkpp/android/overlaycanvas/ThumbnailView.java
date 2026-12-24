package net.sharkpp.android.overlaycanvas;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Miniature of a canvas for the settings list. Fixed dark surface
 *  in both appearances, like the placement editor canvas. */
public final class ThumbnailView extends View {
    private final Model.CanvasDef def;
    private final EditorView painter;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ThumbnailView(Context ctx, Model.CanvasDef def, Store store) {
        super(ctx);
        this.def = def;
        this.painter = new EditorView(ctx, store);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        RectF c = new RectF(1, 1, getWidth() - 1, getHeight() - 1);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF102027);
        canvas.drawRoundRect(c, 10f, 10f, paint);
        WidgetView.State sample = WidgetView.State.sample();
        for (Model.WidgetDef w : def.widgets) {
            RectF r = new RectF(
                    c.left + w.x / 1000f * c.width(),
                    c.top + w.y / 1000f * c.height(),
                    c.left + (w.x + w.w) / 1000f * c.width(),
                    c.top + (w.y + w.h) / 1000f * c.height());
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int ref = Model.ORIENT_LANDSCAPE.equals(def.orientation)
                    ? Math.max(dm.widthPixels, dm.heightPixels)
                    : Math.min(dm.widthPixels, dm.heightPixels);
            painter.drawWidget(canvas, w, r, sample, c.width() / ref);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(0xFF90A4AE);
        canvas.drawRoundRect(c, 10f, 10f, paint);
    }
}
