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
import com.cloudSavvy.utils.TimeUtils;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.opensearchserverless.model.CollectionDetail;

@AllArgsConstructor
public class OpenSearchCollectionRule implements AnalyzerRule {
    private final OpenSearchAccessor openSearchAccessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    private final EntityType entityType = EntityType.OPENSEARCH_COLLECTION;

    @Override
    public AWSService getAWSService() {
        return AWSService.OpenSearch;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<CollectionDetail> collections = openSearchAccessor.listCollections();
        if (collections.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, collections.stream()
                .map(item -> new ResourceMetadata(item.name(), Instant.ofEpochMilli(item.createdDate())))
                .collect(Collectors.toList())));

        collections.stream()
                .filter(c -> TimeUtils.getElapsedTimeInDays(Instant.ofEpochMilli(c.createdDate())) > ResourceAge.TWO_WEEKS)
                .filter(c -> requests("SearchRequestRate", c) + requests("IngestionRequestRate", c) == 0)
                .forEach(c -> ruleResult.addIssueData(new IssueData(entityType, c.name(), IssueCode.OPENSEARCH_COLLECTION_NOT_USED)));

        return ruleResult;
    }

    private double requests(String metricName, CollectionDetail collection) {
        return cloudWatchAccessor.searchDailyValues("AWS/AOSS",
                        List.of("ClientId", "CollectionId", "CollectionName"), metricName,
                        Map.of("CollectionId", collection.id()), "Maximum")
                .stream().mapToDouble(Double::doubleValue).sum();
    }
}
