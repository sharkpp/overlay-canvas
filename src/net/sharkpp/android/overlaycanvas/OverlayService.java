package net.sharkpp.android.overlaycanvas;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Foreground service that keeps the matching canvases on screen.
 * One full-screen, touch-through overlay window holds every widget of
 * every currently matching canvas (list order = stacking order).
 */
public final class OverlayService extends Service {
    public static final String ACTION_START = "net.sharkpp.android.overlaycanvas.START";
    public static final String ACTION_STOP = "net.sharkpp.android.overlaycanvas.STOP";
    public static final String ACTION_REFRESH = "net.sharkpp.android.overlaycanvas.REFRESH";

    public static volatile boolean running = false;

    private static final int NOTIF_ID = 1;
    private static final String CHANNEL = "overlay";

    private Store store;
    private Model.Config config;
    private long loadedVersion = -1;
    private WindowManager wm;
    private FrameLayout root;
    private final List<WidgetView> widgetViews = new ArrayList<WidgetView>();
    private String shownSignature = "";
    private String lastFgPkg = null;
    private long lastFgQuery = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    public static void start(Context ctx) {
        Intent i = new Intent(ctx, OverlayService.class);
        i.setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
        else ctx.startService(i);
    }

    public static void stop(Context ctx) {
        Intent i = new Intent(ctx, OverlayService.class);
        i.setAction(ACTION_STOP);
        ctx.startService(i);
    }

    public static void refresh(Context ctx) {
        if (!running) return;
        Intent i = new Intent(ctx, OverlayService.class);
        i.setAction(ACTION_REFRESH);
        ctx.startService(i);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        store = new Store(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        createChannel();
        startForeground(NOTIF_ID, buildNotification());
        running = true;
        handler.post(tick);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            Model.Config c = store.load();
            c.overlayEnabled = false;
            store.save(c);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_REFRESH.equals(action)) {
            loadedVersion = -1; // force config reload on next tick
            refresh();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        removeWindow();
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // ------------------------------------------------------------ main loop

    private void refresh() {
        if (!Perms.canOverlay(this)) {
            removeWindow();
            return;
        }
        long v = store.version();
        if (config == null || v != loadedVersion) {
            config = store.load();
            loadedVersion = v;
            shownSignature = ""; // rebuild with new definitions
        }
        if (!config.overlayEnabled) {
            stopSelf();
            return;
        }

        Point size = screenSize();
        boolean landscape = size.x > size.y;
        String fg = foregroundPackage();

        List<Model.CanvasDef> matched = new ArrayList<Model.CanvasDef>();
        StringBuilder sig = new StringBuilder();
        sig.append(size.x).append('x').append(size.y).append('|').append(loadedVersion);
        for (Model.CanvasDef c : config.canvases) {
            if (c.matches(landscape, fg, getPackageName())) {
                matched.add(c);
                sig.append('|').append(c.id);
            }
        }

        if (!sig.toString().equals(shownSignature)) {
            shownSignature = sig.toString();
            rebuildWindow(matched, size);
        }
        WidgetView.State state = buildState();
        for (WidgetView wv : widgetViews) wv.update(state);
    }

    private void rebuildWindow(List<Model.CanvasDef> matched, Point size) {
        removeWindow();
        widgetViews.clear();
        boolean anyWidgets = false;
        for (Model.CanvasDef c : matched) if (!c.widgets.isEmpty()) anyWidgets = true;
        if (!anyWidgets) return;

        root = new FrameLayout(this);
        for (Model.CanvasDef canvas : matched) {
            for (Model.WidgetDef def : canvas.widgets) {
                WidgetView wv = new WidgetView(this, def, store);
                int w = Math.max(1, def.w * size.x / Model.GRID);
                int h = Math.max(1, def.h * size.y / Model.GRID);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
                lp.leftMargin = def.x * size.x / Model.GRID;
                lp.topMargin = def.y * size.y / Model.GRID;
                root.addView(wv, lp);
                widgetViews.add(wv);
            }
        }

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        try {
            wm.addView(root, params);
        } catch (Exception e) {
            root = null;
            widgetViews.clear();
            shownSignature = ""; // retry next tick
        }
    }

    private void removeWindow() {
        if (root != null) {
            try {
                wm.removeView(root);
            } catch (Exception ignored) {
            }
            root = null;
        }
        widgetViews.clear();
    }

    private Point screenSize() {
        Point p = new Point();
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Rect r = wm.getCurrentWindowMetrics().getBounds();
            p.set(r.width(), r.height());
        } else {
            wm.getDefaultDisplay().getRealSize(p);
        }
        return p;
    }

    /**
     * Foreground package from usage events. Returns null without usage
     * access (then only all-app canvases match).
     */
    private String foregroundPackage() {
        if (!Perms.hasUsageAccess(this)) return null;
        UsageStatsManager usm =
                (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
        if (usm == null) return lastFgPkg;
        long now = System.currentTimeMillis();
        long from = lastFgQuery == 0 ? now - 10 * 60 * 1000 : lastFgQuery - 2000;
        try {
            UsageEvents events = usm.queryEvents(from, now);
            UsageEvents.Event e = new UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(e);
                if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND
                        || e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                    lastFgPkg = e.getPackageName();
                }
            }
        } catch (Exception ignored) {
        }
        lastFgQuery = now;
        return lastFgPkg;
    }

