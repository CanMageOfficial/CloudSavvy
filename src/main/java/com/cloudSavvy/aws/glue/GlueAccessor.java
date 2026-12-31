package com.cloudSavvy.aws.glue;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.services.glue.GlueClient;
import software.amazon.awssdk.services.glue.model.ListSessionsRequest;
import software.amazon.awssdk.services.glue.model.ListSessionsResponse;
import software.amazon.awssdk.services.glue.model.Session;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@AllArgsConstructor
public class GlueAccessor {
    private GlueClient glueClient;

    public List<Session> listSessions() {
        List<Session> sessions = new ArrayList<>();

        ListSessionsRequest request = ListSessionsRequest.builder().build();
        for (ListSessionsResponse response : glueClient.listSessionsPaginator(request)) {
            sessions.addAll(response.sessions());
        }
        return sessions;
    }
}
