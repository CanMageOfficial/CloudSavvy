package com.cloudSavvy.aws.ec2;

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
import com.cloudSavvy.utils.TimeUtils;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.ec2.model.VpcEndpoint;

@AllArgsConstructor
public class VpcEndpointRule implements AnalyzerRule {
    private final EC2Accessor ec2Accessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    private final EntityType entityType = EntityType.VPC_ENDPOINT;

    @Override
    public AWSService getAWSService() {
        return AWSService.VPC;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<VpcEndpoint> endpoints = ec2Accessor.listInterfaceEndpoints();
        if (endpoints.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, endpoints.stream()
                .map(item -> new ResourceMetadata(item.vpcEndpointId(), item.creationTimestamp()))
                .collect(Collectors.toList())));

        endpoints.stream()
                .filter(e -> TimeUtils.getElapsedTimeInDays(e.creationTimestamp()) > ResourceAge.TWO_WEEKS)
                .filter(e -> cloudWatchAccessor.searchDailyValues("AWS/PrivateLinkEndpoints",
                                List.of("Endpoint Type", "Service Name", "VPC Endpoint Id", "VPC Id"),
                                "BytesProcessed", Map.of("VPC Endpoint Id", e.vpcEndpointId()), "Sum")
                        .stream().mapToDouble(Double::doubleValue).sum() == 0)
                .forEach(e -> ruleResult.addIssueData(new IssueData(entityType, e.vpcEndpointId(), IssueCode.VPC_ENDPOINT_NOT_USED)));

        return ruleResult;
    }
}