    // ---------------------------------------------------------------- state

    private WidgetView.State buildState() {
        WidgetView.State s = new WidgetView.State();

        Intent battery = registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) {
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) s.batteryPct = level * 100 / scale;
            int status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            s.charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
        }

        ConnectivityManager cm =
                (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (cm != null) {
            Network net = cm.getActiveNetwork();
            NetworkCapabilities caps = net == null ? null : cm.getNetworkCapabilities(net);
            if (caps == null) {
                s.networkLabel = "オフライン";
            } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                s.networkLabel = "Wi-Fi";
                s.ssid = wifiSsid();
            } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                s.networkLabel = "モバイル";
            } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                s.networkLabel = "有線";
            } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                s.networkLabel = "VPN";
            } else {
                s.networkLabel = "接続中";
            }
            if (caps != null && !caps.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                // Connected to a network without internet (e.g. captive portal).
                if (!"オフライン".equals(s.networkLabel)) {
                    s.networkLabel = s.networkLabel + " (ネットなし)";
                }
            }
        }

        s.notificationAccess = Perms.hasNotificationListener(this);
        if (s.notificationAccess) {
            s.notifications = NotificationListener.snapshot(getPackageName());
        }
        return s;
    }

    private String wifiSsid() {
        try {
            WifiManager wifi = (WifiManager) getApplicationContext()
                    .getSystemService(WIFI_SERVICE);
            if (wifi == null) return "";
            WifiInfo info = wifi.getConnectionInfo();
            if (info == null || info.getSSID() == null) return "";
            String ssid = info.getSSID();
            if (ssid.startsWith("\"") && ssid.endsWith("\"") && ssid.length() > 1) {
                ssid = ssid.substring(1, ssid.length() - 1);
            }
            // Without location permission Android reports this placeholder.
            if ("<unknown ssid>".equals(ssid)) return "";
            return ssid;
        } catch (Exception e) {
            return "";
        }
    }

    // ----------------------------------------------------------- notification

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(
                CHANNEL, "オーバーレイ表示", NotificationManager.IMPORTANCE_MIN);
        nm.createNotificationChannel(ch);
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, OverlayService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        return b.setContentTitle("かさねキャンバス")
                .setContentText("オーバーレイを表示中")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentIntent(openPi)
                .addAction(new Notification.Action.Builder(
                        null, "停止", stopPi).build())
                .setOngoing(true)
                .build();
    }
}
