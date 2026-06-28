package com.notifyflow.api.infrastructure.inbound;

import com.notifyflow.common.domain.DomainEventEnvelope;
import com.notifyflow.common.domain.TenantId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GithubInboundAdapter")
class GithubInboundAdapterTest {

    private static final TenantId TENANT = new TenantId(UUID.randomUUID());
    private static final String WEBHOOK_SECRET = "github_webhook_secret_abc";
    private static final String TRACE_ID = "trace_github_001";

    private final GithubInboundAdapter adapter = new GithubInboundAdapter();

    private String sign(String rawBody, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        mac.init(keySpec);
        byte[] sig = mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
        return "sha256=" + HexFormat.of().formatHex(sig);
    }

    @Nested
    @DisplayName("platform")
    class Platform {

        @Test
        @DisplayName("returns 'github'")
        void returnsGithub() {
            assertThat(adapter.platform()).isEqualTo("github");
        }
    }

    @Nested
    @DisplayName("Signature verification — X-Hub-Signature-256")
    class SignatureVerification {

        @Test
        @DisplayName("valid signature returns true")
        void validSignature() throws Exception {
            String body = "{\"action\":\"push\"}";
            String signature = sign(body, WEBHOOK_SECRET);

            assertThat(adapter.verifySignature(body, signature, WEBHOOK_SECRET)).isTrue();
        }

        @Test
        @DisplayName("invalid signature returns false")
        void invalidSignature() {
            assertThat(adapter.verifySignature("body", "sha256=badsig", WEBHOOK_SECRET)).isFalse();
        }

        @Test
        @DisplayName("missing or malformed header returns false")
        void missingHeader() {
            assertThat(adapter.verifySignature("body", null, WEBHOOK_SECRET)).isFalse();
            assertThat(adapter.verifySignature("body", "", WEBHOOK_SECRET)).isFalse();
            assertThat(adapter.verifySignature("body", "not-a-prefix", WEBHOOK_SECRET)).isFalse();
        }
    }

    @Nested
    @DisplayName("Event normalization — push")
    class PushNormalization {

        @Test
        @DisplayName("maps push to main → github.push")
        void mapsPushToMain() {
            String rawBody = """
                    {
                        "ref": "refs/heads/main",
                        "before": "abc123",
                        "after": "def456",
                        "repository": {
                            "full_name": "acme/my-repo"
                        },
                        "pusher": { "name": "dev" },
                        "commits": [{"id": "abc", "message": "fix bug"}]
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID,
                    Map.of("githubEvent", "push"));

            assertThat(envelope.eventType()).isEqualTo("github.push");
            assertThat(envelope.sourcePlatform()).isEqualTo("github");
            assertThat(envelope.payload()).containsEntry("ref", "refs/heads/main");
            assertThat(envelope.payload()).containsEntry("branch", "main");
            assertThat(envelope.payload()).containsEntry("repository", "acme/my-repo");
            assertThat(envelope.payload()).containsEntry("commits", 1);
        }

        @Test
        @DisplayName("maps push to feature branch → github.push")
        void mapsPushToFeatureBranch() {
            String rawBody = """
                    {
                        "ref": "refs/heads/feature/new-thing",
                        "repository": { "full_name": "org/repo" },
                        "commits": [{"id": "1"}, {"id": "2"}]
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID,
                    Map.of("githubEvent", "push"));

            assertThat(envelope.eventType()).isEqualTo("github.push");
            assertThat(envelope.payload()).containsEntry("branch", "feature/new-thing");
        }
    }

    @Nested
    @DisplayName("Event normalization — pull_request")
    class PrNormalization {

        @Test
        @DisplayName("maps PR opened → github.pr.opened")
        void mapsPrOpened() {
            String rawBody = """
                    {
                        "action": "opened",
                        "number": 42,
                        "pull_request": {
                            "title": "Add feature X",
                            "html_url": "https://github.com/org/repo/pull/42"
                        },
                        "repository": { "full_name": "org/repo" }
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID,
                    Map.of("githubEvent", "pull_request"));

            assertThat(envelope.eventType()).isEqualTo("github.pr.opened");
            assertThat(envelope.payload()).containsEntry("prNumber", 42);
            assertThat(envelope.payload()).containsEntry("prTitle", "Add feature X");
            assertThat(envelope.payload()).containsEntry("action", "opened");
        }

        @Test
        @DisplayName("maps PR closed → github.pr.closed")
        void mapsPrClosed() {
            String rawBody = """
                    {
                        "action": "closed",
                        "number": 10,
                        "pull_request": { "title": "Fix bug" },
                        "repository": { "full_name": "org/repo" }
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID,
                    Map.of("githubEvent", "pull_request"));

            assertThat(envelope.eventType()).isEqualTo("github.pr.closed");
        }
    }

    @Nested
    @DisplayName("Event normalization — other events")
    class OtherEvents {

        @Test
        @DisplayName("maps issues → github.issues.opened")
        void mapsIssueOpened() {
            String rawBody = """
                    {
                        "action": "opened",
                        "issue": { "number": 5, "title": "Bug report" },
                        "repository": { "full_name": "org/repo" }
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID,
                    Map.of("githubEvent", "issues"));

            assertThat(envelope.eventType()).isEqualTo("github.issues.opened");
        }

        @Test
        @DisplayName("unknown event → github.<event> passthrough")
        void unknownEventPassthrough() {
            String rawBody = """
                    {
                        "action": "published",
                        "release": { "tag_name": "v1.0" },
                        "repository": { "full_name": "org/repo" }
                    }""";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID,
                    Map.of("githubEvent", "release"));

            assertThat(envelope.eventType()).isEqualTo("github.release");
        }
    }

    @Nested
    @DisplayName("Raw payload preservation")
    class RawPayload {

        @Test
        @DisplayName("raw payload preserves full GitHub body")
        void rawPayloadPreserved() {
            String rawBody = "{\"ref\":\"refs/heads/main\",\"repository\":{\"full_name\":\"org/repo\"},\"commits\":[]}";

            DomainEventEnvelope envelope = adapter.normalize(rawBody, TENANT, TRACE_ID,
                    Map.of("githubEvent", "push"));

            @SuppressWarnings("unchecked")
            Map<String, Object> raw = envelope.rawPayload();
            assertThat(raw).containsEntry("ref", "refs/heads/main");
        }
    }
}
