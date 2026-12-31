package com.cloudSavvy.aws.cloudwatch;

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
import software.amazon.awssdk.services.cloudwatch.model.DashboardEntry;

@AllArgsConstructor
public class CloudWatchDashboardRule implements AnalyzerRule {
    private final CloudWatchAccessor cloudWatchAccessor;
    private final Region region;

    @Override
    public AWSService getAWSService() {
        return AWSService.CloudWatch;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        // Dashboards belong to the account, not to a region
        if (!Region.US_EAST_1.equals(region)) {
            return ruleResult;
        }
        // Three are free; the ones changed longest ago are reported
        cloudWatchAccessor.listDashboards().stream()
                .sorted(Comparator.comparing(DashboardEntry::lastModified).reversed())
                .skip(FREE_DASHBOARDS)
                .forEach(dashboard -> ruleResult.addIssueData(new IssueData(EntityType.CLOUDWATCH_DASHBOARD,
                        dashboard.dashboardName(), IssueCode.CLOUDWATCH_DASHBOARD_BILLED)));

        return ruleResult;
    }

    private static final int FREE_DASHBOARDS = 3;
}
