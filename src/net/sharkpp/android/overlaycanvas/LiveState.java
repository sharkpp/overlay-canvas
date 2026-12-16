package net.sharkpp.android.overlaycanvas;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;

/** Builds the live data snapshot shared by the overlay and previews. */
public final class LiveState {
    private LiveState() {}

    public static WidgetView.State build(Context ctx) {
        WidgetView.State s = new WidgetView.State();

        Intent battery = ctx.registerReceiver(null,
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
                (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            Network net = cm.getActiveNetwork();
            NetworkCapabilities caps = net == null ? null : cm.getNetworkCapabilities(net);
            if (caps == null) {
                s.networkLabel = "オフライン";
            } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                s.networkLabel = "Wi-Fi";
                s.ssid = wifiSsid(ctx);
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
                if (!"オフライン".equals(s.networkLabel)) {
                    s.networkLabel = s.networkLabel + " (ネットなし)";
                }
            }
        }

        s.notificationAccess = Perms.hasNotificationListener(ctx);
        if (s.notificationAccess) {
            s.notifications = NotificationListener.snapshot(ctx.getPackageName());
        }
        return s;
    }

    private static String wifiSsid(Context ctx) {
        try {
            WifiManager wifi = (WifiManager) ctx.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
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
}
