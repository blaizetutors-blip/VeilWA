package com.veilwa;

import java.util.List;

public final class PrivacyRuleEngine {
    public enum Action { PASS_THROUGH, ARCHIVE_ONLY, REDACT, SILENCE }

    public record Decision(Action action, boolean retainInVault, String matchedPattern) {}

    private PrivacyRuleEngine() {}

    public static Decision decide(String notificationTitle, List<AppPreferences.PrivacyRule> rules) {
        if (rules == null) return new Decision(Action.PASS_THROUGH, true, "");
        for (AppPreferences.PrivacyRule rule : rules) {
            if (!rule.matches(notificationTitle)) continue;
            if (rule.silence()) return new Decision(Action.SILENCE, rule.retainInVault(), rule.contactPattern());
            if (rule.hidePreview()) return new Decision(Action.REDACT, rule.retainInVault(), rule.contactPattern());
            return new Decision(Action.ARCHIVE_ONLY, rule.retainInVault(), rule.contactPattern());
        }
        return new Decision(Action.PASS_THROUGH, true, "");
    }
}

