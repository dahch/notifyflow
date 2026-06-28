package com.notifyflow.api.infrastructure.inbound;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class InboundAdapterRegistry {

    private final Map<String, InboundWebhookAdapter> adapters;

    public InboundAdapterRegistry(List<InboundWebhookAdapter> adapterList) {
        this.adapters = adapterList.stream()
                .collect(Collectors.toMap(InboundWebhookAdapter::platform, a -> a));
    }

    public InboundWebhookAdapter get(String platform) {
        return Optional.ofNullable(adapters.get(platform))
                .orElseThrow(() -> new UnsupportedPlatformException(platform));
    }
}
