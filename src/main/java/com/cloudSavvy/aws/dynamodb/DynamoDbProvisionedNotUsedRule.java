package com.cloudSavvy.aws.dynamodb;

import com.cloudSavvy.aws.cloudwatch.CloudWatchAccessor;
import com.cloudSavvy.aws.common.AWSService;
import com.cloudSavvy.aws.common.EntityType;
import com.cloudSavvy.aws.common.IssueCode;
import com.cloudSavvy.aws.common.ResourceAge;
import com.cloudSavvy.aws.rule.RuleContext;
import com.cloudSavvy.aws.rule.RuleResult;
import com.cloudSavvy.common.AnalyzerRule;
import com.cloudSavvy.common.IssueData;
import com.cloudSavvy.utils.TimeUtils;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndexDescription;
import software.amazon.awssdk.services.dynamodb.model.ProvisionedThroughputDescription;
import software.amazon.awssdk.services.dynamodb.model.TableDescription;

@AllArgsConstructor
public class DynamoDbProvisionedNotUsedRule implements AnalyzerRule {
    private final DynamoDbAccessor dynamoDbAccessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.DynamoDB;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<String> tableNames = ruleContext.getDynamoDbTableNames();
        if (tableNames == null) {
            return ruleResult;
        }
        for (String tableName : tableNames) {
            TableDescription table = dynamoDbAccessor.getTableDescription(tableName);
            if (isProvisioned(table) && isOldEnough(table) && !isUsed(table)) {
                ruleResult.addIssueData(new IssueData(EntityType.DynamoDB_TABLE, tableName,
                        IssueCode.TABLE_PROVISIONED_CAPACITY_NOT_USED));
            }
        }

        return ruleResult;
    }

    private boolean isProvisioned(TableDescription table) {
        ProvisionedThroughputDescription capacity = table.provisionedThroughput();
        boolean provisioned = table.billingModeSummary() == null
                || table.billingModeSummary().billingMode() == BillingMode.PROVISIONED;
        // A capacity of 1 and 1 costs cents, as for the auto scaling checks
        return provisioned && capacity != null
                && (capacity.readCapacityUnits() > 1 || capacity.writeCapacityUnits() > 1);
    }

    private boolean isOldEnough(TableDescription table) {
        return table.creationDateTime() != null
                && TimeUtils.getElapsedTimeInDays(table.creationDateTime()) > ResourceAge.TWO_WEEKS;
    }

    private boolean isUsed(TableDescription table) {
        Map<String, String> filter = Map.of("TableName", table.tableName());
        if (consumed(List.of("TableName"), filter) > 0) {
            return true;
        }
        // Reads of an index are counted apart from its table's
        for (GlobalSecondaryIndexDescription index : table.globalSecondaryIndexes()) {
            if (consumed(List.of("TableName", "GlobalSecondaryIndexName"),
                    Map.of("TableName", table.tableName(), "GlobalSecondaryIndexName", index.indexName())) > 0) {
                return true;
            }
        }
        return false;
    }

    private double consumed(List<String> dimensions, Map<String, String> filter) {
        double total = 0;
        for (String metric : List.of("ConsumedReadCapacityUnits", "ConsumedWriteCapacityUnits")) {
            total += cloudWatchAccessor.searchDailyValues("AWS/DynamoDB", dimensions, metric, filter, "Sum")
                    .stream().mapToDouble(Double::doubleValue).sum();
        }
        return total;
    }
}
