package com.cloudSavvy.aws.networkfirewall;

import lombok.AllArgsConstructor;
import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.services.networkfirewall.NetworkFirewallClient;

@AllArgsConstructor
public class NetworkFirewallAccessor {
    private final NetworkFirewallClient client;

    public List<String> listFirewallNames() {
        List<String> names = new ArrayList<>();
        client.listFirewallsPaginator(request -> { }).forEach(page ->
                page.firewalls().forEach(firewall -> names.add(firewall.firewallName())));
        return names;
    }
}
