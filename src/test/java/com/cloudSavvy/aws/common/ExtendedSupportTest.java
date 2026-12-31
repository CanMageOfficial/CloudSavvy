package com.cloudSavvy.aws.common;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ExtendedSupportTest {
    private static final Instant END = Instant.parse("2027-11-07T00:00:00Z");

    @Test
    public void flaggedFromThreeMonthsBefore() {
        assertFalse(ExtendedSupport.endsSoon(END, Instant.parse("2027-08-01T00:00:00Z")));
        assertTrue(ExtendedSupport.endsSoon(END, Instant.parse("2027-08-10T00:00:00Z")));
        assertTrue(ExtendedSupport.endsSoon(END, Instant.parse("2028-01-01T00:00:00Z")));
        assertFalse(ExtendedSupport.endsSoon(null, END));
    }
}
