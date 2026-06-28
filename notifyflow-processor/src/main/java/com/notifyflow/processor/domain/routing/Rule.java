package com.notifyflow.processor.domain.routing;

import com.notifyflow.common.domain.TenantId;
import com.notifyflow.common.domain.condition.ConditionNode;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record Rule(
        UUID id,
        TenantId tenantId,
        String name,
        String eventType,
        ConditionNode conditions,
        List<UUID> channelIds,
        String template,
        int priority,
        boolean active,
        String scheduleTz,
        List<Integer> scheduleDays,
        LocalTime scheduleFrom,
        LocalTime scheduleUntil,
        Integer rateLimitMax,
        Long rateLimitPerSeconds
) {

    public Rule {
        if (id == null) throw new IllegalArgumentException("id must not be null");
        if (tenantId == null) throw new IllegalArgumentException("tenantId must not be null");
        if (eventType == null || eventType.isBlank()) throw new IllegalArgumentException("eventType must not be blank");
        if (channelIds == null) throw new IllegalArgumentException("channelIds must not be null");
    }

    public boolean hasSchedule() {
        return scheduleTz != null && !scheduleTz.isBlank();
    }
}
