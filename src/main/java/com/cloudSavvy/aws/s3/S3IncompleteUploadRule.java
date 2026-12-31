package com.cloudSavvy.aws.s3;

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
import lombok.AllArgsConstructor;

@AllArgsConstructor
public class S3IncompleteUploadRule implements AnalyzerRule {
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
                .filter(bucket -> s3Accessor.listMultipartUploads(bucket).stream().anyMatch(upload ->
                        TimeUtils.getElapsedTimeInDays(upload.initiated()) > ResourceAge.SEVEN_DAYS))
                .forEach(bucket -> ruleResult.addIssueData(new IssueData(entityType, bucket, IssueCode.S3_BUCKET_HAS_INCOMPLETE_UPLOADS)));

        return ruleResult;
    }
}
