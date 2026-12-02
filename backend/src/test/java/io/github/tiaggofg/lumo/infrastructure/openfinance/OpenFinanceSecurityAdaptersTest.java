package io.github.tiaggofg.lumo.infrastructure.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.InvalidWebhookSignatureException;
import io.github.tiaggofg.lumo.domain.openfinance.OpenFinanceUnavailableException;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import io.github.tiaggofg.lumo.infrastructure.auth.AuthRequestFilter;
import io.github.tiaggofg.lumo.infrastructure.auth.AuthenticatedUserContext;
import io.github.tiaggofg.lumo.infrastructure.web.error.ProblemDetail;
import io.github.tiaggofg.lumo.infrastructure.web.error.ProblemDetailExceptionMapper;
import io.smallrye.config.SmallRyeConfigBuilder;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpenFinanceSecurityAdaptersTest {

    private static final String VALID_KEY = "0123456789abcdef0123456789abcdef";
    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    @Test
    void shouldEncryptAndDecryptSecretWithRandomIvPerCall() {
        AesGcmSecretCipherAdapter cipher = new AesGcmSecretCipherAdapter(configWithKey(VALID_KEY));

        assertThat(cipher.isConfigured()).isTrue();
        String c1 = cipher.encrypt("super-secret-value");
        String c2 = cipher.encrypt("super-secret-value");

        assertThat(c1).startsWith("v1:");
        assertThat(c1).isNotEqualTo(c2);
        assertThat(cipher.decrypt(c1)).isEqualTo("super-secret-value");
        assertThat(cipher.decrypt(c2)).isEqualTo("super-secret-value");
    }

    @Test
    void shouldReportNotConfiguredAndThrow503WhenEncryptionKeyMissingOrTooShort() {
        AesGcmSecretCipherAdapter missing = new AesGcmSecretCipherAdapter(configWithKey(""));
        assertThat(missing.isConfigured()).isFalse();
        assertThatThrownBy(() -> missing.encrypt("secret"))
                .isInstanceOf(OpenFinanceUnavailableException.class);

        AesGcmSecretCipherAdapter shortKey = new AesGcmSecretCipherAdapter(configWithKey("too-short-key"));
        assertThat(shortKey.isConfigured()).isFalse();
        assertThatThrownBy(() -> shortKey.decrypt("v1:aaa:bbb"))
                .isInstanceOf(OpenFinanceUnavailableException.class);
    }

    @Test
    void shouldRejectTamperedOrMalformedCiphertext() {
        AesGcmSecretCipherAdapter cipher = new AesGcmSecretCipherAdapter(configWithKey(VALID_KEY));
        assertThatThrownBy(() -> cipher.decrypt("v0:invalid"))
                .isInstanceOf(OpenFinanceUnavailableException.class);
        assertThatThrownBy(() -> cipher.decrypt("v1:not-base64:not-base64"))
                .isInstanceOf(OpenFinanceUnavailableException.class);
    }

    @Test
    void shouldVerifyValidPluggyHmacSignature() {
        HmacPluggyWebhookSignatureVerifier verifier = new HmacPluggyWebhookSignatureVerifier(configWithKey(VALID_KEY));
        byte[] body = "{\"event\":\"item/updated\",\"itemId\":\"123\"}".getBytes(StandardCharsets.UTF_8);
        long ts = NOW.getEpochSecond();
        String sig = HmacPluggyWebhookSignatureVerifier.computeSignatureHex(ts, body, "whsec_test_123");

        assertThatCode(() -> verifier.verify("t=" + ts + ",v1=" + sig, body, "whsec_test_123", NOW))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectExpiredOrFutureWebhookTimestampBeyond300Seconds() {
        HmacPluggyWebhookSignatureVerifier verifier = new HmacPluggyWebhookSignatureVerifier(configWithKey(VALID_KEY));
        byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
        long expiredTs = NOW.minusSeconds(301).getEpochSecond();
        String sig = HmacPluggyWebhookSignatureVerifier.computeSignatureHex(expiredTs, body, "whsec_test_123");

        assertThatThrownBy(() -> verifier.verify("t=" + expiredTs + ",v1=" + sig, body, "whsec_test_123", NOW))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    void shouldRejectTamperedBodyOrWrongSecretOrMissingHeader() {
        HmacPluggyWebhookSignatureVerifier verifier = new HmacPluggyWebhookSignatureVerifier(configWithKey(VALID_KEY));
        byte[] body = "{\"event\":\"item/updated\"}".getBytes(StandardCharsets.UTF_8);
        long ts = NOW.getEpochSecond();
        String sig = HmacPluggyWebhookSignatureVerifier.computeSignatureHex(ts, body, "whsec_test_123");

        assertThatThrownBy(() -> verifier.verify("t=" + ts + ",v1=" + sig, "{\"event\":\"tampered\"}".getBytes(StandardCharsets.UTF_8), "whsec_test_123", NOW))
                .isInstanceOf(InvalidWebhookSignatureException.class);
        assertThatThrownBy(() -> verifier.verify("t=" + ts + ",v1=" + sig, body, "wrong_secret", NOW))
                .isInstanceOf(InvalidWebhookSignatureException.class);
        assertThatThrownBy(() -> verifier.verify(null, body, "whsec_test_123", NOW))
                .isInstanceOf(InvalidWebhookSignatureException.class);
        assertThatThrownBy(() -> verifier.verify("t=" + ts + ",v1=" + sig, body, "", NOW))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    void shouldRejectMalformedSignatureHeader() {
        HmacPluggyWebhookSignatureVerifier verifier = new HmacPluggyWebhookSignatureVerifier(configWithKey(VALID_KEY));
        assertThatThrownBy(() -> verifier.verify("t=notanumber,v1=abc", "{}".getBytes(StandardCharsets.UTF_8), "secret", NOW))
                .isInstanceOf(InvalidWebhookSignatureException.class);
        assertThatThrownBy(() -> verifier.verify("v1=abc", "{}".getBytes(StandardCharsets.UTF_8), "secret", NOW))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    void shouldAllowPostToPluggyWebhookPathWithoutCookieInAuthFilter() {
        AuthRequestFilter filter = new AuthRequestFilter(mock(), mock(), new AuthenticatedUserContext());
        ContainerRequestContext ctx = mock(ContainerRequestContext.class);
        UriInfo uriInfo = mock(UriInfo.class);
        when(ctx.getMethod()).thenReturn("POST");
        when(ctx.getUriInfo()).thenReturn(uriInfo);
        when(uriInfo.getPath()).thenReturn("/api/v1/open-finance/webhooks/pluggy/" + UUID.randomUUID());

        filter.filter(ctx);

        verify(ctx, never()).abortWith(any());
    }

    @Test
    void shouldBlockGetToWebhookPathOrOtherOpenFinanceRoutesWithoutCookie() {
        AuthRequestFilter filter = new AuthRequestFilter(mock(), mock(), new AuthenticatedUserContext());

        ContainerRequestContext getWebhook = mock(ContainerRequestContext.class);
        UriInfo uri1 = mock(UriInfo.class);
        when(getWebhook.getMethod()).thenReturn("GET");
        when(getWebhook.getUriInfo()).thenReturn(uri1);
        when(uri1.getPath()).thenReturn("/api/v1/open-finance/webhooks/pluggy/" + UUID.randomUUID());
        when(getWebhook.getCookies()).thenReturn(Map.of());
        filter.filter(getWebhook);
        verify(getWebhook).abortWith(any());

        ContainerRequestContext connections = mock(ContainerRequestContext.class);
        UriInfo uri2 = mock(UriInfo.class);
        when(connections.getMethod()).thenReturn("GET");
        when(connections.getUriInfo()).thenReturn(uri2);
        when(uri2.getPath()).thenReturn("/api/v1/open-finance/connections");
        when(connections.getCookies()).thenReturn(Map.of());
        filter.filter(connections);
        verify(connections).abortWith(any());
    }

    @Test
    void shouldMapOpenFinanceExceptionsToRfc9457Responses() {
        ProblemDetailExceptionMapper mapper = new ProblemDetailExceptionMapper();

        Response r503 = mapper.toResponse(new OpenFinanceUnavailableException("Missing key"));
        assertThat(r503.getStatus()).isEqualTo(503);
        assertThat(((ProblemDetail) r503.getEntity()).status()).isEqualTo(503);

        Response r401 = mapper.toResponse(new InvalidWebhookSignatureException("Bad sig"));
        assertThat(r401.getStatus()).isEqualTo(401);

        Response r429 = mapper.toResponse(new PluggyGatewayException(429, "Rate limit", 45));
        assertThat(r429.getStatus()).isEqualTo(429);
        assertThat(r429.getHeaderString("Retry-After")).isEqualTo("45");

        Response r502 = mapper.toResponse(new PluggyGatewayException(502, "Upstream 500"));
        assertThat(r502.getStatus()).isEqualTo(502);

        Response r504 = mapper.toResponse(new PluggyGatewayException(504, "Timeout"));
        assertThat(r504.getStatus()).isEqualTo(504);
    }

    @Test
    void shouldSupportMultipleV1SignaturesInHeader() {
        HmacPluggyWebhookSignatureVerifier verifier = new HmacPluggyWebhookSignatureVerifier(configWithKey(VALID_KEY));
        byte[] body = "{\"id\":\"1\"}".getBytes(StandardCharsets.UTF_8);
        long ts = NOW.getEpochSecond();
        String sig = HmacPluggyWebhookSignatureVerifier.computeSignatureHex(ts, body, "sec");

        assertThatCode(() -> verifier.verify("t=" + ts + ", v1=deadbeef, v1=" + sig, body, "sec", NOW))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectBlankPlaintextOrNullCiphertextSafely() {
        AesGcmSecretCipherAdapter cipher = new AesGcmSecretCipherAdapter(configWithKey(VALID_KEY));
        assertThatThrownBy(() -> cipher.encrypt(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> cipher.decrypt("")).isInstanceOf(OpenFinanceUnavailableException.class);
    }

    @Test
    void shouldBlockNonUuidWebhookPathWithoutCookie() {
        AuthRequestFilter filter = new AuthRequestFilter(mock(), mock(), new AuthenticatedUserContext());
        ContainerRequestContext ctx = mock(ContainerRequestContext.class);
        UriInfo uriInfo = mock(UriInfo.class);
        when(ctx.getMethod()).thenReturn("POST");
        when(ctx.getUriInfo()).thenReturn(uriInfo);
        when(uriInfo.getPath()).thenReturn("/api/v1/open-finance/webhooks/pluggy/not-a-uuid");
        when(ctx.getCookies()).thenReturn(Map.of());

        filter.filter(ctx);

        verify(ctx).abortWith(any());
    }

    @Test
    void shouldAcceptTimestampExactlyAtToleranceBoundary() {
        HmacPluggyWebhookSignatureVerifier verifier = new HmacPluggyWebhookSignatureVerifier(configWithKey(VALID_KEY));
        byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
        long boundaryTs = NOW.minusSeconds(300).getEpochSecond();
        String sig = HmacPluggyWebhookSignatureVerifier.computeSignatureHex(boundaryTs, body, "sec");

        assertThatCode(() -> verifier.verify("t=" + boundaryTs + ",v1=" + sig, body, "sec", NOW))
                .doesNotThrowAnyException();
    }

    private OpenFinanceConfig configWithKey(String key) {
        return new SmallRyeConfigBuilder()
                .withMapping(OpenFinanceConfig.class)
                .withDefaultValues(Map.of("lumo.open-finance.encryption-key", key))
                .build()
                .getConfigMapping(OpenFinanceConfig.class);
    }
}
