package com.cloudSavvy.aws.globalaccelerator;

import lombok.AllArgsConstructor;
import java.util.ArrayList;
import java.util.List;
import software.amazon.awssdk.services.globalaccelerator.GlobalAcceleratorClient;
import software.amazon.awssdk.services.globalaccelerator.model.Accelerator;

@AllArgsConstructor
public class GlobalAcceleratorAccessor {
    private final GlobalAcceleratorClient client;

    public List<Accelerator> listAccelerators() {
        List<Accelerator> accelerators = new ArrayList<>();
        client.listAcceleratorsPaginator(request -> { }).forEach(page -> accelerators.addAll(page.accelerators()));
        return accelerators;
    }
}
