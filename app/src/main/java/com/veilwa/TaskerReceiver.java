package com.veilwa;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Bundle;

public final class TaskerReceiver extends BroadcastReceiver {
    public static final String EXTRA_TOKEN = "token";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !AppPreferences.isAutomationTokenValid(
                context, intent.getStringExtra(EXTRA_TOKEN))) {
            setResultCode(Activity.RESULT_CANCELED);
            setResultData("Invalid VeilWA automation token");
            return;
        }

        String action = intent.getAction();
        if ("com.veilwa.action.FREEZE".equals(action)) {
            if (VpnService.prepare(context) != null) {
                setResultCode(Activity.RESULT_CANCELED);
                setResultData("Open VeilWA once to approve its VPN before Tasker can freeze");
                return;
            }
            startVpn(context, VpnFreezeService.ACTION_FREEZE);
            setResultCode(Activity.RESULT_OK);
            setResultData("Freeze requested");
        } else if ("com.veilwa.action.UNFREEZE".equals(action)) {
            context.stopService(new Intent(context, VpnFreezeService.class));
            setResultCode(Activity.RESULT_OK);
            setResultData("Unfreeze requested");
        } else if ("com.veilwa.action.STATUS".equals(action)) {
            Bundle result = new Bundle();
            result.putBoolean("whatsappInstalled", PackageUtils.isInstalled(context, PackageUtils.WHATSAPP));
            result.putBoolean("businessInstalled", PackageUtils.isInstalled(context, PackageUtils.WHATSAPP_BUSINESS));
            result.putBoolean("vpnApproved", VpnService.prepare(context) == null);
            result.putInt("vaultCount", new NotificationVaultDb(context).count());
            setResultExtras(result);
            setResultCode(Activity.RESULT_OK);
            setResultData("VeilWA status");
        }
    }

    private static void startVpn(Context context, String action) {
        Intent service = new Intent(context, VpnFreezeService.class).setAction(action);
        if (VpnFreezeService.ACTION_FREEZE.equals(action)) {
            context.startForegroundService(service);
        } else {
            context.startService(service);
        }
    }
}
