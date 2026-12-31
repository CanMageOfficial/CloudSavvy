package com.cloudSavvy.aws.dms;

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
import software.amazon.awssdk.services.databasemigration.model.ReplicationInstance;
import software.amazon.awssdk.services.databasemigration.model.ReplicationTask;

@AllArgsConstructor
public class DmsReplicationInstanceRule implements AnalyzerRule {
    private final DmsAccessor dmsAccessor;

    private final EntityType entityType = EntityType.DMS_REPLICATION_INSTANCE;

    @Override
    public AWSService getAWSService() {
        return AWSService.DMS;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<ReplicationInstance> instances = dmsAccessor.listReplicationInstances();
        if (instances.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, instances.stream()
                .map(item -> new ResourceMetadata(item.replicationInstanceIdentifier(), item.instanceCreateTime()))
                .collect(Collectors.toList())));

        Set<String> busy = dmsAccessor.listReplicationTasks().stream()
                .filter(task -> "running".equals(task.status()) || "starting".equals(task.status()))
                .map(ReplicationTask::replicationInstanceArn)
                .collect(Collectors.toSet());

        instances.stream()
                .filter(i -> TimeUtils.getElapsedTimeInDays(i.instanceCreateTime()) > ResourceAge.SEVEN_DAYS)
                .filter(i -> !busy.contains(i.replicationInstanceArn()))
                .forEach(i -> ruleResult.addIssueData(new IssueData(entityType, i.replicationInstanceIdentifier(), IssueCode.DMS_REPLICATION_INSTANCE_IDLE)));

        return ruleResult;
    }
}
