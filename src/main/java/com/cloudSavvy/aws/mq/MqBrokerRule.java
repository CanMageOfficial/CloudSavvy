package com.cloudSavvy.aws.mq;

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
import software.amazon.awssdk.services.mq.model.BrokerSummary;
import software.amazon.awssdk.services.mq.model.EngineType;

@AllArgsConstructor
public class MqBrokerRule implements AnalyzerRule {
    private final MqAccessor mqAccessor;
    private final CloudWatchAccessor cloudWatchAccessor;

    private final EntityType entityType = EntityType.MQ_BROKER;

    @Override
    public AWSService getAWSService() {
        return AWSService.MQ;
    }

    @Override
    public RuleResult call(RuleContext ruleContext) {
        RuleResult ruleResult = new RuleResult();
        List<BrokerSummary> brokers = mqAccessor.listBrokers();
        if (brokers.isEmpty()) {
            return ruleResult;
        }
        ruleResult.addServiceData(new ServiceData(entityType, brokers.stream()
                .map(item -> new ResourceMetadata(item.brokerName(), item.created()))
                .collect(Collectors.toList())));

        for (BrokerSummary broker : brokers) {
            if (TimeUtils.getElapsedTimeInDays(broker.created()) <= ResourceAge.TWO_WEEKS) {
                continue;
            }
            // ActiveMQ reports one broker per instance (name-1, name-2); RabbitMQ reports the broker itself
            boolean isRabbit = broker.engineType() == EngineType.RABBITMQ;
            List<String> names = isRabbit ? List.of(broker.brokerName())
                    : List.of(broker.brokerName() + "-1", broker.brokerName() + "-2");
            List<String> metrics = isRabbit ? List.of("ConsumerCount", "PublishRate")
                    : List.of("TotalConsumerCount", "TotalProducerCount");
            List<Double> values = names.stream()
                    .flatMap(name -> metrics.stream().flatMap(metric -> cloudWatchAccessor.searchDailyValues(
                            "AWS/AmazonMQ", List.of("Broker"), metric, Map.of("Broker", name), "Maximum").stream()))
                    .collect(Collectors.toList());
            if (!values.isEmpty() && values.stream().allMatch(value -> value == 0)) {
                ruleResult.addIssueData(new IssueData(entityType, broker.brokerName(), IssueCode.MQ_BROKER_NOT_USED));
            }
        }

        return ruleResult;
    }
}
