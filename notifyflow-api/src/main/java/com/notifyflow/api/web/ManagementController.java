package com.notifyflow.api.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.api.config.TenantLookupService;
import com.notifyflow.api.infrastructure.persistence.*;
import org.slf4j.MDC;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class ManagementController {

    private final ChannelRepository channelRepo;
    private final NotificationRuleRepository ruleRepo;
    private final InboundSourceRepository inboundRepo;
    private final NotificationLogRepository logRepo;
    private final TenantLookupService tenantLookup;
    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbc;

    public ManagementController(ChannelRepository channelRepo, NotificationRuleRepository ruleRepo,
                                 InboundSourceRepository inboundRepo, NotificationLogRepository logRepo,
                                 TenantLookupService tenantLookup, ObjectMapper objectMapper, JdbcTemplate jdbc) {
        this.channelRepo = channelRepo;
        this.ruleRepo = ruleRepo;
        this.inboundRepo = inboundRepo;
        this.logRepo = logRepo;
        this.tenantLookup = tenantLookup;
        this.objectMapper = objectMapper;
        this.jdbc = jdbc;
    }

    private UUID resolveTenant() {
        String apiKey = MDC.get("tenantId");
        if (apiKey == null) throw new RuntimeException("Unauthorized");
        try { return UUID.fromString(apiKey); } catch (Exception e) { throw new RuntimeException("Unauthorized"); }
    }

    // ── Metrics ──
    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> metrics() {
        UUID tenantId = resolveTenant();
        int eventsToday = jdbc.queryForObject(
            "SELECT COUNT(*) FROM notification_log WHERE tenant_id=? AND created_at > NOW() - INTERVAL '24 hours'", Integer.class, tenantId);
        int rulesCount = jdbc.queryForObject(
            "SELECT COUNT(*) FROM notification_rules WHERE tenant_id=? AND active=true", Integer.class, tenantId);
        int dlqCount = jdbc.queryForObject(
            "SELECT COUNT(*) FROM notification_log WHERE tenant_id=? AND status='DLQ'", Integer.class, tenantId);
        int delivered = jdbc.queryForObject(
            "SELECT COUNT(*) FROM notification_log WHERE tenant_id=? AND status='SENT' AND created_at > NOW() - INTERVAL '24 hours'", Integer.class, tenantId);

        var topTypes = jdbc.queryForList(
            "SELECT event_type, COUNT(*) as cnt FROM notification_log WHERE tenant_id=? GROUP BY event_type ORDER BY cnt DESC LIMIT 5", tenantId);
        var timeline = List.of(
            Map.of("time", "06:00", "count", 0),
            Map.of("time", "12:00", "count", eventsToday),
            Map.of("time", "18:00", "count", 0));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("eventsToday", eventsToday);
        m.put("eventsYesterday", 0);
        m.put("deliveryRate", eventsToday > 0 ? Math.round((double)delivered / eventsToday * 1000) / 10.0 : 100.0);
        m.put("timeline", timeline);
        m.put("topEventTypes", topTypes.stream().map(r -> Map.of("eventType", r.get("event_type"), "count", r.get("cnt"))).toList());
        m.put("bySource", List.of(Map.of("source", "direct", "count", eventsToday)));
        m.put("byChannel", List.of(Map.of("channelType", "EMAIL", "sent", delivered, "failed", dlqCount)));
        m.put("activeRules", rulesCount);
        m.put("dlqItems", dlqCount);
        return ResponseEntity.ok(m);
    }

    // ── Rules ──
    @GetMapping("/rules")
    public ResponseEntity<List<Map<String, Object>>> getRules() {
        UUID tid = resolveTenant();
        var rules = ruleRepo.findByTenantId(tid).stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId().toString());
            m.put("name", r.getName());
            m.put("eventType", r.getEventType());
            m.put("priority", r.getPriority());
            m.put("active", r.isActive());
            m.put("channelIds", r.getChannelIds().stream().map(UUID::toString).toList());
            m.put("template", r.getTemplate());
            m.put("conditions", r.getConditions() != null ? parseJson(r.getConditions()) : null);
            return m;
        }).toList();
        return ResponseEntity.ok(rules);
    }

    @PostMapping("/rules")
    public ResponseEntity<Map<String, Object>> createRule(@RequestBody Map<String, Object> body) {
        UUID tid = resolveTenant();
        UUID id = UUID.randomUUID();
        String name = (String) body.get("name");
        String eventType = (String) body.get("eventType");
        int priority = body.get("priority") instanceof Number n ? n.intValue() : 0;
        @SuppressWarnings("unchecked")
        List<String> chIds = (List<String>) body.getOrDefault("channelIds", List.of());
        String template = (String) body.get("template");
        String conditions = body.get("conditions") != null ? toJson(body.get("conditions")) : null;

        jdbc.update("INSERT INTO notification_rules(id,tenant_id,name,event_type,channel_ids,template,priority,active,conditions,created_at) VALUES(?,?,?,?,?::uuid[],?,?,true,?::jsonb,NOW())",
                id, tid, name, eventType, chIds.toArray(new String[0]), template, priority, conditions);
        return ResponseEntity.ok(Map.of("id", id.toString(), "name", name, "active", true));
    }

    @PatchMapping("/rules/{id}/toggle")
    public ResponseEntity<Map<String, Object>> toggleRule(@PathVariable UUID id) {
        jdbc.update("UPDATE notification_rules SET active = NOT active WHERE id=?", id);
        return ResponseEntity.ok(Map.of("id", id.toString(), "toggled", true));
    }

    @DeleteMapping("/rules/{id}")
    public ResponseEntity<Map<String, Object>> deleteRule(@PathVariable UUID id) {
        jdbc.update("DELETE FROM notification_rules WHERE id=?", id);
        return ResponseEntity.ok(Map.of("id", id.toString(), "deleted", true));
    }

    // ── Channels ──
    @GetMapping("/channels")
    public ResponseEntity<List<Map<String, Object>>> getChannels() {
        UUID tid = resolveTenant();
        var channels = channelRepo.findByTenantId(tid).stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId().toString());
            m.put("name", c.getName());
            m.put("type", c.getType());
            m.put("provider", c.getProvider());
            m.put("active", c.isActive());
            m.put("config", c.getConfig() != null ? parseJson(c.getConfig()) : Map.of());
            return m;
        }).toList();
        return ResponseEntity.ok(channels);
    }

    @PostMapping("/channels")
    public ResponseEntity<Map<String, Object>> createChannel(@RequestBody Map<String, Object> body) {
        UUID tid = resolveTenant();
        UUID id = UUID.randomUUID();
        String name = (String) body.get("name");
        String type = (String) body.get("type");
        String provider = (String) body.get("provider");
        String config = toJson(body.getOrDefault("config", Map.of()));
        jdbc.update("INSERT INTO channels(id,tenant_id,name,type,provider,config,active,created_at) VALUES(?,?,?,?,?,?::jsonb,true,NOW())",
                id, tid, name, type, provider, config);
        return ResponseEntity.ok(Map.of("id", id.toString(), "name", name));
    }

    @DeleteMapping("/channels/{id}")
    public ResponseEntity<Map<String, Object>> deleteChannel(@PathVariable UUID id) {
        jdbc.update("DELETE FROM channels WHERE id=?", id);
        return ResponseEntity.ok(Map.of("id", id.toString(), "deleted", true));
    }

    @PostMapping("/channels/{id}/test")
    public ResponseEntity<Map<String, Object>> testChannel(@PathVariable UUID id) {
        return ResponseEntity.ok(Map.of("success", true, "message", "Channel test successful (no-op)"));
    }

    // ── Inbound Sources ──
    @GetMapping("/inbound-sources")
    public ResponseEntity<List<Map<String, Object>>> getInboundSources() {
        UUID tid = resolveTenant();
        var sources = inboundRepo.findByTenantId(tid).stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId().toString());
            m.put("name", s.getName());
            m.put("platform", s.getPlatform());
            m.put("active", s.isActive());
            m.put("config", s.getConfig() != null ? parseJson(s.getConfig()) : Map.of());
            return m;
        }).toList();
        return ResponseEntity.ok(sources);
    }

    @PostMapping("/inbound-sources")
    public ResponseEntity<Map<String, Object>> createInboundSource(@RequestBody Map<String, Object> body) {
        UUID tid = resolveTenant();
        UUID id = UUID.randomUUID();
        String name = (String) body.get("name");
        String platform = (String) body.get("platform");
        String config = toJson(body.getOrDefault("config", Map.of()));
        jdbc.update("INSERT INTO inbound_sources(id,tenant_id,name,platform,config,active,created_at) VALUES(?,?,?,?,?::jsonb,true,NOW())",
                id, tid, name, platform, config);
        return ResponseEntity.ok(Map.of("id", id.toString(), "name", name));
    }

    @DeleteMapping("/inbound-sources/{id}")
    public ResponseEntity<Map<String, Object>> deleteInboundSource(@PathVariable UUID id) {
        jdbc.update("DELETE FROM inbound_sources WHERE id=?", id);
        return ResponseEntity.ok(Map.of("id", id.toString(), "deleted", true));
    }

    @PostMapping("/inbound-sources/{id}/rotate-secret")
    public ResponseEntity<Map<String, Object>> rotateSecret(@PathVariable UUID id) {
        String newSecret = "whsec_" + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        return ResponseEntity.ok(Map.of("newSecret", newSecret));
    }

    // ── Notifications (Logs) ──
    @GetMapping("/notifications")
    public ResponseEntity<Map<String, Object>> getNotifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String sourcePlatform) {
        UUID tid = resolveTenant();
        var pageable = PageRequest.of(page, size);
        var result = status != null ? logRepo.findByStatus(status, pageable)
                : eventType != null ? logRepo.findByEventType(eventType, pageable)
                : logRepo.findByTenantId(tid, pageable);
        var data = result.getContent().stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId().toString());
            m.put("eventId", e.getEventId());
            m.put("eventType", e.getEventType());
            m.put("sourcePlatform", e.getSourcePlatform());
            m.put("channelId", e.getChannelId() != null ? e.getChannelId().toString() : null);
            m.put("status", e.getStatus());
            m.put("attempt", e.getAttempt());
            m.put("errorMessage", e.getErrorMessage());
            m.put("dispatchedAt", e.getDispatchedAt() != null ? e.getDispatchedAt().toString() : null);
            m.put("createdAt", e.getCreatedAt() != null ? e.getCreatedAt().toString() : null);
            m.put("payload", e.getPayload() != null ? parseJson(e.getPayload()) : null);
            return m;
        }).toList();
        return ResponseEntity.ok(Map.of("data", data, "total", result.getTotalElements(), "page", page, "size", size));
    }

    // ── Helpers ──
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJson(String json) {
        try { return objectMapper.readValue(json, Map.class); } catch (Exception e) { return Map.of(); }
    }

    private String toJson(Object obj) {
        try { return objectMapper.writeValueAsString(obj); } catch (Exception e) { return "{}"; }
    }
}
