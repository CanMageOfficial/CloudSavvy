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
import java.util.List;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.ec2.model.DescribeFastSnapshotRestoreSuccessItem;

@AllArgsConstructor
public class FastSnapshotRestoreRule implements AnalyzerRule {
    private final EC2Accessor ec2Accessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.EC2;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<DescribeFastSnapshotRestoreSuccessItem> restores = ec2Accessor.listFastSnapshotRestores();
        EntityType entityType = EntityType.FAST_SNAPSHOT_RESTORE;
        ruleResult.addServiceData(new ServiceData(entityType, restores.stream()
                .map(item -> item.snapshotId()).distinct()
                .map(id -> new ResourceMetadata(id, null))
                .collect(Collectors.toList())));
        // Billed by the hour for every zone it is on in, so anything left on for a week is worth a look
        restores.stream()
                .filter(item -> "enabled".equals(item.stateAsString()) && item.enabledTime() != null
                        && TimeUtils.getElapsedTimeInDays(item.enabledTime()) > ResourceAge.SEVEN_DAYS)
                .map(item -> item.snapshotId()).distinct()
                .forEach(id -> ruleResult.addIssueData(new IssueData(entityType, id,
                        IssueCode.EBS_FAST_SNAPSHOT_RESTORE_ENABLED)));

        return ruleResult;
    }
}
