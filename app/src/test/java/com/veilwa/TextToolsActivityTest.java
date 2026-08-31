package com.veilwa;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class TextToolsActivityTest {
    @Test
    public void cleanTextNormalizesSpacingButKeepsParagraphs() {
        assertEquals("Hello world\nSecond line", TextToolsActivity.cleanText("  Hello\u00a0  world \r\n Second\tline  "));
    }
}

