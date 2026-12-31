package com.cloudSavvy.aws.glue;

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
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.glue.model.Session;
import software.amazon.awssdk.services.glue.model.SessionStatus;
import software.amazon.awssdk.utils.CollectionUtils;

import java.util.List;
import java.util.stream.Collectors;

@AllArgsConstructor
public class GlueInteractiveSessionRule implements AnalyzerRule {
    private GlueAccessor glueAccessor;

    private final EntityType entityType = EntityType.GLUE_INTERACTIVE_SESSION;

    @Override
    public AWSService getAWSService() {
        return AWSService.GLUE;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<Session> sessions = glueAccessor.listSessions();
        if (CollectionUtils.isNullOrEmpty(sessions)) {
            return ruleResult;
        }

        ruleResult.addServiceData(new ServiceData(entityType, sessions.stream()
                .map(session -> new ResourceMetadata(session.id(), session.createdOn()))
                .collect(Collectors.toList())));

        // An open session is billed until it is stopped or reaches its idle timeout, even when nothing runs in it
        sessions.stream()
                .filter(session -> session.status() == SessionStatus.READY)
                .filter(session -> TimeUtils.getElapsedTimeInDays(session.createdOn()) >= ResourceAge.ONE_DAY)
                .forEach(session -> ruleResult.addIssueData(new IssueData(entityType, session.id(),
                        IssueCode.GLUE_INTERACTIVE_SESSION_LEFT_OPEN)));

        return ruleResult;
    }
}
