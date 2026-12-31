package com.cloudSavvy.aws.ecr;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.ecr.model.ImageDetail;
import software.amazon.awssdk.services.ecr.model.Repository;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class EcrRepositoryRuleTest {

    private static Instant daysAgo(int days) {
        return Instant.now().minus(Duration.ofDays(days));
    }

    private static int issues(ImageDetail... images) {
        EcrAccessor accessor = mock(EcrAccessor.class);
        when(accessor.listRepositories()).thenReturn(List.of(
                Repository.builder().repositoryName("app").createdAt(daysAgo(400)).build()));
        when(accessor.listAllImages("app")).thenReturn(List.of(images));
        return new EcrRepositoryRule(accessor).call(null).getIssueDataList().size();
    }

    private static ImageDetail pushed(int days) {
        return ImageDetail.builder().imagePushedAt(daysAgo(days)).build();
    }

    @Test
    public void anyRecentImageMeansInUse() {
        assertEquals(0, issues(pushed(300), pushed(5)));
    }

    @Test
    public void oldImageStillPulledMeansInUse() {
        assertEquals(0, issues(pushed(300).toBuilder().lastRecordedPullTime(daysAgo(2)).build()));
    }

    @Test
    public void onlyOldImagesMeansNotUsed() {
        assertEquals(1, issues(pushed(300), pushed(200)));
        assertEquals(1, issues());
    }
}
