package com.notifyflow.common.security;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ConfigEncryptionService — AES-256-GCM")
class ConfigEncryptionServiceTest {

    private static final String ENCRYPTION_KEY = generate256BitKey();

    private static String generate256BitKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    @Nested
    @DisplayName("Encrypt/Decrypt round-trip")
    class RoundTrip {

        @Test
        @DisplayName("round-trip preserves original value")
        void roundTripPreservesValue() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);
            String original = "SG.abc123_sendgrid_api_key_xyz";

            String encrypted = service.encrypt(original);
            String decrypted = service.decrypt(encrypted);

            assertThat(decrypted).isEqualTo(original);
        }

        @Test
        @DisplayName("encrypted value differs from original")
        void encryptedDiffersFromOriginal() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);
            String original = "whsec_stripe_secret";

            String encrypted = service.encrypt(original);

            assertThat(encrypted).isNotEqualTo(original);
            assertThat(encrypted).doesNotContain("whsec");
        }

        @Test
        @DisplayName("each encryption produces different ciphertext (random IV)")
        void eachEncryptionIsDifferent() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);
            String plaintext = "api-key-12345";

            String first = service.encrypt(plaintext);
            String second = service.encrypt(plaintext);

            assertThat(first).isNotEqualTo(second);
        }

        @Test
        @DisplayName("handles empty string")
        void handlesEmptyString() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);

            String encrypted = service.encrypt("");
            String decrypted = service.decrypt(encrypted);

            assertThat(decrypted).isEmpty();
        }

        @Test
        @DisplayName("handles long values (API keys, URLs)")
        void handlesLongValues() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);
            String longValue = "https://hooks.slack.com/services/T0123456789/B0123456789/abcdefghijklmnopqrstuvwxyz1234567890";

            String encrypted = service.encrypt(longValue);
            String decrypted = service.decrypt(encrypted);

            assertThat(decrypted).isEqualTo(longValue);
        }

        @Test
        @DisplayName("handles special characters")
        void handlesSpecialCharacters() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);
            String special = "key=value&token=abc+123/xyz==";

            String encrypted = service.encrypt(special);
            String decrypted = service.decrypt(encrypted);

            assertThat(decrypted).isEqualTo(special);
        }
    }

    @Nested
    @DisplayName("Key validation")
    class KeyValidation {

        @Test
        @DisplayName("rejects key that is not 32 bytes")
        void rejectsWrongKeySize() {
            assertThatThrownBy(() -> new ConfigEncryptionService("dG9vLXNob3J0"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("32-byte");
        }
    }

    @Nested
    @DisplayName("Decryption failure")
    class DecryptionFailure {

        @Test
        @DisplayName("throws on invalid base64 input")
        void throwsOnInvalidBase64() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);

            assertThatThrownBy(() -> service.decrypt("not-valid-base64!!"))
                    .isInstanceOf(EncryptionException.class);
        }

        @Test
        @DisplayName("throws on tampered ciphertext")
        void throwsOnTamperedCiphertext() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);
            String encrypted = service.encrypt("secret");

            String tampered = encrypted.substring(0, encrypted.length() - 4) + "AAAA";

            assertThatThrownBy(() -> service.decrypt(tampered))
                    .isInstanceOf(EncryptionException.class);
        }
    }

    @Nested
    @DisplayName("Masking")
    class Masking {

        @Test
        @DisplayName("masks sensitive values for logging")
        void masksValues() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);

            assertThat(service.mask("SG.abc123_secret_key")).isEqualTo("SG****ey");
            assertThat(service.mask("sk_live_abc123")).isEqualTo("sk****23");
        }

        @Test
        @DisplayName("handles short values")
        void handlesShortValues() {
            ConfigEncryptionService service = new ConfigEncryptionService(ENCRYPTION_KEY);

            assertThat(service.mask("ab")).isEqualTo("****");
            assertThat(service.mask(null)).isEqualTo("****");
        }
    }
}
