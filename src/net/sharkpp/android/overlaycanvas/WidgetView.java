package net.sharkpp.android.overlaycanvas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Renders one widget definition; {@link #update(State)} refreshes its data. */
public final class WidgetView extends FrameLayout {

    /** Live data snapshot shared by all widgets, rebuilt each tick. */
    public static final class State {
        public long now = System.currentTimeMillis();
        public int batteryPct = -1;
        public boolean charging = false;
        public String networkLabel = "オフライン";
        public String ssid = "";
        public boolean notificationAccess = false;
        public boolean preview = false;
        public List<NotificationListener.NotifInfo> notifications =
                new ArrayList<NotificationListener.NotifInfo>();

        /** Sample data for the editor preview. */
        public static State sample() {
            State s = new State();
            s.batteryPct = 82;
            s.charging = true;
            s.networkLabel = "Wi-Fi";
            s.ssid = "HomeWiFi";
            s.notificationAccess = true;
            s.preview = true;
            return s;
        }
    }

    private final Model.WidgetDef def;
    private final Store store;
    private TextView text;              // clock / network
    private TextView batteryText;
    private BatteryIndicator batteryIndicator;
    private LinearLayout notifRow;
    private TextView notifCount;
    private String lastNotifSignature = null;
    private State lastState = null;

    public WidgetView(Context ctx, Model.WidgetDef def, Store store) {
        super(ctx);
        this.def = def;
        this.store = store;
        setAlpha(def.alpha / 100f);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Model.withAlphaPercent(def.bgColor, def.bgAlpha));
        bg.setCornerRadius(dp(def.cornerDp));
        setBackground(bg);
        int pad = dp(8);
        setPadding(pad, dp(4), pad, dp(4));
        setClipChildren(false);
        setClipToPadding(false);

        if (Model.TYPE_IMAGE.equals(def.type)) {
            ImageView iv = new ImageView(ctx);
            Bitmap bmp = store == null ? null : store.bitmap(def.imageFile);
            if (bmp != null) {
                iv.setImageBitmap(bmp);
            }
            if (Model.FIT_CROP.equals(def.imageFit)) {
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            } else if (Model.FIT_STRETCH.equals(def.imageFit)) {
                iv.setScaleType(ImageView.ScaleType.FIT_XY);
            } else {
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            }
            addView(iv, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            if (bmp == null) {
                TextView hint = makeText("画像未設定");
                addView(hint, centered());
            }
        } else if (Model.TYPE_BATTERY.equals(def.type)) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            if (def.showIndicator) {
                batteryIndicator = new BatteryIndicator(ctx, def.fgColor);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        dp(Math.max(28, def.textSizeSp * 2)), dp(Math.max(14, def.textSizeSp)));
                lp.rightMargin = dp(6);
                row.addView(batteryIndicator, lp);
            }
            batteryText = makeText("");
            row.addView(batteryText);
            addView(row, centered());
        } else if (Model.TYPE_NOTIFICATIONS.equals(def.type)) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            notifRow = new LinearLayout(ctx);
            notifRow.setOrientation(LinearLayout.HORIZONTAL);
            notifRow.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(notifRow);
            notifCount = makeText("");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(6);
            row.addView(notifCount, lp);
            addView(row, centered());
        } else {
            // clock / network: possibly multi-line text
            text = makeText("");
            text.setGravity(Gravity.CENTER);
            addView(text, centered());
        }
    }

    private LayoutParams centered() {
        LayoutParams lp = new LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        return lp;
    }

    private TextView makeText(String s) {
        OutlinedTextView tv = new OutlinedTextView(getContext(), def);
        tv.setText(s);
        tv.setTextColor(def.fgColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, def.textSizeSp);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setIncludeFontPadding(false);
        if (def.outlineWidth <= 0) {
            // Soft shadow keeps text readable over bright apps.
            tv.setShadowLayer(dp(2), 0, dp(1), 0x66000000);
        }
        return tv;
    }

    /** Text drawn twice: outline stroke first, then the fill on top. */
    static final class OutlinedTextView extends TextView {
        private final Model.WidgetDef def;

        OutlinedTextView(Context ctx, Model.WidgetDef def) {
            super(ctx);
            this.def = def;
            int pad = outlinePx();
            setPadding(pad, pad, pad, pad);
        }

        private int outlinePx() {
            float density = getResources().getDisplayMetrics().density;
            return Math.round(def.outlineWidth / 10f * density);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int width = outlinePx();
            if (width <= 0) {
                super.onDraw(canvas);
                return;
            }
            int fill = getCurrentTextColor();
            Paint paint = getPaint();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width * 2f);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setTextColor(def.outlineColor);
            super.onDraw(canvas);
            paint.setStyle(Paint.Style.FILL);
            setTextColor(fill);
            super.onDraw(canvas);
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (batteryIndicator != null && h > 0) {
            int ih = Math.min(dp(Math.max(14, def.textSizeSp)),
                    Math.max(dp(10), (h - dp(8)) * 3 / 4));
            LinearLayout.LayoutParams lp =
                    (LinearLayout.LayoutParams) batteryIndicator.getLayoutParams();
            if (lp.height != ih) {
                lp.height = ih;
                lp.width = ih * 2;
                batteryIndicator.setLayoutParams(lp);
            }
        }
        if (lastState != null && (w != oldw || h != oldh)) {
            lastNotifSignature = null; // icon size depends on height
            update(lastState);
        }
    }

    private int boxWidth() {
        if (getWidth() > 0) return getWidth();
        android.view.ViewGroup.LayoutParams lp = getLayoutParams();
        return lp != null && lp.width > 0 ? lp.width : 0;
    }

    private int boxHeight() {
        if (getHeight() > 0) return getHeight();
        android.view.ViewGroup.LayoutParams lp = getLayoutParams();
        return lp != null && lp.height > 0 ? lp.height : 0;
    }

    /**
     * Shrink text (never grow past the configured size) so it fits the
     * widget box. The editor applies the same rule at editor scale, so
     * what you arrange is what the preview / overlay shows.
     */
    private void fitText(TextView tv, String content, float baseSp,
                         float widthFraction) {
        int bw = boxWidth(), bh = boxHeight();
        if (bw <= 0 || bh <= 0 || content.length() == 0) return;
        float density = getResources().getDisplayMetrics().density;
        float basePx = baseSp * density;
        Paint paint = new Paint(tv.getPaint());
        paint.setTextSize(basePx);
        String[] lines = content.split("\n");
        float maxWidth = 0;
        for (String line : lines) {
            maxWidth = Math.max(maxWidth, paint.measureText(line));
        }
        Paint.FontMetrics fm = paint.getFontMetrics();
        float lineHeight = fm.descent - fm.ascent;
        float outline = def.outlineWidth / 10f * density * 2f;
        float availW = bw * widthFraction - getPaddingLeft() - getPaddingRight()
                - tv.getPaddingLeft() - tv.getPaddingRight() - outline;
        float availH = bh - getPaddingTop() - getPaddingBottom()
                - tv.getPaddingTop() - tv.getPaddingBottom() - outline;
        float scale = Model.textFitScale(maxWidth, lineHeight, lines.length,
                availW, availH);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, basePx * scale);
    }

    public void update(State s) {
        lastState = s;
        if (Model.TYPE_CLOCK.equals(def.type) && text != null) {
            StringBuilder sb = new StringBuilder();
            List<String> formats = def.clockFormats.isEmpty()
                    ? java.util.Collections.singletonList("HH:mm") : def.clockFormats;
            for (String pattern : formats) {
                if (pattern == null || pattern.length() == 0) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append(formatClock(pattern, s.now));
            }
            text.setText(sb.toString());
            fitText(text, sb.toString(), def.textSizeSp, 1f);
        } else if (Model.TYPE_NETWORK.equals(def.type) && text != null) {
            StringBuilder sb = new StringBuilder();
            if (def.showLabel) sb.append(s.networkLabel);
            if (def.showSsid && s.ssid != null && s.ssid.length() > 0) {
                if (sb.length() > 0) sb.append("  ");
                sb.append(s.ssid);
            }
            if (sb.length() == 0) sb.append(s.networkLabel);
            text.setText(sb.toString());
            fitText(text, sb.toString(), def.textSizeSp, 1f);
        } else if (Model.TYPE_BATTERY.equals(def.type)) {
            if (batteryIndicator != null) {
                batteryIndicator.setLevel(s.batteryPct, s.charging);
            }
            if (batteryText != null) {
                StringBuilder sb = new StringBuilder();
                if (def.showPercent) {
                    sb.append(s.batteryPct >= 0 ? s.batteryPct + "%" : "--%");
                }
                if (def.showCharging && s.charging) {
                    if (sb.length() > 0) sb.append(' ');
                    sb.append("充電中");
                }
                batteryText.setText(sb.toString());
                fitText(batteryText, sb.toString(), def.textSizeSp,
                        def.showIndicator ? 0.55f : 1f);
            }
        } else if (Model.TYPE_NOTIFICATIONS.equals(def.type) && notifRow != null) {
            updateNotifications(s);
        }
    }

    private void updateNotifications(State s) {
        boolean hide = s.notificationAccess && s.notifications.isEmpty()
                && !def.showWhenEmpty && !s.preview;
        setVisibility(hide ? View.INVISIBLE : View.VISIBLE);
        StringBuilder sig = new StringBuilder();
        sig.append(s.notificationAccess ? '1' : '0');
        int shown = Math.min(def.maxIcons, s.notifications.size());
        for (int i = 0; i < shown; i++) {
            sig.append('|').append(s.notifications.get(i).pkg)
                    .append(':').append(s.notifications.get(i).postTime);
        }
        sig.append('#').append(s.notifications.size()).append(s.preview ? 'p' : '-');
        if (sig.toString().equals(lastNotifSignature)) return;
        lastNotifSignature = sig.toString();

        notifRow.removeAllViews();
        if (!s.notificationAccess) {
            TextView tv = makeText("通知アクセス未許可");
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(10, def.textSizeSp * 2 / 3));
            notifRow.addView(tv);
            notifCount.setText("");
            return;
        }
        if (s.notifications.isEmpty()) {
            if (s.preview) {
                TextView tv = makeText("🔔 ● ● ●");
                notifRow.addView(tv);
            } else if (def.showWhenEmpty) {
                TextView tv = makeText("通知なし");
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, Math.max(10, def.textSizeSp * 2 / 3));
                notifRow.addView(tv);
            }
            notifCount.setText("");
            return;
        }
        int iconSize = dp(Math.max(16, def.textSizeSp));
        if (boxHeight() > 0) {
            iconSize = Math.min(iconSize, Math.max(dp(12), boxHeight() - dp(10)));
        }
        for (int i = 0; i < shown; i++) {
            ImageView iv = new ImageView(getContext());
            Drawable d = s.notifications.get(i).icon.loadDrawable(getContext());
            if (d != null) {
                d = d.mutate();
                // Small icons are alpha masks; tint them with the widget colour.
                d.setColorFilter(def.fgColor, PorterDuff.Mode.SRC_IN);
                iv.setImageDrawable(d);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(iconSize, iconSize);
            if (i > 0) lp.leftMargin = dp(4);
            notifRow.addView(iv, lp);
        }
        notifCount.setText(def.showCount && s.notifications.size() > shown
                ? "+" + (s.notifications.size() - shown) : "");
    }

    public static String formatClock(String pattern, long now) {
        try {
            return new SimpleDateFormat(pattern, Locale.JAPAN).format(new Date(now));
        } catch (IllegalArgumentException e) {
            return pattern;
        }
    }

    /** Battery outline + level fill; red when low, bolt space when charging. */
    static final class BatteryIndicator extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int color;
        private int pct = -1;
        private boolean charging = false;

        BatteryIndicator(Context ctx, int color) {
            super(ctx);
            this.color = color;
        }

        void setLevel(int pct, boolean charging) {
            if (this.pct != pct || this.charging != charging) {
                this.pct = pct;
                this.charging = charging;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float tipW = Math.max(2f, w * 0.06f);
            float bodyW = w - tipW - 1f;
            float stroke = Math.max(1.5f, h * 0.08f);
            float r = h * 0.22f;

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(color);
            RectF body = new RectF(stroke / 2, stroke / 2, bodyW, h - stroke / 2);
            canvas.drawRoundRect(body, r, r, paint);

            paint.setStyle(Paint.Style.FILL);
            canvas.drawRect(bodyW + 1f, h * 0.32f, w - 0.5f, h * 0.68f, paint);

            if (pct >= 0) {
                float inset = stroke + 1.5f;
                float innerW = bodyW - inset * 2;
                float fillW = innerW * Math.min(100, pct) / 100f;
                paint.setColor(pct <= 20 && !charging ? 0xFFFF5252 : color);
                if (fillW > 0) {
                    canvas.drawRoundRect(
                            new RectF(inset, inset, inset + fillW, h - inset),
                            r * 0.6f, r * 0.6f, paint);
                }
            }
        }
    }
}
