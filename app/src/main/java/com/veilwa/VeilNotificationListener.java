package com.veilwa;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class VeilNotificationListener extends NotificationListenerService {
    private final ExecutorService databaseExecutor = Executors.newSingleThreadExecutor();

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !PackageUtils.isWhatsAppPackage(sbn.getPackageName())) return;
        Notification notification = sbn.getNotification();
        if (notification == null) return;

        Bundle extras = notification.extras;
        String sender = charSequence(extras.getCharSequence(Notification.EXTRA_TITLE));
        String body = charSequence(extras.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if (body.trim().isEmpty()) body = charSequence(extras.getCharSequence(Notification.EXTRA_TEXT));

        List<AppPreferences.PrivacyRule> rules = AppPreferences.getRules(this);
        PrivacyRuleEngine.Decision decision = PrivacyRuleEngine.decide(sender, rules);
        boolean retain = AppPreferences.vaultEnabled(this) && decision.retainInVault();
        if (retain) {
            String retainedBody = body;
            databaseExecutor.execute(() -> new NotificationVaultDb(this).insert(
                    sbn.getPostTime(), sbn.getPackageName(), sender, retainedBody, sbn.getKey()));
        }

        switch (decision.action()) {
            case SILENCE -> cancelNotification(sbn.getKey());
            case REDACT -> {
                cancelNotification(sbn.getKey());
                postSanitizedCopy(sbn, notification, sender);
            }
            case PASS_THROUGH, ARCHIVE_ONLY -> {
                // Original notification remains untouched.
            }
        }
    }

    private void postSanitizedCopy(StatusBarNotification sbn, Notification original, String sender) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(sbn.getPackageName());
        PendingIntent contentIntent = launch == null ? null : PendingIntent.getActivity(
                this,
                sbn.getId(),
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = new Notification.Builder(this, VeilApp.CHANNEL_PRIVATE)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(sender.trim().isEmpty() ? "Protected WhatsApp message" : sender)
                .setContentText("Message preview hidden by VeilWA")
                .setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setWhen(sbn.getPostTime())
                .setShowWhen(true);
        if (contentIntent != null) builder.setContentIntent(contentIntent);
        getSystemService(NotificationManager.class).notify(stableId(sbn.getKey()), builder.build());
    }

    private static int stableId(String key) {
        return 0x56000000 | (key == null ? 1 : (key.hashCode() & 0x00FFFFFF));
    }

    private static String charSequence(CharSequence value) {
        return value == null ? "" : value.toString();
    }

    @Override
    public void onDestroy() {
        databaseExecutor.shutdown();
        super.onDestroy();
    }
}
