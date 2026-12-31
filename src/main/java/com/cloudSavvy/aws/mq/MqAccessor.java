package com.cloudSavvy.aws.mq;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.mq.MqClient;
import software.amazon.awssdk.services.mq.model.BrokerSummary;
import software.amazon.awssdk.services.mq.model.ListBrokersRequest;

@AllArgsConstructor
public class MqAccessor {
    private final MqClient client;

    public List<BrokerSummary> listBrokers() {
        List<BrokerSummary> brokers = new ArrayList<>();
        client.listBrokersPaginator(ListBrokersRequest.builder().build())
                .forEach(page -> brokers.addAll(page.brokerSummaries()));
        return brokers;
    }
}
