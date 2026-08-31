package com.veilwa;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;

import java.io.IOException;

public final class VpnFreezeService extends VpnService {
    public static final String ACTION_FREEZE = "com.veilwa.internal.FREEZE";
    public static final String ACTION_UNFREEZE = "com.veilwa.internal.UNFREEZE";
    private static final int NOTIFICATION_ID = 0x564E;
    private ParcelFileDescriptor tunnel;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_FREEZE : intent.getAction();
        if (ACTION_UNFREEZE.equals(action)) {
            stopFreeze();
            return START_NOT_STICKY;
        }

        startForeground(NOTIFICATION_ID, buildNotification());
        if (tunnel == null) establishDropTunnel();
        return START_STICKY;
    }

    private void establishDropTunnel() {
        Builder builder = new Builder()
                .setSession("VeilWA WhatsApp freeze")
                .setMtu(1500)
                .addAddress("10.254.254.1", 32)
                .addRoute("0.0.0.0", 0)
                .addAddress("fd00:5645:494c::1", 128)
                .addRoute("::", 0);

        boolean hasAllowedApp = false;
        hasAllowedApp |= addAllowedIfInstalled(builder, PackageUtils.WHATSAPP);
        if (AppPreferences.freezeBusiness(this)) {
            hasAllowedApp |= addAllowedIfInstalled(builder, PackageUtils.WHATSAPP_BUSINESS);
        }
        if (!hasAllowedApp) {
            stopFreeze();
            return;
        }
        tunnel = builder.establish();
        if (tunnel == null) {
            stopFreeze();
        } else {
            AppPreferences.setVpnActive(this, true);
        }
    }

    private boolean addAllowedIfInstalled(Builder builder, String packageName) {
        try {
            builder.addAllowedApplication(packageName);
            return true;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(
                this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, VeilApp.CHANNEL_VPN)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(getString(R.string.vpn_notification_title))
                .setContentText(getString(R.string.vpn_notification_text))
                .setContentIntent(pending)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_SERVICE)
                .build();
    }

    private void stopFreeze() {
        AppPreferences.setVpnActive(this, false);
        if (tunnel != null) {
            try {
                tunnel.close();
            } catch (IOException ignored) {
            }
            tunnel = null;
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onRevoke() {
        stopFreeze();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        AppPreferences.setVpnActive(this, false);
        if (tunnel != null) {
            try {
                tunnel.close();
            } catch (IOException ignored) {
            }
            tunnel = null;
        }
        super.onDestroy();
    }
}
