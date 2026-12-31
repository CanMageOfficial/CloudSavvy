package com.cloudSavvy.aws.dms;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.services.databasemigration.DatabaseMigrationClient;
import software.amazon.awssdk.services.databasemigration.model.DescribeReplicationInstancesRequest;
import software.amazon.awssdk.services.databasemigration.model.DescribeReplicationTasksRequest;
import software.amazon.awssdk.services.databasemigration.model.ReplicationInstance;
import software.amazon.awssdk.services.databasemigration.model.ReplicationTask;

@AllArgsConstructor
public class DmsAccessor {
    private final DatabaseMigrationClient client;

    public List<ReplicationInstance> listReplicationInstances() {
        List<ReplicationInstance> instances = new ArrayList<>();
        client.describeReplicationInstancesPaginator(DescribeReplicationInstancesRequest.builder().build())
                .forEach(page -> instances.addAll(page.replicationInstances()));
        return instances;
    }

    public List<ReplicationTask> listReplicationTasks() {
        List<ReplicationTask> tasks = new ArrayList<>();
        client.describeReplicationTasksPaginator(DescribeReplicationTasksRequest.builder().build())
                .forEach(page -> tasks.addAll(page.replicationTasks()));
        return tasks;
    }
}
