package com.veilwa;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;

public final class VeilApp extends Application {
    public static final String CHANNEL_VPN = "veilwa_vpn";
    public static final String CHANNEL_PRIVATE = "veilwa_private";

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager manager = getSystemService(NotificationManager.class);
        NotificationChannel vpn = new NotificationChannel(
                CHANNEL_VPN,
                getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW);
        vpn.setDescription("Persistent status while WhatsApp-only freeze is active");
        vpn.setShowBadge(false);

        NotificationChannel privacy = new NotificationChannel(
                CHANNEL_PRIVATE,
                getString(R.string.privacy_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        privacy.setDescription("Sanitized copies of protected WhatsApp notifications");
        privacy.setLockscreenVisibility(android.app.Notification.VISIBILITY_PRIVATE);
        manager.createNotificationChannel(vpn);
        manager.createNotificationChannel(privacy);
        AppPreferences.ensureAutomationToken(this);
    }
}
