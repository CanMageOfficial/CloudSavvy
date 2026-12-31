package com.cloudSavvy.aws.globalaccelerator;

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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.globalaccelerator.model.Accelerator;

@AllArgsConstructor
public class GlobalAcceleratorRule implements AnalyzerRule {
    private final GlobalAcceleratorAccessor globalAcceleratorAccessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.GLOBAL_ACCELERATOR;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<Accelerator> accelerators = globalAcceleratorAccessor.listAccelerators();
        ruleResult.addServiceData(new ServiceData(EntityType.GLOBAL_ACCELERATOR, accelerators.stream()
                .map(item -> new ResourceMetadata(item.name(), null))
                .collect(Collectors.toList())));
        for (Accelerator accelerator : accelerators) {
            if (accelerator.createdTime() == null
                    || TimeUtils.getElapsedTimeInDays(accelerator.createdTime()) <= ResourceAge.TWO_WEEKS) {
                continue;
            }
            // A disabled accelerator is billed by the hour all the same
            if (!Boolean.TRUE.equals(accelerator.enabled()) || bytes(accelerator) == 0) {
                ruleResult.addIssueData(new IssueData(EntityType.GLOBAL_ACCELERATOR, accelerator.name(),
                        IssueCode.GLOBAL_ACCELERATOR_NOT_USED));
            }
        }

        return ruleResult;
    }

    private double bytes(Accelerator accelerator) {
        // The metrics name an accelerator by the last part of its ARN
        String id = accelerator.acceleratorArn().substring(accelerator.acceleratorArn().lastIndexOf('/') + 1);
        return cloudWatchAccessor.searchDailyValues("AWS/GlobalAccelerator", List.of("Accelerator"),
                        "ProcessedBytesIn", Map.of("Accelerator", id), "Sum")
                .stream().mapToDouble(Double::doubleValue).sum();
    }
}
