package com.cloudSavvy.aws.elasticache;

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
import java.util.HashSet;
import java.util.Set;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.elasticache.model.CacheCluster;

@AllArgsConstructor
public class ElastiCacheExtendedSupportRule implements AnalyzerRule {
    private final ElastiCacheAccessor elastiCacheAccessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.ElastiCache;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        Set<String> reported = new HashSet<>();
        for (CacheCluster cluster : elastiCacheAccessor.listAllCacheClusters()) {
            if (!"redis".equals(cluster.engine())
                    || !ExtendedSupport.endsSoon(endOfStandardSupport(cluster.engineVersion()), Instant.now())) {
                continue;
            }
            // Nodes of one replication group are reported once
            String name = cluster.replicationGroupId() != null ? cluster.replicationGroupId() : cluster.cacheClusterId();
            if (reported.add(name)) {
                ruleResult.addIssueData(new IssueData(EntityType.ELASTICACHE_REDIS_CLUSTER, name,
                        IssueCode.ELASTICACHE_REDIS_ON_EXTENDED_SUPPORT));
            }
        }

        return ruleResult;
    }

    // https://docs.aws.amazon.com/AmazonElastiCache/latest/dg/engine-versions.html
    static Instant endOfStandardSupport(String engineVersion) {
        if (engineVersion == null) {
            return null;
        }
        if (engineVersion.startsWith("4.") || engineVersion.startsWith("5.")) {
            return Instant.parse("2026-01-31T00:00:00Z");
        }
        return engineVersion.startsWith("6.") ? Instant.parse("2027-01-31T00:00:00Z") : null;
    }
}
