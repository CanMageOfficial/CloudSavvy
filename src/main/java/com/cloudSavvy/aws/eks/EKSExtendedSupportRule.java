package com.cloudSavvy.aws.eks;

import com.cloudSavvy.aws.common.AWSService;
import com.cloudSavvy.aws.common.EntityType;
import com.cloudSavvy.aws.common.ExtendedSupport;
import com.cloudSavvy.aws.common.IssueCode;
import com.cloudSavvy.aws.common.ResourceAge;
import com.cloudSavvy.aws.rule.RuleContext;
import com.cloudSavvy.aws.rule.RuleResult;
import com.cloudSavvy.common.AnalyzerRule;
import com.cloudSavvy.common.IssueData;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.eks.model.Cluster;

@AllArgsConstructor
public class EKSExtendedSupportRule implements AnalyzerRule {
    private final EKSAccessor eksAccessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.EKS;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<String> clusterNames = eksAccessor.listClusters();
        if (clusterNames.isEmpty()) {
            return ruleResult;
        }
        Map<String, Instant> endDates = eksAccessor.getStandardSupportEndDates();
        for (String name : clusterNames) {
            Cluster cluster = eksAccessor.getCluster(name);
            // With the STANDARD policy, AWS upgrades the cluster instead of charging for it
            boolean upgradedByAws = cluster.upgradePolicy() != null
                    && "STANDARD".equals(cluster.upgradePolicy().supportTypeAsString());
            if (!upgradedByAws && ExtendedSupport.endsSoon(endDates.get(cluster.version()), Instant.now())) {
                ruleResult.addIssueData(new IssueData(EntityType.EKS_CLUSTER, name,
                        IssueCode.EKS_CLUSTER_ON_EXTENDED_SUPPORT));
            }
        }

        return ruleResult;
    }
}
