package com.cloudSavvy.aws.emr;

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
import software.amazon.awssdk.services.emr.model.ClusterState;
import software.amazon.awssdk.services.emr.model.ClusterSummary;

@AllArgsConstructor
public class EmrClusterRule implements AnalyzerRule {
    private final EmrAccessor emrAccessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    private final EntityType entityType = EntityType.EMR_CLUSTER;

    @Override
    public AWSService getAWSService() {
        return AWSService.EMR;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<ClusterSummary> clusters = emrAccessor.listActiveClusters();
        if (clusters.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, clusters.stream()
                .map(item -> new ResourceMetadata(item.id(), item.status().timeline().creationDateTime()))
                .collect(Collectors.toList())));

        for (ClusterSummary cluster : clusters) {
            if (cluster.status().state() != ClusterState.WAITING || TimeUtils.getElapsedTimeInDays(
                    cluster.status().timeline().creationDateTime()) < ResourceAge.ONE_DAY) {
                continue;
            }
            // IsIdle is 1 while no job runs: a daily minimum of 1 means idle for the whole day
            List<Double> idle = cloudWatchAccessor.searchDailyValues("AWS/ElasticMapReduce", List.of("JobFlowId"),
                    "IsIdle", Map.of("JobFlowId", cluster.id()), "Minimum");
            if (!idle.isEmpty() && idle.get(0) == 1) {
                ruleResult.addIssueData(new IssueData(entityType, cluster.id(), IssueCode.EMR_CLUSTER_IDLE));
            }
        }

        return ruleResult;
    }
}
