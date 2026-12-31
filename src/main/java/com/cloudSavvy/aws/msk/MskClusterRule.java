package com.cloudSavvy.aws.msk;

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
import software.amazon.awssdk.services.kafka.model.Cluster;
import software.amazon.awssdk.services.kafka.model.ClusterType;

@AllArgsConstructor
public class MskClusterRule implements AnalyzerRule {
    private final MskAccessor mskAccessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    private final EntityType entityType = EntityType.MSK_CLUSTER;

    @Override
    public AWSService getAWSService() {
        return AWSService.MSK;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<Cluster> clusters = mskAccessor.listClusters();
        if (clusters.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, clusters.stream()
                .map(item -> new ResourceMetadata(item.clusterName(), item.creationTime()))
                .collect(Collectors.toList())));

        clusters.stream()
                .filter(c -> TimeUtils.getElapsedTimeInDays(c.creationTime()) > ResourceAge.TWO_WEEKS)
                .filter(c -> bytes("BytesInPerSec", c) + bytes("BytesOutPerSec", c) == 0)
                .forEach(c -> ruleResult.addIssueData(new IssueData(entityType, c.clusterName(), IssueCode.MSK_CLUSTER_NOT_USED)));

        return ruleResult;
    }

    private double bytes(String metricName, Cluster cluster) {
        List<String> dimensions = cluster.clusterType() == ClusterType.SERVERLESS
                ? List.of("Cluster Name", "Topic") : List.of("Cluster Name", "Broker ID", "Topic");
        return cloudWatchAccessor.searchDailyValues("AWS/Kafka", dimensions, metricName,
                        Map.of("Cluster Name", cluster.clusterName()), "Sum")
                .stream().mapToDouble(Double::doubleValue).sum();
    }
}
