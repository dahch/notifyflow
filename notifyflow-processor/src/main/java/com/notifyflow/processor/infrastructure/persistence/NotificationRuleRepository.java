package com.notifyflow.processor.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface NotificationRuleRepository extends JpaRepository<NotificationRuleEntity, UUID> {

    List<NotificationRuleEntity> findByTenantIdAndEventTypeAndActiveTrue(UUID tenantId, String eventType);
}
