package com.veilwa;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public final class FeatureCatalogTest {
    @Test
    public void catalogueIncludesExplicitHookRequiredItems() {
        assertTrue(FeatureCatalog.all().stream()
                .anyMatch(feature -> feature.status() == FeatureCatalog.Status.HOOK_REQUIRED));
    }

    @Test
    public void everyFeatureHasAnExplanation() {
        assertTrue(FeatureCatalog.all().stream().allMatch(feature ->
                !feature.name().trim().isEmpty() && !feature.detail().trim().isEmpty()));
    }
}
