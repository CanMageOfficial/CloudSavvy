package com.cloudSavvy.aws.cloudtrail;

import lombok.AllArgsConstructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudtrail.CloudTrailClient;
import software.amazon.awssdk.services.cloudtrail.model.CloudTrailException;
import software.amazon.awssdk.services.cloudtrail.model.GetEventSelectorsResponse;
import software.amazon.awssdk.services.cloudtrail.model.Trail;

@AllArgsConstructor
public class CloudTrailAccessor {
    private final Function<Region, CloudTrailClient> clients;
    private final Region region;

    // Includes trails of other regions that record this one too
    public List<Trail> listTrails() {
        return new ArrayList<>(client(region.id()).describeTrails(request -> request.includeShadowTrails(true))
                .trailList());
    }

    // Whether the trail is logging and records management events. A trail that cannot be read, such as an
    // organization's, is taken to do both.
    public boolean recordsManagementEvents(Trail trail) {
        CloudTrailClient home = client(trail.homeRegion());
        try {
            if (!Boolean.TRUE.equals(home.getTrailStatus(request -> request.name(trail.trailARN())).isLogging())) {
                return false;
            }
            GetEventSelectorsResponse selectors =
                    home.getEventSelectors(request -> request.trailName(trail.trailARN()));
            return selectors.eventSelectors().stream()
                    .anyMatch(selector -> Boolean.TRUE.equals(selector.includeManagementEvents()))
                    || selectors.advancedEventSelectors().stream()
                    .flatMap(selector -> selector.fieldSelectors().stream())
                    .anyMatch(field -> "eventCategory".equals(field.field()) && field.equalsValue().contains("Management"));
        } catch (CloudTrailException e) {
            if (Boolean.TRUE.equals(trail.isOrganizationTrail())) {
                return true;
            }
            throw e;
        }
    }

    private final Map<String, CloudTrailClient> byRegion = new ConcurrentHashMap<>();

    private CloudTrailClient client(String regionId) {
        return byRegion.computeIfAbsent(regionId, id -> clients.apply(Region.of(id)));
    }
}
