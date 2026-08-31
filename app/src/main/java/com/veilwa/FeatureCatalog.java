package com.veilwa;

import java.util.ArrayList;
import java.util.List;

public final class FeatureCatalog {
    public enum Status { AVAILABLE, SETUP_REQUIRED, HOOK_REQUIRED }
    public record Feature(String category, String name, Status status, String detail) {}

    private FeatureCatalog() {}

    public static List<Feature> all() {
        List<Feature> features = new ArrayList<>(List.of(
                new Feature("Network", "WhatsApp-only VPN freeze", Status.SETUP_REQUIRED,
                        "Uses Android VpnService and per-app routing; user must approve the VPN."),
                new Feature("Notifications", "Per-contact preview privacy", Status.SETUP_REQUIRED,
                        "Cancels a matched WhatsApp notification and posts a sanitized VeilWA copy."),
                new Feature("Notifications", "Per-contact silence", Status.SETUP_REQUIRED,
                        "Cancels matched notifications after notification-listener access is granted."),
                new Feature("Notifications", "Local notification vault", Status.SETUP_REQUIRED,
                        "Retains notifications observed after access is granted; this is an anti-revoke approximation."),
                new Feature("Tools", "Configuration import/export/reset", Status.AVAILABLE,
                        "Portable JSON configuration through the Android document picker."),
                new Feature("Automation", "Tasker broadcast intents", Status.AVAILABLE,
                        "Token-protected FREEZE, UNFREEZE and STATUS explicit broadcasts."),
                new Feature("Tools", "Sanitized media/file sharing", Status.AVAILABLE,
                        "Re-encodes images to remove embedded metadata and copies other files under neutral names."),
                new Feature("Tools", "Copy and translation handoff", Status.AVAILABLE,
                        "Processes selected text locally, copies it, or sends it to a chosen translation app."),
                new Feature("Compatibility", "WhatsApp + WhatsApp Business recognition", Status.AVAILABLE,
                        "Recognizes official consumer and Business package identifiers."),
                new Feature("Diagnostics", "Local readiness report", Status.AVAILABLE,
                        "Shows installation, permission, service, vault and build information without telemetry."),
                new Feature("Messaging hooks", "Perfect anti-delete / revoke interception", Status.HOOK_REQUIRED,
                        "A companion app cannot stop or read WhatsApp's internal revoke processing."),
                new Feature("Messaging hooks", "Hide blue ticks or read receipts per contact", Status.HOOK_REQUIRED,
                        "Requires modifying WhatsApp's process/network behavior beyond public Android APIs."),
                new Feature("Messaging hooks", "Hide typing and recording indicators", Status.HOOK_REQUIRED,
                        "Requires intercepting internal WhatsApp state updates."),
                new Feature("Privacy hooks", "View statuses without marking viewed", Status.HOOK_REQUIRED,
                        "Requires WhatsApp process hooks or a modified client."),
                new Feature("Privacy hooks", "View-once media bypass/download", Status.HOOK_REQUIRED,
                        "Requires access to WhatsApp's private storage or process."),
                new Feature("Interface hooks", "WhatsApp UI themes and layout mods", Status.HOOK_REQUIRED,
                        "A separate non-root app cannot modify another app's interface."),
                new Feature("Limits hooks", "Bypass media, forwarding or group limits", Status.HOOK_REQUIRED,
                        "Limits are enforced by WhatsApp client/server internals."),
                new Feature("Presence hooks", "Freeze last seen / force always online", Status.HOOK_REQUIRED,
                        "VPN freeze can block traffic, but cannot forge WhatsApp presence state."),
                new Feature("Calls hooks", "Block or spoof calls inside WhatsApp", Status.HOOK_REQUIRED,
                        "Notification suppression is possible, but call signaling control needs process hooks.")));

        addHooks(features, "Privacy hooks", "This changes WhatsApp's internal messaging or presence behavior and cannot be implemented by a separate non-root app.",
                "Hide forwarded tag", "Remove forward limit", "Disable pinned chats limit",
                "Hide view-once and audio seen", "Hide delivered receipts", "Send blue ticks upon reply",
                "Delete for everyone on all messages", "Show edited message history", "Remove See More button",
                "Anti-revoke status", "Anti-disappearing messages", "Ghost mode", "Recover deleted messages");

        addHooks(features, "Home screen hooks", "This modifies views or data inside WhatsApp's own home activity and therefore requires process hooks.",
                "Show name and bio on home", "Show DND button", "Separate groups", "Hide archived chats",
                "Online dot in conversation list", "Remove channel recommendations", "Hide home tabs",
                "IG-style status on home", "Filter chats", "Home-screen wallpaper", "Broadcast icon",
                "List animations", "Disable Channels");

        addHooks(features, "General hooks", "This changes WhatsApp UI, resources, events, or internal preferences and is not exposed by public Android APIs.",
                "12-hour WhatsApp timestamps", "Seconds on WhatsApp timestamps", "Button strokes",
                "Menu icons", "Outlined icons", "New WhatsApp settings style", "WhatsApp theme mode",
                "WhatsApp Lite mode", "Force WhatsApp language", "Bootloader spoofer",
                "Contact-online toast", "Message-delete toast", "Viewed-message toast",
                "Double-click reaction", "Custom reaction emoji", "Disable auto status",
                "Copy status text inside WhatsApp", "Viewed-status toast", "Stamp copied messages");

        addHooks(features, "Media hooks", "This requires WhatsApp private media state, private storage, or its encoding/upload pipeline.",
                "Download statuses directly", "Download view-once media", "Force HD video quality",
                "Force HD image quality", "Send 60 FPS video", "Send original-resolution video",
                "Increase WhatsApp video size limit", "Disable WhatsApp proximity sensor",
                "WhatsApp audio transcription", "Voice-note speed control", "Send audio as voice note",
                "Force media preview", "Change WhatsApp download location", "Force cloud-backup restore");

        addHooks(features, "Customization hooks", "A companion app cannot restyle or replace resources in another app without runtime hooks or a modified package.",
                "WhatsApp primary/secondary/background colors", "Chat bubble colors",
                "WhatsApp wallpaper transparency", "Custom WhatsApp filters", "Custom CSS themes",
                "Custom WhatsApp DPI", "WhatsApp theme manager", "Animated emoji",
                "New context-menu UI", "Group-admin icon", "Custom status style",
                "Old statuses UI", "Text-status colors");

        addHooks(features, "Other hooks", "This intercepts a WhatsApp action before it is handled, which a standalone non-root app cannot do reliably.",
                "Choose WhatsApp call type", "Confirm before sending sticker", "Disable WhatsApp default emoji");
        return List.copyOf(features);
    }

    private static void addHooks(List<Feature> target, String category, String detail, String... names) {
        for (String name : names) target.add(new Feature(category, name, Status.HOOK_REQUIRED, detail));
    }
}
