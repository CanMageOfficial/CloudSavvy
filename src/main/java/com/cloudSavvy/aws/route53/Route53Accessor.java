package com.cloudSavvy.aws.route53;

import lombok.AllArgsConstructor;
import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.services.route53.Route53Client;
import software.amazon.awssdk.services.route53.model.HostedZone;

@AllArgsConstructor
public class Route53Accessor {
    private final Route53Client client;

    public List<HostedZone> listHostedZones() {
        List<HostedZone> zones = new ArrayList<>();
        client.listHostedZonesPaginator().forEach(page -> zones.addAll(page.hostedZones()));
        return zones;
    }
}
