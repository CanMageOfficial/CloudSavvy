package com.cloudSavvy.aws.route53;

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
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.route53.model.HostedZone;

@AllArgsConstructor
public class HostedZoneRule implements AnalyzerRule {
    private final Route53Accessor route53Accessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.ROUTE_53;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<HostedZone> zones = route53Accessor.listHostedZones();
        ruleResult.addServiceData(new ServiceData(EntityType.HOSTED_ZONE, zones.stream()
                .map(item -> new ResourceMetadata(item.name(), null))
                .collect(Collectors.toList())));
        // Every zone starts with its NS and SOA records
        zones.stream()
                .filter(zone -> zone.resourceRecordSetCount() != null && zone.resourceRecordSetCount() <= 2)
                .forEach(zone -> ruleResult.addIssueData(new IssueData(EntityType.HOSTED_ZONE, zone.name(),
                        IssueCode.ROUTE53_HOSTED_ZONE_EMPTY)));

        return ruleResult;
    }
}
