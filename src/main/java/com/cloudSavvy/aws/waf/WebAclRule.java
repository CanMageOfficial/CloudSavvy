package com.cloudSavvy.aws.waf;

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
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.wafv2.model.Scope;
import software.amazon.awssdk.services.wafv2.model.WebACLSummary;

@AllArgsConstructor
public class WebAclRule implements AnalyzerRule {
    private final WafAccessor wafAccessor;
    private final Region region;

    @Override
    public AWSService getAWSService() {
        return AWSService.WAF;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<WebACLSummary> regional = wafAccessor.listWebAcls(Scope.REGIONAL);
        // Web ACLs of CloudFront are kept in us-east-1 only
        List<WebACLSummary> global = Region.US_EAST_1.equals(region)
                ? wafAccessor.listWebAcls(Scope.CLOUDFRONT) : List.of();
        List<WebACLSummary> all = new ArrayList<>(regional);
        all.addAll(global);
        ruleResult.addServiceData(new ServiceData(EntityType.WAF_WEB_ACL, all.stream()
                .map(item -> new ResourceMetadata(item.name(), null))
                .collect(Collectors.toList())));
        regional.stream()
                .filter(acl -> !wafAccessor.isAttachedToRegionalResource(acl.arn()))
                .forEach(acl -> report(ruleResult, acl));
        global.stream()
                .filter(acl -> !wafAccessor.isAttachedToDistribution(acl.arn()))
                .forEach(acl -> report(ruleResult, acl));

        return ruleResult;
    }

    private void report(RuleResult ruleResult, WebACLSummary acl) {
        ruleResult.addIssueData(new IssueData(EntityType.WAF_WEB_ACL, acl.name(), IssueCode.WAF_WEB_ACL_NOT_USED));
    }
}
