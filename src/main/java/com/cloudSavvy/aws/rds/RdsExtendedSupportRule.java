package com.cloudSavvy.aws.rds;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.rds.model.DBCluster;
import software.amazon.awssdk.services.rds.model.DBInstance;

@AllArgsConstructor
public class RdsExtendedSupportRule implements AnalyzerRule {
    private final RDSAccessor rdsAccessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.RDS;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        // End of standard support by major version, per engine
        Map<String, Map<String, Instant>> endDates = new HashMap<>();
        for (DBInstance instance : rdsAccessor.listNonClusterDBInstances()) {
            if (isExtended(endDates, instance.engine(), instance.engineVersion(), instance.engineLifecycleSupport())) {
                ruleResult.addIssueData(new IssueData(EntityType.RDS_DB_INSTANCE, instance.dbInstanceIdentifier(),
                        IssueCode.RDS_DB_INSTANCE_ON_EXTENDED_SUPPORT));
            }
        }
        for (DBCluster cluster : rdsAccessor.listDBClusters()) {
            if (isExtended(endDates, cluster.engine(), cluster.engineVersion(), cluster.engineLifecycleSupport())) {
                ruleResult.addIssueData(new IssueData(EntityType.RDS_DB_CLUSTER, cluster.dbClusterIdentifier(),
                        IssueCode.RDS_DB_CLUSTER_ON_EXTENDED_SUPPORT));
            }
        }

        return ruleResult;
    }

    private boolean isExtended(Map<String, Map<String, Instant>> endDates, String engine, String version,
                               String lifecycleSupport) {
        // With Extended Support disabled, AWS upgrades the database instead of charging for it
        if (!ENGINES.contains(engine) || version == null
                || "open-source-rds-extended-support-disabled".equals(lifecycleSupport)) {
            return false;
        }
        return endDates.computeIfAbsent(engine, rdsAccessor::getStandardSupportEndDates).entrySet().stream()
                .filter(major -> version.equals(major.getKey()) || version.startsWith(major.getKey() + "."))
                .anyMatch(major -> ExtendedSupport.endsSoon(major.getValue(), Instant.now()));
    }

    // The engines that have Extended Support. The same calls also list DocumentDB and Neptune.
    private static final Set<String> ENGINES = Set.of("mysql", "postgres", "aurora-mysql", "aurora-postgresql");
}
