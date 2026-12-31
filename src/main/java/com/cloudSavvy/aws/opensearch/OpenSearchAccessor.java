package com.cloudSavvy.aws.opensearch;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import com.cloudSavvy.utils.ExceptionUtils;
import lombok.AllArgsConstructor;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.opensearch.OpenSearchClient;
import software.amazon.awssdk.services.opensearchserverless.OpenSearchServerlessClient;
import software.amazon.awssdk.services.opensearchserverless.model.CollectionDetail;
import software.amazon.awssdk.services.opensearchserverless.model.ListCollectionsRequest;

@AllArgsConstructor
public class OpenSearchAccessor {
    private final OpenSearchClient client;
    private final OpenSearchServerlessClient serverlessClient;

    public List<String> listDomainNames() {
        return client.listDomainNames(request -> { }).domainNames().stream()
                .map(domain -> domain.domainName()).collect(Collectors.toList());
    }

    public String getEngineVersion(String domainName) {
        return client.describeDomain(request -> request.domainName(domainName)).domainStatus().engineVersion();
    }

    public List<CollectionDetail> listCollections() {
        List<String> ids = new ArrayList<>();
        try {
            serverlessClient.listCollectionsPaginator(ListCollectionsRequest.builder().build())
                    .forEach(page -> page.collectionSummaries().forEach(summary -> ids.add(summary.id())));
        } catch (SdkClientException e) {
            // Some regions have OpenSearch but no Serverless endpoint
            if (ExceptionUtils.isUnknownHost(e)) {
                return new ArrayList<>();
            }
            throw e;
        }

        List<CollectionDetail> collections = new ArrayList<>();
        // BatchGetCollection takes at most 100 ids
        for (int start = 0; start < ids.size(); start += 100) {
            List<String> batch = ids.subList(start, Math.min(start + 100, ids.size()));
            collections.addAll(serverlessClient.batchGetCollection(request -> request.ids(batch)).collectionDetails());
        }
        return collections;
    }
}
