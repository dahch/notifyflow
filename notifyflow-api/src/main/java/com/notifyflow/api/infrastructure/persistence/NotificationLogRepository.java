package com.notifyflow.api.infrastructure.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationLogRepository extends JpaRepository<NotificationLogEntity, UUID> {

    Optional<NotificationLogEntity> findByIdAndStatusIn(UUID id, Iterable<String> statuses);

    Page<NotificationLogEntity> findByStatus(String status, Pageable pageable);

    Page<NotificationLogEntity> findByEventType(String eventType, Pageable pageable);

    Page<NotificationLogEntity> findByTenantId(UUID tenantId, Pageable pageable);
}
