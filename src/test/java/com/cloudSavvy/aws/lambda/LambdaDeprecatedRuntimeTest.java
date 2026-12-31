package com.cloudSavvy.aws.lambda;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LambdaDeprecatedRuntimeTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 31);

    @Test
    public void retiredRuntimesAreDeprecated() {
        for (String runtime : new String[]{"python3.10", "nodejs20.x", "dotnet8", "provided.al2", "java8"}) {
            assertTrue(LambdaFunctionUsageRule.isDeprecated(runtime, TODAY), runtime);
        }
    }

    @Test
    public void announcedRuntimesAreDeprecatedFromTheirDate() {
        assertFalse(LambdaFunctionUsageRule.isDeprecated("java17", LocalDate.of(2027, 6, 29)));
        assertTrue(LambdaFunctionUsageRule.isDeprecated("java17", LocalDate.of(2027, 6, 30)));
    }

    @Test
    public void currentRuntimesAndImagesAreNot() {
        assertFalse(LambdaFunctionUsageRule.isDeprecated("java21", TODAY));
        assertFalse(LambdaFunctionUsageRule.isDeprecated(null, TODAY));
    }
}
