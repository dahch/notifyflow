package com.notifyflow.api.config;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class TenantLookupService {

    private final JdbcTemplate jdbcTemplate;

    public TenantLookupService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public UUID resolveTenantId(String apiKey) {
        if (apiKey == null) return null;
        try {
            var rows = jdbcTemplate.queryForList(
                    "SELECT id FROM tenants WHERE api_key = ? AND active = true", UUID.class, apiKey);
            return rows.isEmpty() ? null : rows.get(0);
        } catch (Exception e) {
            return null;
        }
    }
}
