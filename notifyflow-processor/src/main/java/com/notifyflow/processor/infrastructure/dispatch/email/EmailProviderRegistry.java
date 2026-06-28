package com.notifyflow.processor.infrastructure.dispatch.email;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class EmailProviderRegistry {

    private final Map<String, EmailProvider> providers;

    public EmailProviderRegistry(List<EmailProvider> providerList) {
        this.providers = providerList.stream()
                .collect(Collectors.toMap(EmailProvider::name, p -> p));
    }

    public EmailProvider get(String name) {
        return Optional.ofNullable(providers.get(name))
                .orElseThrow(() -> new UnsupportedEmailProviderException(name));
    }
}
