package com.cloudSavvy.aws.cloudwatch;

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
import software.amazon.awssdk.services.cloudwatch.model.MetricAlarm;

@AllArgsConstructor
public class CloudWatchAlarmRule implements AnalyzerRule {
    private final CloudWatchAccessor cloudWatchAccessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.CloudWatch;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<MetricAlarm> alarms = cloudWatchAccessor.listAlarmsWithoutData();
        for (MetricAlarm alarm : alarms) {
            // Alarms that AWS keeps for auto scaling are often without data, as are metric math alarms' parts
            if (alarm.alarmName().startsWith("TargetTracking-") || alarm.metricName() == null
                    || alarm.stateUpdatedTimestamp() == null
                    || TimeUtils.getElapsedTimeInDays(alarm.stateUpdatedTimestamp()) <= ResourceAge.THIRTY_DAYS
                    || cloudWatchAccessor.hasRecentData(alarm)) {
                continue;
            }
            ruleResult.addIssueData(new IssueData(EntityType.CLOUDWATCH_ALARM, alarm.alarmName(),
                    IssueCode.CLOUDWATCH_ALARM_HAS_NO_DATA));
        }

        return ruleResult;
    }
}
