package com.notifyflow.api.infrastructure.inbound;

import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.TenantId;

import java.util.Map;

public interface InboundWebhookAdapter {

    String platform();

    boolean verifySignature(String rawBody, String signatureHeader, String secret);

    DomainEventEnvelope normalize(String rawBody, TenantId tenantId, String traceId, Map<String, Object> sourceConfig);
}
