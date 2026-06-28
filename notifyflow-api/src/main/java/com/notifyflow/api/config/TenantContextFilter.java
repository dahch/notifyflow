package com.notifyflow.api.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
public class TenantContextFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TenantContextFilter.class);
    private static final String TRACE_ID_HEADER = "X-Trace-Id";
    private static final String API_KEY_HEADER = "X-Api-Key";

    private final TenantLookupService tenantLookup;

    public TenantContextFilter(TenantLookupService tenantLookup) {
        this.tenantLookup = tenantLookup;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                     HttpServletResponse response,
                                     FilterChain filterChain) throws ServletException, IOException {
        String traceId = request.getHeader(TRACE_ID_HEADER);
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }
        MDC.put("traceId", traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);

        String apiKey = request.getHeader(API_KEY_HEADER);
        String tenantId = "unknown";

        if (apiKey != null && !apiKey.isBlank()) {
            UUID resolved = tenantLookup.resolveTenantId(apiKey);
            if (resolved != null) {
                tenantId = resolved.toString();
                MDC.put("tenantId", tenantId);
            }
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("traceId");
            MDC.remove("tenantId");
            MDC.remove("eventId");
        }
    }
}
