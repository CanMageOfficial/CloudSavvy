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
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.ec2.model.TransitGatewayAttachment;

@AllArgsConstructor
public class TransitGatewayAttachmentRule implements AnalyzerRule {
    private final EC2Accessor ec2Accessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    private final EntityType entityType = EntityType.TRANSIT_GATEWAY_ATTACHMENT;

    @Override
    public AWSService getAWSService() {
        return AWSService.VPC;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<TransitGatewayAttachment> attachments = ec2Accessor.listTransitGatewayAttachments();
        if (attachments.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, attachments.stream()
                .map(item -> new ResourceMetadata(item.transitGatewayAttachmentId(), item.creationTime()))
                .collect(Collectors.toList())));

        // Traffic metrics are published to the gateway owner, so attachments shared across accounts are skipped
        attachments.stream()
                .filter(a -> Objects.equals(a.transitGatewayOwnerId(), a.resourceOwnerId()))
                .filter(a -> TimeUtils.getElapsedTimeInDays(a.creationTime()) > ResourceAge.TWO_WEEKS)
                .filter(a -> bytes("BytesIn", a) + bytes("BytesOut", a) == 0)
                .forEach(a -> ruleResult.addIssueData(new IssueData(entityType, a.transitGatewayAttachmentId(), IssueCode.TRANSIT_GATEWAY_ATTACHMENT_NOT_USED)));

        return ruleResult;
    }

    private double bytes(String metricName, TransitGatewayAttachment attachment) {
        return cloudWatchAccessor.searchDailyValues("AWS/TransitGateway",
                        List.of("TransitGateway", "TransitGatewayAttachment"), metricName,
                        Map.of("TransitGatewayAttachment", attachment.transitGatewayAttachmentId()), "Sum")
                .stream().mapToDouble(Double::doubleValue).sum();
    }
}
