package com.cloudSavvy.aws.ec2;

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
import software.amazon.awssdk.services.ec2.model.CapacityReservation;

@AllArgsConstructor
public class CapacityReservationRule implements AnalyzerRule {
    private final EC2Accessor ec2Accessor;

    @Override
    public AWSService getAWSService() {
        return AWSService.EC2;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<CapacityReservation> reservations = ec2Accessor.listActiveCapacityReservations();
        EntityType entityType = EntityType.CAPACITY_RESERVATION;
        ruleResult.addServiceData(new ServiceData(entityType, reservations.stream()
                .map(item -> new ResourceMetadata(item.capacityReservationId(), null))
                .collect(Collectors.toList())));
        for (CapacityReservation reservation : reservations) {
            if (reservation.availableInstanceCount() != null && reservation.availableInstanceCount() > 0
                    && reservation.createDate() != null
                    && TimeUtils.getElapsedTimeInDays(reservation.createDate()) > ResourceAge.SEVEN_DAYS) {
                ruleResult.addIssueData(new IssueData(entityType, reservation.capacityReservationId(),
                        IssueCode.EC2_CAPACITY_RESERVATION_NOT_USED));
            }
        }

        return ruleResult;
    }
}
