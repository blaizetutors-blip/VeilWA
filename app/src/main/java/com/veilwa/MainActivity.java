package com.veilwa;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

@SuppressLint("SetTextI18n")
public final class MainActivity extends Activity {
    private static final int REQUEST_VPN = 1001;
    private static final int REQUEST_EXPORT = 1002;
    private static final int REQUEST_IMPORT = 1003;
    private static final int REQUEST_SHARE = 1004;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        renderHome();
        requestNotificationPermissionIfNeeded();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private void renderHome() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(32));
        scroll.addView(root);

        TextView title = text("VeilWA", 32, true);
        title.setTextColor(getColor(R.color.veil_green));
        root.addView(title, matchWrap());
        TextView subtitle = text("Non-root WhatsApp privacy companion", 16, false);
        subtitle.setPadding(0, 0, 0, dp(12));
        root.addView(subtitle, matchWrap());

        status = text("Starting…", 15, false);
        status.setPadding(dp(14), dp(12), dp(14), dp(12));
        status.setBackgroundColor(getColor(R.color.veil_surface));
        root.addView(status, matchWrap());

        addSection(root, "Network freeze");
        addAction(root, "Freeze WhatsApp traffic", "Blocks only installed WhatsApp packages using Android's supported VPN API.", this::requestFreeze);
        addAction(root, "Stop freeze", "Closes VeilWA's local VPN immediately.", view -> stopFreeze());
        CheckBox business = new CheckBox(this);
        business.setText("Include WhatsApp Business in freeze");
        business.setChecked(AppPreferences.freezeBusiness(this));
        business.setOnCheckedChangeListener((button, checked) -> AppPreferences.setFreezeBusiness(this, checked));
        root.addView(business, matchWrap());

        addSection(root, "Notification privacy");
        addAction(root, "Grant notification access", "Required to observe WhatsApp notifications, apply rules, and retain vault history.",
                view -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        addAction(root, "Per-contact privacy rules", "Hide previews, silence alerts, and choose whether matched messages stay in the local vault.",
                view -> showRules());
        addAction(root, "Notification vault", "Shows locally retained notification history. It cannot recover messages that VeilWA never observed.",
                view -> showVault());

        CheckBox vault = new CheckBox(this);
        vault.setText("Retain observed WhatsApp notifications in local vault");
        vault.setChecked(AppPreferences.vaultEnabled(this));
        vault.setOnCheckedChangeListener((button, checked) -> AppPreferences.setVaultEnabled(this, checked));
        root.addView(vault, matchWrap());

        addSection(root, "Tools and automation");
        addAction(root, "Sanitize and share files", "Re-encodes images to remove embedded metadata; creates neutral temporary copies of other files.",
                view -> chooseFilesToShare());
        addAction(root, "Copy and translation tools", "Clean selected text, copy locally, or deliberately hand it to a translation app.",
                view -> startActivity(new Intent(this, TextToolsActivity.class)));
        addAction(root, "Tasker intents", "View the explicit broadcast actions and copy the private automation token.",
                view -> showTaskerHelp());
        addAction(root, "Export configuration", "Writes a portable JSON file. The automation token and vault content are excluded.",
                view -> exportConfiguration());
        addAction(root, "Import configuration", "Validates and imports a VeilWA JSON configuration.",
                view -> importConfiguration());
        addAction(root, "Reset configuration", "Clears privacy rules and settings while keeping your Tasker token.",
                view -> confirmReset());

        addSection(root, "Capability truth table");
        addAction(root, "WaEnhancer-style feature catalogue", "Shows what works with public Android APIs and what is explicitly HOOK REQUIRED.",
                view -> showFeatureCatalog());
        addAction(root, "Local diagnostics", "No telemetry: inspect package recognition, permissions, VPN state, vault count and build details.",
                view -> showDiagnostics());

        TextView disclaimer = text("VeilWA is independent of WhatsApp and Meta. It does not read WhatsApp's private database, bypass encryption, or claim hook-only features as working.", 13, false);
        disclaimer.setPadding(0, dp(22), 0, 0);
        root.addView(disclaimer, matchWrap());
        setContentView(scroll);
        updateStatus();
    }

    private void requestFreeze(View ignored) {
        if (!PackageUtils.isInstalled(this, PackageUtils.WHATSAPP)
                && !PackageUtils.isInstalled(this, PackageUtils.WHATSAPP_BUSINESS)) {
            message("No supported WhatsApp package is installed.");
            return;
        }
        Intent permission = VpnService.prepare(this);
        if (permission != null) {
            startActivityForResult(permission, REQUEST_VPN);
        } else {
            startFreeze();
        }
    }

    private void startFreeze() {
        Intent service = new Intent(this, VpnFreezeService.class).setAction(VpnFreezeService.ACTION_FREEZE);
        startForegroundService(service);
        message("WhatsApp-only freeze requested.");
        updateStatus();
    }

    private void stopFreeze() {
        stopService(new Intent(this, VpnFreezeService.class));
        message("Freeze stopped.");
        updateStatus();
    }

    private void showRules() {
        LinearLayout body = verticalBody();
        List<AppPreferences.PrivacyRule> rules = AppPreferences.getRules(this);
        if (rules.isEmpty()) body.addView(text("No rules yet. Add a sender or group name pattern.", 15, false), matchWrap());
        for (AppPreferences.PrivacyRule rule : rules) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = text(rule.contactPattern() + "\n" + ruleSummary(rule), 15, false);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            Button delete = button("Delete");
            delete.setOnClickListener(view -> {
                AppPreferences.deleteRule(this, rule.contactPattern());
                showRules();
            });
            row.addView(delete, wrapWrap());
            body.addView(row, matchWrap());
        }
        new AlertDialog.Builder(this).setTitle("Privacy rules").setView(wrapInScroll(body))
                .setPositiveButton("Add rule", (dialog, which) -> showRuleEditor())
                .setNegativeButton("Close", null).show();
    }

    private void showRuleEditor() {
        LinearLayout body = verticalBody();
        EditText contact = new EditText(this);
        contact.setHint("Sender or group name contains…");
        contact.setSingleLine(true);
        body.addView(contact, matchWrap());
        CheckBox hide = new CheckBox(this);
        hide.setText("Hide message preview");
        hide.setChecked(true);
        body.addView(hide, matchWrap());
        CheckBox silence = new CheckBox(this);
        silence.setText("Silence notification completely");
        body.addView(silence, matchWrap());
        CheckBox retain = new CheckBox(this);
        retain.setText("Retain in local vault");
        retain.setChecked(true);
        body.addView(retain, matchWrap());
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Add privacy rule").setView(body)
                .setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String pattern = contact.getText().toString().trim();
            if (pattern.trim().isEmpty()) {
                contact.setError("Enter a sender or group pattern");
                return;
            }
            AppPreferences.saveRule(this, new AppPreferences.PrivacyRule(pattern, hide.isChecked(), silence.isChecked(), retain.isChecked()));
            dialog.dismiss();
            showRules();
        }));
        dialog.show();
    }

    private void showVault() {
        NotificationVaultDb database = new NotificationVaultDb(this);
        List<NotificationVaultDb.VaultEntry> entries = database.recent(100);
        LinearLayout body = verticalBody();
        if (entries.isEmpty()) {
            body.addView(text("The vault is empty. It begins retaining WhatsApp notifications only after notification-listener access is enabled.", 15, false), matchWrap());
        } else {
            DateFormat format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
            for (NotificationVaultDb.VaultEntry entry : entries) {
                TextView row = text(entry.sender() + "  •  " + format.format(new Date(entry.postedAt())) + "\n" + entry.body(), 14, false);
                row.setPadding(0, dp(8), 0, dp(8));
                body.addView(row, matchWrap());
            }
        }
        new AlertDialog.Builder(this).setTitle("Local notification vault (" + entries.size() + " shown)")
                .setView(wrapInScroll(body)).setPositiveButton("Close", null)
                .setNegativeButton("Clear vault", (dialog, which) -> confirmClearVault()).show();
    }

    private void confirmClearVault() {
        new AlertDialog.Builder(this).setTitle("Clear notification vault?")
                .setMessage("This permanently removes all locally retained notification history.")
                .setPositiveButton("Clear", (dialog, which) -> {
                    new NotificationVaultDb(this).clear();
                    message("Vault cleared.");
                    updateStatus();
                }).setNegativeButton("Cancel", null).show();
    }

    private void showFeatureCatalog() {
        LinearLayout body = verticalBody();
        String currentCategory = "";
        for (FeatureCatalog.Feature feature : FeatureCatalog.all()) {
            if (!feature.category().equals(currentCategory)) {
                currentCategory = feature.category();
                TextView heading = text(currentCategory, 18, true);
                heading.setPadding(0, dp(14), 0, dp(4));
                body.addView(heading, matchWrap());
            }
            String statusText = switch (feature.status()) {
                case AVAILABLE -> "AVAILABLE";
                case SETUP_REQUIRED -> "SETUP REQUIRED";
                case HOOK_REQUIRED -> "HOOK REQUIRED";
            };
            TextView item = text(statusText + " — " + feature.name() + "\n" + feature.detail(), 14, false);
            item.setPadding(dp(8), dp(8), dp(8), dp(8));
            if (feature.status() == FeatureCatalog.Status.HOOK_REQUIRED) item.setTextColor(getColor(R.color.veil_hook));
            body.addView(item, matchWrap());
        }
        new AlertDialog.Builder(this).setTitle("Feature catalogue").setView(wrapInScroll(body))
                .setPositiveButton("Close", null).show();
    }

    private void showDiagnostics() {
        boolean notificationAccess = hasNotificationAccess();
        boolean vpnApproved = VpnService.prepare(this) == null;
        int vaultCount = new NotificationVaultDb(this).count();
        String report = "VeilWA " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")\n" +
                "Android: " + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT + "\n" +
                "WhatsApp installed: " + yesNo(PackageUtils.isInstalled(this, PackageUtils.WHATSAPP)) + "\n" +
                "WhatsApp Business installed: " + yesNo(PackageUtils.isInstalled(this, PackageUtils.WHATSAPP_BUSINESS)) + "\n" +
                "Notification access: " + yesNo(notificationAccess) + "\n" +
                "Notification posting permission: " + yesNo(canPostNotifications()) + "\n" +
                "VPN approved: " + yesNo(vpnApproved) + "\n" +
                "Freeze marked active: " + yesNo(AppPreferences.vpnActive(this)) + "\n" +
                "Privacy rules: " + AppPreferences.getRules(this).size() + "\n" +
                "Vault entries: " + vaultCount + "\n" +
                "Telemetry: none";
        new AlertDialog.Builder(this).setTitle("Local diagnostics").setMessage(report)
                .setPositiveButton("Close", null)
                .setNeutralButton("Copy", (dialog, which) -> copy("VeilWA diagnostics", report)).show();
    }

    private void showTaskerHelp() {
        String token = AppPreferences.ensureAutomationToken(this);
        String help = "Send an explicit broadcast to package com.veilwa and include string extra token.\n\n" +
                "Actions:\ncom.veilwa.action.FREEZE\ncom.veilwa.action.UNFREEZE\ncom.veilwa.action.STATUS\n\n" +
                "Automation token:\n" + token + "\n\n" +
                "FREEZE works only after the VPN has been approved once inside VeilWA. STATUS supports ordered-broadcast result data.";
        new AlertDialog.Builder(this).setTitle("Tasker intents").setMessage(help)
                .setPositiveButton("Close", null)
                .setNeutralButton("Copy token", (dialog, which) -> copy("VeilWA Tasker token", token)).show();
    }

    private void exportConfiguration() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, "veilwa-config.json");
        startActivityForResult(intent, REQUEST_EXPORT);
    }

    private void importConfiguration() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("application/json")
                .addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, REQUEST_IMPORT);
    }

    private void chooseFilesToShare() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType("*/*")
                .addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, REQUEST_SHARE);
    }

    private void confirmReset() {
        new AlertDialog.Builder(this).setTitle("Reset VeilWA configuration?")
                .setMessage("Privacy rules and settings will return to defaults. Vault history is not deleted.")
                .setPositiveButton("Reset", (dialog, which) -> {
                    AppPreferences.reset(this);
                    renderHome();
                    message("Configuration reset.");
                }).setNegativeButton("Cancel", null).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_VPN) {
            if (resultCode == RESULT_OK) startFreeze();
            else message("VPN approval was not granted.");
        } else if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            if (requestCode == REQUEST_EXPORT) writeConfiguration(uri);
            else if (requestCode == REQUEST_IMPORT) readConfiguration(uri);
            else if (requestCode == REQUEST_SHARE) launchPrivateShare(data);
        }
    }

    private void writeConfiguration(Uri uri) {
        try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
            if (output == null) throw new IOException("Document provider did not open the file");
            output.write(AppPreferences.exportJson(this).toString(2).getBytes(StandardCharsets.UTF_8));
            message("Configuration exported.");
        } catch (Exception error) {
            message("Export failed: " + safeMessage(error));
        }
    }

    private void readConfiguration(Uri uri) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getContentResolver().openInputStream(uri), StandardCharsets.UTF_8))) {
            StringBuilder raw = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (raw.length() > 1_000_000) throw new IOException("Configuration is too large");
                raw.append(line).append('\n');
            }
            AppPreferences.importJson(this, new JSONObject(raw.toString()));
            renderHome();
            message("Configuration imported.");
        } catch (Exception error) {
            message("Import failed: " + safeMessage(error));
        }
    }

    private void launchPrivateShare(Intent pickerResult) {
        Intent share = new Intent(this, ShareSanitizerActivity.class);
        ClipData clip = pickerResult.getClipData();
        if (clip != null && clip.getItemCount() > 0) {
            ArrayList<Uri> uris = new ArrayList<>();
            for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
            share.setAction(Intent.ACTION_SEND_MULTIPLE);
            share.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
            share.setClipData(clip);
        } else {
            share.setAction(Intent.ACTION_SEND);
            share.putExtra(Intent.EXTRA_STREAM, pickerResult.getData());
            share.setClipData(ClipData.newUri(getContentResolver(), "selected", pickerResult.getData()));
        }
        share.setType(pickerResult.getType() == null ? "application/octet-stream" : pickerResult.getType());
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(share);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2001);
        }
    }

    private boolean hasNotificationAccess() {
        String enabled = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        String component = new ComponentName(this, VeilNotificationListener.class).flattenToString();
        return enabled != null && enabled.contains(component);
    }

    private boolean canPostNotifications() {
        return getSystemService(NotificationManager.class).areNotificationsEnabled();
    }

    private void updateStatus() {
        if (status == null) return;
        status.setText("WhatsApp: " + installedLabel(PackageUtils.WHATSAPP) +
                "  •  Business: " + installedLabel(PackageUtils.WHATSAPP_BUSINESS) +
                "\nNotification access: " + (hasNotificationAccess() ? "ready" : "setup required") +
                "  •  Freeze: " + (AppPreferences.vpnActive(this) ? "active" : "off"));
    }

    private String installedLabel(String packageName) { return PackageUtils.isInstalled(this, packageName) ? "installed" : "not installed"; }
    private String ruleSummary(AppPreferences.PrivacyRule rule) {
        List<String> parts = new ArrayList<>();
        if (rule.hidePreview()) parts.add("hide preview");
        if (rule.silence()) parts.add("silence");
        if (rule.retainInVault()) parts.add("vault");
        return String.join(" • ", parts);
    }

    private void addSection(LinearLayout root, String name) {
        TextView heading = text(name, 20, true);
        heading.setPadding(0, dp(22), 0, dp(6));
        root.addView(heading, matchWrap());
    }

    private void addAction(LinearLayout root, String title, String description, View.OnClickListener listener) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView titleView = text(title, 17, true);
        card.addView(titleView, matchWrap());
        TextView descriptionView = text(description, 14, false);
        descriptionView.setPadding(0, 0, 0, dp(4));
        card.addView(descriptionView, matchWrap());
        Button button = button("Open");
        button.setOnClickListener(listener);
        card.addView(button, matchWrap());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(8));
        root.addView(card, params);
    }

    private LinearLayout verticalBody() {
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(8), dp(16), dp(8));
        return body;
    }

    private ScrollView wrapInScroll(View content) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        scroll.setLayoutParams(new ViewGroup.LayoutParams(-1, Math.min(getResources().getDisplayMetrics().heightPixels * 3 / 4, dp(620))));
        return scroll;
    }

    private TextView text(String value, int sp, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button button(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        return button;
    }

    private void copy(String label, String value) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(label, value));
        message("Copied.");
    }
    private void message(String value) { Toast.makeText(this, value, Toast.LENGTH_LONG).show(); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private ViewGroup.LayoutParams matchWrap() { return new LinearLayout.LayoutParams(-1, -2); }
    private ViewGroup.LayoutParams wrapWrap() { return new LinearLayout.LayoutParams(-2, -2); }
    private static String yesNo(boolean value) { return value ? "yes" : "no"; }
    private static String safeMessage(Exception error) { return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(); }
}
