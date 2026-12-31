package com.cloudSavvy.aws.msk;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.kafka.KafkaClient;
import software.amazon.awssdk.services.kafka.model.Cluster;
import software.amazon.awssdk.services.kafka.model.ListClustersV2Request;

@AllArgsConstructor
public class MskAccessor {
    private final KafkaClient client;

    public List<Cluster> listClusters() {
        List<Cluster> clusters = new ArrayList<>();
        client.listClustersV2Paginator(ListClustersV2Request.builder().build())
                .forEach(page -> clusters.addAll(page.clusterInfoList()));
        return clusters;
    }
}
