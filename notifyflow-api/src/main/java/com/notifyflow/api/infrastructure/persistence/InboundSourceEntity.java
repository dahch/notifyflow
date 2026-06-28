package com.notifyflow.api.infrastructure.persistence;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.UUID;

@Entity @Table(name = "inbound_sources")
public class InboundSourceEntity {
    @Id private UUID id;
    @Column(name = "tenant_id") private UUID tenantId;
    private String name;
    private String platform;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String config;
    private boolean active;
    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getPlatform() { return platform; }
    public String getConfig() { return config; }
    public boolean isActive() { return active; }
    public void setId(UUID id) { this.id = id; }
    public void setTenantId(UUID id) { this.tenantId = id; }
    public void setName(String n) { this.name = n; }
    public void setPlatform(String p) { this.platform = p; }
    public void setConfig(String c) { this.config = c; }
    public void setActive(boolean a) { this.active = a; }
}
