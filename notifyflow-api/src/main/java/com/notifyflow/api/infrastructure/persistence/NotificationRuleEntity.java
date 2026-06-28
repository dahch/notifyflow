package com.notifyflow.api.infrastructure.persistence;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.UUID;

@Entity @Table(name = "notification_rules")
public class NotificationRuleEntity {
    @Id private UUID id;
    @Column(name = "tenant_id") private UUID tenantId;
    @Column(name = "event_type") private String eventType;
    private String name;
    private boolean active;
    private int priority;
    @Column(name = "channel_ids", columnDefinition = "uuid[]") private java.util.List<UUID> channelIds;
    @Column(columnDefinition = "text") String template;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String conditions;
    @Column(name = "schedule_tz") private String scheduleTz;
    @Column(name = "schedule_days", columnDefinition = "int[]") private java.util.List<Integer> scheduleDays;
    @Column(name = "schedule_from") private java.time.LocalTime scheduleFrom;
    @Column(name = "schedule_until") private java.time.LocalTime scheduleUntil;

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getEventType() { return eventType; }
    public String getName() { return name; }
    public boolean isActive() { return active; }
    public int getPriority() { return priority; }
    public java.util.List<UUID> getChannelIds() { return channelIds; }
    public String getTemplate() { return template; }
    public String getConditions() { return conditions; }
    public String getScheduleTz() { return scheduleTz; }
    public java.util.List<Integer> getScheduleDays() { return scheduleDays; }
    public java.time.LocalTime getScheduleFrom() { return scheduleFrom; }
    public java.time.LocalTime getScheduleUntil() { return scheduleUntil; }
    public void setId(UUID id) { this.id = id; }
    public void setTenantId(UUID id) { this.tenantId = id; }
    public void setName(String n) { this.name = n; }
    public void setEventType(String e) { this.eventType = e; }
    public void setActive(boolean a) { this.active = a; }
    public void setPriority(int p) { this.priority = p; }
    public void setChannelIds(java.util.List<UUID> c) { this.channelIds = c; }
    public void setTemplate(String t) { this.template = t; }
    public void setConditions(String c) { this.conditions = c; }
    public void setScheduleTz(String tz) { this.scheduleTz = tz; }
    public void setScheduleDays(java.util.List<Integer> d) { this.scheduleDays = d; }
    public void setScheduleFrom(java.time.LocalTime f) { this.scheduleFrom = f; }
    public void setScheduleUntil(java.time.LocalTime u) { this.scheduleUntil = u; }
}
