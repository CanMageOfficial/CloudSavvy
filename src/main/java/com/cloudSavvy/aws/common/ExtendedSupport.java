package com.cloudSavvy.aws.common;

import java.time.Duration;
import java.time.Instant;

public final class ExtendedSupport {
    private static final Duration WARNING = Duration.ofDays(90);

    private ExtendedSupport() {
    }

    // True from three months before standard support ends, while there is still time to upgrade
    public static boolean endsSoon(Instant endOfStandardSupport, Instant now) {
        return endOfStandardSupport != null && !now.isBefore(endOfStandardSupport.minus(WARNING));
    }
}
