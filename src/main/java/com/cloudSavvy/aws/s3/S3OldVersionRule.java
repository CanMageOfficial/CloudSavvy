package com.cloudSavvy.aws.s3;

import com.cloudSavvy.aws.common.AWSService;
import com.cloudSavvy.aws.common.EntityType;
import com.cloudSavvy.aws.common.IssueCode;
import com.cloudSavvy.aws.rule.RuleContext;
import com.cloudSavvy.aws.rule.RuleResult;
import com.cloudSavvy.common.AnalyzerRule;
import com.cloudSavvy.common.IssueData;
import java.util.List;
import lombok.AllArgsConstructor;

@AllArgsConstructor
public class S3OldVersionRule implements AnalyzerRule {
    // Less than 100 MB costs too little to be worth a finding
    private static final long MIN_OLD_VERSION_BYTES = 100L << 20;

    private final S3Accessor s3Accessor;

    private final EntityType entityType = EntityType.S3_BUCKET;

    @Override
    public AWSService getAWSService() {
        return AWSService.S3;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<String> buckets = ruleContext.getLocalBuckets();
        if (buckets == null) {
            return ruleResult;
        }

        buckets.parallelStream()
                .filter(bucket -> s3Accessor.isVersioned(bucket) && !s3Accessor.expiresOldVersions(bucket)
                        && s3Accessor.oldVersionBytes(bucket) >= MIN_OLD_VERSION_BYTES)
                .forEach(bucket -> ruleResult.addIssueData(new IssueData(entityType, bucket,
                        IssueCode.S3_BUCKET_KEEPS_OLD_VERSIONS)));

        return ruleResult;
    }
}
