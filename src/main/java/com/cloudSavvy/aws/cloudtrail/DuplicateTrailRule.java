package com.cloudSavvy.aws.cloudtrail;

import com.cloudSavvy.aws.common.AWSService;
import com.cloudSavvy.aws.common.EntityType;
import com.cloudSavvy.aws.common.IssueCode;
import com.cloudSavvy.aws.common.ResourceAge;
import com.cloudSavvy.aws.rule.RuleContext;
import com.cloudSavvy.aws.rule.RuleResult;
import com.cloudSavvy.common.AnalyzerRule;
import com.cloudSavvy.common.IssueData;
import com.cloudSavvy.common.ResourceMetadata;
import com.cloudSavvy.common.ServiceData;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudtrail.model.Trail;

@AllArgsConstructor
public class DuplicateTrailRule implements AnalyzerRule {
    private final CloudTrailAccessor cloudTrailAccessor;
    private final Region region;

    @Override
    public AWSService getAWSService() {
        return AWSService.CLOUDTRAIL;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<Trail> trails = cloudTrailAccessor.listTrails();
        ruleResult.addServiceData(new ServiceData(EntityType.CLOUDTRAIL_TRAIL, trails.stream().filter(this::isHome)
                .map(item -> new ResourceMetadata(item.name(), null))
                .collect(Collectors.toList())));
        if (trails.size() < 2) {
            return ruleResult;
        }
        List<Trail> recording = trails.stream()
                .filter(cloudTrailAccessor::recordsManagementEvents)
                .collect(Collectors.toList());
        extraCopies(recording).stream()
                // A trail of many regions is reported once, in its own
                .filter(this::isHome)
                .forEach(trail -> ruleResult.addIssueData(new IssueData(EntityType.CLOUDTRAIL_TRAIL, trail.name(),
                        IssueCode.CLOUDTRAIL_HAS_DUPLICATE_TRAIL)));

        return ruleResult;
    }

    private boolean isHome(Trail trail) {
        return region.id().equals(trail.homeRegion());
    }

    // The first copy of management events is free. It is taken to be the widest trail's.
    static List<Trail> extraCopies(List<Trail> recording) {
        return recording.stream()
                .sorted(Comparator.comparing((Trail trail) -> !Boolean.TRUE.equals(trail.isOrganizationTrail()))
                        .thenComparing(trail -> !Boolean.TRUE.equals(trail.isMultiRegionTrail()))
                        .thenComparing(Trail::trailARN))
                .skip(1)
                .collect(Collectors.toList());
    }
}
