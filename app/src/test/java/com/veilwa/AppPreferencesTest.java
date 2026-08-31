package com.veilwa;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class AppPreferencesTest {
    @Test
    public void tokenComparisonIsExact() {
        assertTrue(AppPreferences.constantTimeEquals("abc-123", "abc-123"));
        assertFalse(AppPreferences.constantTimeEquals("abc-123", "abc-124"));
        assertFalse(AppPreferences.constantTimeEquals("abc", "abc-extra"));
    }
}

