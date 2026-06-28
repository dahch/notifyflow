package com.notifyflow.processor.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "notification_rules")
public class NotificationRuleEntity {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String conditions;

    @Column(name = "channel_ids", nullable = false, columnDefinition = "uuid[]")
    private List<UUID> channelIds;

    @Column(columnDefinition = "text")
    private String template;

    @Column(nullable = false)
    private int priority;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "schedule_tz", length = 50)
    private String scheduleTz;

    @Column(name = "schedule_days", columnDefinition = "int[]")
    private List<Integer> scheduleDays;

    @Column(name = "schedule_from")
    private LocalTime scheduleFrom;

    @Column(name = "schedule_until")
    private LocalTime scheduleUntil;

    @Column(name = "rate_limit_max")
    private Integer rateLimitMax;

    @Column(name = "rate_limit_per", columnDefinition = "interval")
    private String rateLimitPer;

    public UUID getId() { return id; }
    public UUID getTenantId() { return tenantId; }
    public String getName() { return name; }
    public String getEventType() { return eventType; }
    public String getConditions() { return conditions; }
    public List<UUID> getChannelIds() { return channelIds; }
    public String getTemplate() { return template; }
    public int getPriority() { return priority; }
    public boolean isActive() { return active; }
    public String getScheduleTz() { return scheduleTz; }
    public List<Integer> getScheduleDays() { return scheduleDays; }
    public LocalTime getScheduleFrom() { return scheduleFrom; }
    public LocalTime getScheduleUntil() { return scheduleUntil; }
    public Integer getRateLimitMax() { return rateLimitMax; }
    public String getRateLimitPer() { return rateLimitPer; }
}
