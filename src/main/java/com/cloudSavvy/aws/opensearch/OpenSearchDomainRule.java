package com.cloudSavvy.aws.opensearch;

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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;

@AllArgsConstructor
public class OpenSearchDomainRule implements AnalyzerRule {
    private final OpenSearchAccessor openSearchAccessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    private final EntityType entityType = EntityType.OPENSEARCH_DOMAIN;

    @Override
    public AWSService getAWSService() {
        return AWSService.OpenSearch;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<String> domains = openSearchAccessor.listDomainNames();
        if (domains.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, domains.stream()
                .map(item -> new ResourceMetadata(item, null))
                .collect(Collectors.toList())));

        for (String domain : domains) {
            List<Double> searches = values("SearchRate", domain);
            // More than a week of data shows that the domain is not new
            if (searches.size() <= ResourceAge.SEVEN_DAYS) {
                continue;
            }
            double requests = searches.stream().mapToDouble(Double::doubleValue).sum()
                    + values("IndexingRate", domain).stream().mapToDouble(Double::doubleValue).sum();
            if (requests == 0) {
                ruleResult.addIssueData(new IssueData(entityType, domain, IssueCode.OPENSEARCH_DOMAIN_NOT_USED));
            }
        }

        return ruleResult;
    }

    private List<Double> values(String metricName, String domain) {
        return cloudWatchAccessor.searchDailyValues("AWS/ES", List.of("DomainName", "ClientId"), metricName,
                Map.of("DomainName", domain), "Sum");
    }
}
