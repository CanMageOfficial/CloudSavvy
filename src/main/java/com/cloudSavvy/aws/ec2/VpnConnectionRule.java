package com.cloudSavvy.aws.ec2;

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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.ec2.model.VpnConnection;

@AllArgsConstructor
public class VpnConnectionRule implements AnalyzerRule {
    private final EC2Accessor ec2Accessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    private final EntityType entityType = EntityType.VPN_CONNECTION;

    @Override
    public AWSService getAWSService() {
        return AWSService.VPC;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<VpnConnection> connections = ec2Accessor.listVpnConnections();
        if (connections.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, connections.stream()
                .map(item -> new ResourceMetadata(item.vpnConnectionId(), null))
                .collect(Collectors.toList())));

        for (VpnConnection connection : connections) {
            Map<String, String> filter = Map.of("VpnId", connection.vpnConnectionId());
            // The API gives no creation date, so a week of tunnel state shows that the connection is not new
            if (values("TunnelState", filter).size() <= ResourceAge.SEVEN_DAYS) {
                continue;
            }
            double bytes = Stream.concat(values("TunnelDataIn", filter).stream(),
                    values("TunnelDataOut", filter).stream()).mapToDouble(Double::doubleValue).sum();
            if (bytes == 0) {
                ruleResult.addIssueData(new IssueData(entityType, connection.vpnConnectionId(), IssueCode.VPN_CONNECTION_NOT_USED));
            }
        }

        return ruleResult;
    }

    private List<Double> values(String metricName, Map<String, String> filter) {
        return cloudWatchAccessor.searchDailyValues("AWS/VPN", List.of("VpnId"), metricName, filter, "Sum");
    }
}
