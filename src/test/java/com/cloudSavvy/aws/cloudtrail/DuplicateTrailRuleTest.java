package com.cloudSavvy.aws.cloudtrail;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.cloudtrail.model.Trail;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class DuplicateTrailRuleTest {
    private static Trail trail(String name, boolean multiRegion) {
        return Trail.builder().name(name).trailARN(name).isMultiRegionTrail(multiRegion).build();
    }

    @Test
    public void widestTrailIsTheFreeOne() {
        List<Trail> extra = DuplicateTrailRule.extraCopies(List.of(trail("a", false), trail("b", true)));

        assertEquals("a", extra.get(0).name());
        assertEquals(1, extra.size());
        assertEquals(0, DuplicateTrailRule.extraCopies(List.of(trail("a", false))).size());
    }
}
