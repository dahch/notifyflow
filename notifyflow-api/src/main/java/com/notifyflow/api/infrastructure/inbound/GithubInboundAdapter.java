package com.notifyflow.api.infrastructure.inbound;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.TenantId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class GithubInboundAdapter implements InboundWebhookAdapter {

    private static final Logger log = LoggerFactory.getLogger(GithubInboundAdapter.class);
    private static final String SIGNATURE_PREFIX = "sha256=";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String platform() {
        return "github";
    }

    @Override
    public boolean verifySignature(String rawBody, String signatureHeader, String secret) {
        if (rawBody == null || signatureHeader == null || secret == null) {
            return false;
        }
        if (!signatureHeader.startsWith(SIGNATURE_PREFIX)) {
            log.warn("Invalid X-Hub-Signature-256 format — missing sha256= prefix");
            return false;
        }

        try {
            String expectedSigHex = signatureHeader.substring(SIGNATURE_PREFIX.length());

            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] computedSig = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
            String computedHex = HexFormat.of().formatHex(computedSig);

            return MessageDigest.isEqual(computedHex.getBytes(StandardCharsets.UTF_8),
                    expectedSigHex.getBytes(StandardCharsets.UTF_8));

        } catch (Exception e) {
            log.warn("Failed to verify GitHub signature", e);
            return false;
        }
    }

    @Override
    public DomainEventEnvelope normalize(String rawBody, TenantId tenantId, String traceId, Map<String, Object> sourceConfig) {
        try {
            Map<String, Object> rawEvent = objectMapper.readValue(rawBody, new TypeReference<>() {});
            String eventType = (String) sourceConfig.get("githubEvent");

            Map<String, Object> payload = new LinkedHashMap<>();
            String normalizedType;

            if ("push".equals(eventType)) {
                normalizedType = "github.push";
                extractPushFields(rawEvent, payload);
            } else if ("pull_request".equals(eventType)) {
                String action = (String) rawEvent.get("action");
                normalizedType = "github.pr." + (action != null ? action : "unknown");
                extractPrFields(rawEvent, payload, action);
            } else if ("issues".equals(eventType)) {
                String action = (String) rawEvent.get("action");
                normalizedType = "github.issues." + (action != null ? action : "unknown");
                extractIssueFields(rawEvent, payload, action);
            } else {
                normalizedType = "github." + (eventType != null ? eventType : "unknown");
            }

            String eventId = generateEventId(rawEvent);

            log.info("GitHub webhook normalized — githubEvent={} normalizedType={} eventId={}",
                    eventType, normalizedType, eventId);

            return DomainEventEnvelope.builder()
                    .eventId(eventId)
                    .eventType(normalizedType)
                    .tenantId(tenantId)
                    .traceId(traceId)
                    .occurredAt(Instant.now())
                    .receivedAt(Instant.now())
                    .sourcePlatform("github")
                    .payload(payload)
                    .rawPayload(rawEvent)
                    .build();

        } catch (Exception e) {
            throw new NormalizationException("github", e);
        }
    }

    private void extractPushFields(Map<String, Object> rawEvent, Map<String, Object> payload) {
        String ref = (String) rawEvent.get("ref");
        payload.put("ref", ref);
        payload.put("branch", extractBranch(ref));

        @SuppressWarnings("unchecked")
        Map<String, Object> repo = (Map<String, Object>) rawEvent.get("repository");
        if (repo != null) {
            payload.put("repository", repo.get("full_name"));
        }

        @SuppressWarnings("unchecked")
        List<Object> commits = (List<Object>) rawEvent.get("commits");
        payload.put("commits", commits != null ? commits.size() : 0);
    }

    private void extractPrFields(Map<String, Object> rawEvent, Map<String, Object> payload, String action) {
        payload.put("action", action);

        @SuppressWarnings("unchecked")
        Map<String, Object> pr = (Map<String, Object>) rawEvent.get("pull_request");
        if (pr != null) {
            payload.put("prTitle", pr.get("title"));
            payload.put("prUrl", pr.get("html_url"));
        }

        Object prNumber = rawEvent.get("number");
        if (pr != null && pr.get("number") != null) {
            prNumber = pr.get("number");
        }
        payload.put("prNumber", prNumber);

        @SuppressWarnings("unchecked")
        Map<String, Object> repo = (Map<String, Object>) rawEvent.get("repository");
        if (repo != null) {
            payload.put("repository", repo.get("full_name"));
        }
    }

    private void extractIssueFields(Map<String, Object> rawEvent, Map<String, Object> payload, String action) {
        payload.put("action", action);

        @SuppressWarnings("unchecked")
        Map<String, Object> issue = (Map<String, Object>) rawEvent.get("issue");
        if (issue != null) {
            payload.put("issueNumber", issue.get("number"));
            payload.put("issueTitle", issue.get("title"));
        }
    }

    private String extractBranch(String ref) {
        if (ref != null && ref.startsWith("refs/heads/")) {
            return ref.substring(11);
        }
        return ref;
    }

    private String generateEventId(Map<String, Object> rawEvent) {
        @SuppressWarnings("unchecked")
        Map<String, Object> repo = (Map<String, Object>) rawEvent.get("repository");
        String repoName = repo != null ? (String) repo.get("full_name") : "unknown";
        String deliveryId = (String) rawEvent.get("x-github-delivery");
        if (deliveryId != null) {
            return "gh_" + deliveryId;
        }
        return "gh_" + System.currentTimeMillis() + "_" + repoName.replace("/", "-");
    }
}
