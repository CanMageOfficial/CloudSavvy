package com.cloudSavvy.aws.emr;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.emr.EmrClient;
import software.amazon.awssdk.services.emr.model.ClusterState;
import software.amazon.awssdk.services.emr.model.ClusterSummary;
import software.amazon.awssdk.services.emr.model.ListClustersRequest;

@AllArgsConstructor
public class EmrAccessor {
    private final EmrClient client;

    public List<ClusterSummary> listActiveClusters() {
        List<ClusterSummary> clusters = new ArrayList<>();
        ListClustersRequest request = ListClustersRequest.builder()
                .clusterStates(ClusterState.STARTING, ClusterState.BOOTSTRAPPING, ClusterState.RUNNING,
                        ClusterState.WAITING)
                .build();
        client.listClustersPaginator(request).forEach(page -> clusters.addAll(page.clusters()));
        return clusters;
    }
}
