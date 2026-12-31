package com.cloudSavvy.aws.rds;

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
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;

@AllArgsConstructor
public class DbSnapshotRule implements AnalyzerRule {
    private final RDSAccessor rdsAccessor;

    private final EntityType entityType = EntityType.RDS_SNAPSHOT;

    @Override
    public AWSService getAWSService() {
        return AWSService.RDS;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        Map<String, Instant> snapshots = new HashMap<>();
        rdsAccessor.listManualDBSnapshots().forEach(s -> snapshots.put(s.dbSnapshotIdentifier(), s.snapshotCreateTime()));
        rdsAccessor.listManualDBClusterSnapshots()
                .forEach(s -> snapshots.put(s.dbClusterSnapshotIdentifier(), s.snapshotCreateTime()));
        if (snapshots.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, snapshots.entrySet().stream()
                .map(e -> new ResourceMetadata(e.getKey(), e.getValue()))
                .collect(Collectors.toList())));

        // Manual snapshots are kept, and billed, until somebody deletes them
        snapshots.forEach((id, created) -> {
            if (TimeUtils.getElapsedTimeInDays(created) > ResourceAge.THREE_MONTHS) {
                ruleResult.addIssueData(new IssueData(entityType, id, IssueCode.RDS_MANUAL_SNAPSHOT_OLD));
            }
        });

        return ruleResult;
    }
}
