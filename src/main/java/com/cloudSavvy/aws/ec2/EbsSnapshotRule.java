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
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.ec2.model.Snapshot;
import software.amazon.awssdk.services.ec2.model.Volume;

@AllArgsConstructor
public class EbsSnapshotRule implements AnalyzerRule {
    private final EC2Accessor ec2Accessor;

    private final EntityType entityType = EntityType.EBS_SNAPSHOT;

    @Override
    public AWSService getAWSService() {
        return AWSService.EC2;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<Snapshot> snapshots = ec2Accessor.listOwnSnapshots();
        if (snapshots.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, snapshots.stream()
                .map(item -> new ResourceMetadata(item.snapshotId(), item.startTime()))
                .collect(Collectors.toList())));

        Set<String> usedByImages = ec2Accessor.listOwnImages().stream()
                .flatMap(image -> image.blockDeviceMappings().stream())
                .filter(mapping -> mapping.ebs() != null)
                .map(mapping -> mapping.ebs().snapshotId())
                .collect(Collectors.toSet());
        Set<String> volumes = ec2Accessor.listVolumes().stream().map(Volume::volumeId).collect(Collectors.toSet());

        // Old snapshots that nothing points to any more. AWS Backup removes its own, so they are left out.
        snapshots.stream()
                .filter(s -> TimeUtils.getElapsedTimeInDays(s.startTime()) > ResourceAge.THREE_MONTHS)
                .filter(s -> !usedByImages.contains(s.snapshotId()) && !volumes.contains(s.volumeId()))
                .filter(s -> s.tags().stream().noneMatch(tag -> tag.key().startsWith("aws:backup:")))
                .forEach(s -> ruleResult.addIssueData(new IssueData(entityType, s.snapshotId(), IssueCode.EBS_SNAPSHOT_ORPHANED)));

        return ruleResult;
    }
}
