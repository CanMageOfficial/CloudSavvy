package com.cloudSavvy.aws.kms;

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
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.kms.model.KeyMetadata;
import software.amazon.awssdk.services.kms.model.KeyState;

@AllArgsConstructor
public class KmsKeyRule implements AnalyzerRule {
    private final KmsAccessor kmsAccessor;

    private final EntityType entityType = EntityType.KMS_KEY;

    @Override
    public AWSService getAWSService() {
        return AWSService.KMS;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<KeyMetadata> keys = kmsAccessor.listCustomerKeys();
        if (keys.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, keys.stream()
                .map(item -> new ResourceMetadata(item.keyId(), item.creationDate()))
                .collect(Collectors.toList())));

        for (KeyMetadata key : keys) {
            if (TimeUtils.getElapsedTimeInDays(key.creationDate()) <= ResourceAge.THREE_MONTHS) {
                continue;
            }
            if (key.keyState() == KeyState.DISABLED) {
                ruleResult.addIssueData(new IssueData(entityType, key.keyId(), IssueCode.KMS_KEY_DISABLED));
            } else if (key.keyState() == KeyState.ENABLED && kmsAccessor.isUnused(key.keyId())) {
                ruleResult.addIssueData(new IssueData(entityType, key.keyId(), IssueCode.KMS_KEY_NOT_USED));
            }
        }

        return ruleResult;
    }
}
