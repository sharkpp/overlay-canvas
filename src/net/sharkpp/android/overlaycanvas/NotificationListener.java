package net.sharkpp.android.overlaycanvas;

import android.graphics.drawable.Icon;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Feeds the notification-icons widget. The overlay service polls
 * {@link #snapshot(String)} once a second; no IPC of our own needed.
 */
public final class NotificationListener extends NotificationListenerService {
    private static volatile NotificationListener instance;

    public static final class NotifInfo {
        public String pkg;
        public Icon icon;
        public long postTime;
    }

    @Override
    public void onListenerConnected() {
        instance = this;
    }

    @Override
    public void onListenerDisconnected() {
        if (instance == this) instance = null;
    }

    /** Active notifications, newest first, group summaries and our own removed. */
    public static List<NotifInfo> snapshot(String ownPkg) {
        List<NotifInfo> out = new ArrayList<NotifInfo>();
        NotificationListener l = instance;
        if (l == null) return out;
        try {
            StatusBarNotification[] active = l.getActiveNotifications();
            if (active == null) return out;
            for (StatusBarNotification sbn : active) {
                if (sbn.getPackageName().equals(ownPkg)) continue;
                if ((sbn.getNotification().flags
                        & android.app.Notification.FLAG_GROUP_SUMMARY) != 0) continue;
                NotifInfo info = new NotifInfo();
                info.pkg = sbn.getPackageName();
                info.icon = sbn.getNotification().getSmallIcon();
                info.postTime = sbn.getPostTime();
                if (info.icon != null) out.add(info);
            }
        } catch (Exception e) {
            return out;
        }
        Collections.sort(out, new Comparator<NotifInfo>() {
            @Override
            public int compare(NotifInfo a, NotifInfo b) {
                return Long.compare(b.postTime, a.postTime);
            }
        });
        return out;
    }
}
