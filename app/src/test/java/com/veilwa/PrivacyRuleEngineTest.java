package com.veilwa;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class PrivacyRuleEngineTest {
    @Test
    public void matchingIsCaseInsensitiveAndUsesContains() {
        AppPreferences.PrivacyRule rule = new AppPreferences.PrivacyRule("Family", true, false, true);
        assertTrue(rule.matches("My FAMILY Group"));
        assertFalse(rule.matches("Work"));
    }

    @Test
    public void silenceTakesPriorityOverRedaction() {
        AppPreferences.PrivacyRule rule = new AppPreferences.PrivacyRule("Alice", true, true, false);
        PrivacyRuleEngine.Decision decision = PrivacyRuleEngine.decide("Alice", List.of(rule));
        assertEquals(PrivacyRuleEngine.Action.SILENCE, decision.action());
        assertFalse(decision.retainInVault());
    }

    @Test
    public void unmatchedNotificationPassesThroughAndCanBeArchived() {
        AppPreferences.PrivacyRule rule = new AppPreferences.PrivacyRule("Bob", true, false, true);
        PrivacyRuleEngine.Decision decision = PrivacyRuleEngine.decide("Alice", List.of(rule));
        assertEquals(PrivacyRuleEngine.Action.PASS_THROUGH, decision.action());
        assertTrue(decision.retainInVault());
    }
}

