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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.ec2.model.ClientVpnEndpoint;

@AllArgsConstructor
public class ClientVpnRule implements AnalyzerRule {
    private final EC2Accessor ec2Accessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.VPC;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<ClientVpnEndpoint> endpoints = ec2Accessor.listClientVpnEndpoints();
        EntityType entityType = EntityType.CLIENT_VPN_ENDPOINT;
        ruleResult.addServiceData(new ServiceData(entityType, endpoints.stream()
                .map(item -> new ResourceMetadata(item.clientVpnEndpointId(), null))
                .collect(Collectors.toList())));
        for (ClientVpnEndpoint endpoint : endpoints) {
            // Only an endpoint with a subnet associated ("available") is billed by the hour
            if (!"available".equals(endpoint.status().codeAsString()) || isNew(endpoint.creationTime())) {
                continue;
            }
            double connections = cloudWatchAccessor.searchDailyValues("AWS/ClientVPN", List.of("Endpoint"),
                            "ActiveConnectionsCount", Map.of("Endpoint", endpoint.clientVpnEndpointId()), "Maximum")
                    .stream().mapToDouble(Double::doubleValue).sum();
            if (connections == 0) {
                ruleResult.addIssueData(new IssueData(entityType, endpoint.clientVpnEndpointId(),
                        IssueCode.CLIENT_VPN_ENDPOINT_NOT_USED));
            }
        }

        return ruleResult;
    }

    // The API gives the time as text without a zone, in UTC
    private boolean isNew(String creationTime) {
        return creationTime != null && TimeUtils.getElapsedTimeInDays(
                LocalDateTime.parse(creationTime.replace("Z", "")).toInstant(ZoneOffset.UTC)) <= ResourceAge.TWO_WEEKS;
    }
}
