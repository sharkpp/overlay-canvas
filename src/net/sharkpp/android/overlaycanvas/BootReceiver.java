package net.sharkpp.android.overlaycanvas;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restart the overlay after reboot / app update if it was left on. */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Model.Config config = new Store(context).load();
        if (config.setupDone && config.overlayEnabled && Perms.canOverlay(context)) {
            OverlayService.start(context);
        }
    }
}
