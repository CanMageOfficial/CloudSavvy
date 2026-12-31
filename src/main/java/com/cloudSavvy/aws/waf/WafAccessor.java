package com.cloudSavvy.aws.waf;

import lombok.AllArgsConstructor;
import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.services.cloudfront.CloudFrontClient;
import software.amazon.awssdk.services.wafv2.Wafv2Client;
import software.amazon.awssdk.services.wafv2.model.ResourceType;
import software.amazon.awssdk.services.wafv2.model.Scope;
import software.amazon.awssdk.services.wafv2.model.WafInvalidParameterException;
import software.amazon.awssdk.services.wafv2.model.WebACLSummary;
import software.amazon.awssdk.services.wafv2.model.ListWebAcLsResponse;

@AllArgsConstructor
public class WafAccessor {
    private final Wafv2Client client;
    private final CloudFrontClient cloudFrontClient;

    public List<WebACLSummary> listWebAcls(Scope scope) {
        List<WebACLSummary> webAcls = new ArrayList<>();
        String marker = null;
        do {
            String from = marker;
            ListWebAcLsResponse response = client.listWebACLs(request -> request.scope(scope).nextMarker(from));
            webAcls.addAll(response.webACLs());
            marker = response.webACLs().isEmpty() ? null : response.nextMarker();
        } while (marker != null);
        return webAcls;
    }

    public boolean isAttachedToRegionalResource(String webAclArn) {
        // The API answers for one type of resource at a time
        for (ResourceType type : ResourceType.knownValues()) {
            try {
                if (!client.listResourcesForWebACL(request -> request.webACLArn(webAclArn).resourceType(type))
                        .resourceArns().isEmpty()) {
                    return true;
                }
            } catch (WafInvalidParameterException e) {
                // Not every type exists in every region
            }
        }
        return false;
    }

    public boolean isAttachedToDistribution(String webAclArn) {
        return !cloudFrontClient.listDistributionsByWebACLId(request -> request.webACLId(webAclArn))
                .distributionList().items().isEmpty();
    }
}
