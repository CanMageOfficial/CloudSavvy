package com.cloudSavvy.aws.ecr;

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
import software.amazon.awssdk.services.ecr.model.ImageDetail;
import software.amazon.awssdk.services.ecr.model.Repository;

@AllArgsConstructor
public class EcrLifecyclePolicyRule implements AnalyzerRule {
    private final EcrAccessor ecrAccessor;

    private final EntityType entityType = EntityType.ECR_REPOSITORY;

    @Override
    public AWSService getAWSService() {
        return AWSService.ECR;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        // CDK asset repositories are included: they get a new image on every deployment
        for (Repository repository : ecrAccessor.listRepositories()) {
            String name = repository.repositoryName();
            if (ecrAccessor.hasLifecyclePolicy(name)) {
                continue;
            }
            // A single or only recent images are not piling up
            List<ImageDetail> images = ecrAccessor.listAllImages(name);
            boolean hasOldImage = images.stream().anyMatch(image -> image.imagePushedAt() != null
                    && TimeUtils.getElapsedTimeInDays(image.imagePushedAt()) > ResourceAge.THREE_MONTHS);
            if (images.size() > 1 && hasOldImage) {
                ruleResult.addIssueData(new IssueData(entityType, name,
                        IssueCode.ECR_REPOSITORY_HAS_NO_LIFECYCLE_POLICY));
            }
        }

        return ruleResult;
    }
}
