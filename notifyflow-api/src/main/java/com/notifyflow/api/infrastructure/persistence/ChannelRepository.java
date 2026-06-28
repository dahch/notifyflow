package com.notifyflow.api.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ChannelRepository extends JpaRepository<ChannelEntity, UUID> {
    List<ChannelEntity> findByTenantId(UUID tenantId);
}
