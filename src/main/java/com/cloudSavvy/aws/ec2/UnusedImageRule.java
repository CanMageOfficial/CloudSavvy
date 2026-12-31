package com.cloudSavvy.aws.ec2;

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
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.ec2.model.Image;
import software.amazon.awssdk.services.ec2.model.Instance;

@AllArgsConstructor
public class UnusedImageRule implements AnalyzerRule {
    private final EC2Accessor ec2Accessor;

    private final EntityType entityType = EntityType.EC2_IMAGE;

    @Override
    public AWSService getAWSService() {
        return AWSService.EC2;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<Image> images = ec2Accessor.listOwnImages();
        if (images.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, images.stream()
                .map(item -> new ResourceMetadata(item.imageId(), Instant.parse(item.creationDate())))
                .collect(Collectors.toList())));

        Set<String> used = ec2Accessor.listInstances().stream()
                .flatMap(reservation -> reservation.instances().stream())
                .map(Instance::imageId)
                .collect(Collectors.toSet());
        used.addAll(ec2Accessor.listLaunchTemplateImageIds());

        images.stream()
                .filter(i -> TimeUtils.getElapsedTimeInDays(Instant.parse(i.creationDate())) > ResourceAge.THREE_MONTHS)
                .filter(i -> !used.contains(i.imageId()))
                .forEach(i -> ruleResult.addIssueData(new IssueData(entityType, i.imageId(), IssueCode.EC2_IMAGE_NOT_USED)));

        return ruleResult;
    }
}
