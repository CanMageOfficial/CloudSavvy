package com.cloudSavvy.aws.networkfirewall;

import com.cloudSavvy.aws.cloudwatch.CloudWatchAccessor;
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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;

@AllArgsConstructor
public class NetworkFirewallRule implements AnalyzerRule {
    private final NetworkFirewallAccessor networkFirewallAccessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.VPC;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<String> names = networkFirewallAccessor.listFirewallNames();
        EntityType entityType = EntityType.NETWORK_FIREWALL;
        ruleResult.addServiceData(new ServiceData(entityType, names.stream()
                .map(name -> new ResourceMetadata(name, null))
                .collect(Collectors.toList())));
        for (String name : names) {
            double packets = cloudWatchAccessor.searchDailyValues("AWS/NetworkFirewall",
                            List.of("AvailabilityZone", "Engine", "FirewallName"), "ReceivedPackets",
                            Map.of("FirewallName", name), "Sum")
                    .stream().mapToDouble(Double::doubleValue).sum();
            if (packets == 0) {
                ruleResult.addIssueData(new IssueData(entityType, name, IssueCode.NETWORK_FIREWALL_NOT_USED));
            }
        }

        return ruleResult;
    }
}
