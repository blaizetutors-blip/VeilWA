package com.veilwa;

import android.content.Context;
import android.content.pm.PackageManager;

public final class PackageUtils {
    public static final String WHATSAPP = "com.whatsapp";
    public static final String WHATSAPP_BUSINESS = "com.whatsapp.w4b";

    private PackageUtils() {}

    public static boolean isWhatsAppPackage(String packageName) {
        return WHATSAPP.equals(packageName) || WHATSAPP_BUSINESS.equals(packageName);
    }

    public static boolean isInstalled(Context context, String packageName) {
        try {
            // The legacy overload remains supported and keeps VeilWA compatible with API 26.
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }
}
