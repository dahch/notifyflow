package com.notifyflow.processor.domain.routing;

import com.notifyflow.common.domain.TenantId;

import java.util.List;

public interface RuleRepository {

    List<Rule> findActiveByTenantAndEventType(TenantId tenantId, String eventType);
}
