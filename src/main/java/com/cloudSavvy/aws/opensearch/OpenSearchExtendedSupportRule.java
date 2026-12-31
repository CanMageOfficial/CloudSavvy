package com.cloudSavvy.aws.opensearch;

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
import java.util.Set;
import lombok.AllArgsConstructor;

@AllArgsConstructor
public class OpenSearchExtendedSupportRule implements AnalyzerRule {
    private final OpenSearchAccessor openSearchAccessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.OpenSearch;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        for (String name : openSearchAccessor.listDomainNames()) {
            Instant end = endOfStandardSupport(openSearchAccessor.getEngineVersion(name));
            if (ExtendedSupport.endsSoon(end, Instant.now())) {
                ruleResult.addIssueData(new IssueData(EntityType.OPENSEARCH_DOMAIN, name,
                        IssueCode.OPENSEARCH_DOMAIN_ON_EXTENDED_SUPPORT));
            }
        }

        return ruleResult;
    }

    // https://docs.aws.amazon.com/opensearch-service/latest/developerguide/what-is.html
    private static final Set<String> SUPPORTED_UNTIL_2027 = Set.of("Elasticsearch_6.8", "Elasticsearch_7.9",
            "Elasticsearch_7.10", "OpenSearch_1.3", "OpenSearch_2.11", "OpenSearch_2.13", "OpenSearch_2.15",
            "OpenSearch_2.17", "OpenSearch_2.19");

    // Null for OpenSearch 3 and later, which have no end date yet
    static Instant endOfStandardSupport(String engineVersion) {
        if (engineVersion == null) {
            return null;
        }
        if (SUPPORTED_UNTIL_2027.contains(engineVersion)) {
            return Instant.parse("2027-11-07T00:00:00Z");
        }
        boolean old = engineVersion.startsWith("Elasticsearch_") || engineVersion.startsWith("OpenSearch_1.")
                || engineVersion.startsWith("OpenSearch_2.");
        return old ? Instant.parse("2025-11-07T00:00:00Z") : null;
    }
}
