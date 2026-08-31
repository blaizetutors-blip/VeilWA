package com.veilwa;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class AppPreferences {
    private static final String NAME = "veilwa_settings";
    private static final String KEY_RULES = "privacy_rules";
    private static final String KEY_TOKEN = "automation_token";
    private static final String KEY_FREEZE_BUSINESS = "freeze_business";
    private static final String KEY_VAULT_ENABLED = "vault_enabled";
    private static final String KEY_VPN_ACTIVE = "vpn_active";

    private AppPreferences() {}

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String ensureAutomationToken(Context context) {
        SharedPreferences preferences = prefs(context);
        String token = preferences.getString(KEY_TOKEN, "");
        if (token == null || token.trim().isEmpty()) {
            token = UUID.randomUUID().toString();
            preferences.edit().putString(KEY_TOKEN, token).apply();
        }
        return token;
    }

    public static boolean isAutomationTokenValid(Context context, String provided) {
        return provided != null && constantTimeEquals(ensureAutomationToken(context), provided);
    }

    static boolean constantTimeEquals(String expected, String provided) {
        if (expected == null || provided == null) return false;
        int mismatch = expected.length() ^ provided.length();
        int length = Math.max(expected.length(), provided.length());
        for (int i = 0; i < length; i++) {
            char a = i < expected.length() ? expected.charAt(i) : 0;
            char b = i < provided.length() ? provided.charAt(i) : 0;
            mismatch |= a ^ b;
        }
        return mismatch == 0;
    }

    public static boolean freezeBusiness(Context context) {
        return prefs(context).getBoolean(KEY_FREEZE_BUSINESS, true);
    }

    public static void setFreezeBusiness(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_FREEZE_BUSINESS, value).apply();
    }

    public static boolean vaultEnabled(Context context) {
        return prefs(context).getBoolean(KEY_VAULT_ENABLED, true);
    }

    public static void setVaultEnabled(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_VAULT_ENABLED, value).apply();
    }

    public static boolean vpnActive(Context context) {
        return prefs(context).getBoolean(KEY_VPN_ACTIVE, false);
    }

    public static void setVpnActive(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_VPN_ACTIVE, value).apply();
    }

    public static List<PrivacyRule> getRules(Context context) {
        List<PrivacyRule> rules = new ArrayList<>();
        String raw = prefs(context).getString(KEY_RULES, "[]");
        try {
            JSONArray array = new JSONArray(raw == null ? "[]" : raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item != null) rules.add(PrivacyRule.fromJson(item));
            }
        } catch (JSONException ignored) {
            // A malformed preference should never prevent the launcher from opening.
        }
        return rules;
    }

    public static void saveRule(Context context, PrivacyRule newRule) {
        List<PrivacyRule> rules = getRules(context);
        rules.removeIf(rule -> rule.contactPattern().equalsIgnoreCase(newRule.contactPattern()));
        rules.add(newRule);
        saveRules(context, rules);
    }

    public static void deleteRule(Context context, String pattern) {
        List<PrivacyRule> rules = getRules(context);
        rules.removeIf(rule -> rule.contactPattern().equalsIgnoreCase(pattern));
        saveRules(context, rules);
    }

    private static void saveRules(Context context, List<PrivacyRule> rules) {
        JSONArray array = new JSONArray();
        for (PrivacyRule rule : rules) array.put(rule.toJson());
        prefs(context).edit().putString(KEY_RULES, array.toString()).apply();
    }

    public static JSONObject exportJson(Context context) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("schema", 1);
        root.put("app", "VeilWA");
        root.put("freezeBusiness", freezeBusiness(context));
        root.put("vaultEnabled", vaultEnabled(context));
        JSONArray rules = new JSONArray();
        for (PrivacyRule rule : getRules(context)) rules.put(rule.toJson());
        root.put("privacyRules", rules);
        return root;
    }

    public static void importJson(Context context, JSONObject root) throws JSONException {
        if (root.optInt("schema", -1) != 1) throw new JSONException("Unsupported configuration schema");
        JSONArray rulesJson = root.optJSONArray("privacyRules");
        List<PrivacyRule> rules = new ArrayList<>();
        if (rulesJson != null) {
            for (int i = 0; i < rulesJson.length(); i++) {
                JSONObject item = rulesJson.getJSONObject(i);
                PrivacyRule rule = PrivacyRule.fromJson(item);
                if (rule.contactPattern().trim().isEmpty()) throw new JSONException("Rule contact is blank");
                rules.add(rule);
            }
        }
        prefs(context).edit()
                .putBoolean(KEY_FREEZE_BUSINESS, root.optBoolean("freezeBusiness", true))
                .putBoolean(KEY_VAULT_ENABLED, root.optBoolean("vaultEnabled", true))
                .apply();
        saveRules(context, rules);
    }

    public static void reset(Context context) {
        String token = ensureAutomationToken(context);
        prefs(context).edit().clear().putString(KEY_TOKEN, token).apply();
    }

    public record PrivacyRule(String contactPattern, boolean hidePreview, boolean silence,
                              boolean retainInVault) {
        public PrivacyRule {
            contactPattern = contactPattern == null ? "" : contactPattern.trim();
        }

        public boolean matches(String title) {
            if (contactPattern.trim().isEmpty() || title == null) return false;
            return title.toLowerCase(Locale.ROOT).contains(contactPattern.toLowerCase(Locale.ROOT));
        }

        public JSONObject toJson() {
            JSONObject object = new JSONObject();
            try {
                object.put("contact", contactPattern);
                object.put("hidePreview", hidePreview);
                object.put("silence", silence);
                object.put("retainInVault", retainInVault);
            } catch (JSONException impossible) {
                throw new IllegalStateException(impossible);
            }
            return object;
        }

        public static PrivacyRule fromJson(JSONObject object) {
            return new PrivacyRule(
                    object.optString("contact", ""),
                    object.optBoolean("hidePreview", true),
                    object.optBoolean("silence", false),
                    object.optBoolean("retainInVault", true));
        }
    }
}
