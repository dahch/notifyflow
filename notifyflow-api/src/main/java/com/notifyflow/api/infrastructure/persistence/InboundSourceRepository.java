package com.notifyflow.api.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface InboundSourceRepository extends JpaRepository<InboundSourceEntity, UUID> {
    List<InboundSourceEntity> findByTenantId(UUID tenantId);
}
