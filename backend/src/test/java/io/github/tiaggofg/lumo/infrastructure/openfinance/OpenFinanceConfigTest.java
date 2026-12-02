package io.github.tiaggofg.lumo.infrastructure.openfinance;

import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OpenFinanceConfigTest {

    @Test
    void shouldBindDefaultProperties() {
        SmallRyeConfig config = new SmallRyeConfigBuilder()
                .withMapping(OpenFinanceConfig.class)
                .build();

        OpenFinanceConfig openFinanceConfig = config.getConfigMapping(OpenFinanceConfig.class);

        assertThat(openFinanceConfig.baseUrl()).isEqualTo("https://api.pluggy.ai");
        assertThat(openFinanceConfig.httpTimeoutSeconds()).isEqualTo(15);
        assertThat(openFinanceConfig.initialSyncDays()).isEqualTo(90);
        assertThat(openFinanceConfig.incrementalOverlapDays()).isEqualTo(7);
        assertThat(openFinanceConfig.remoteRefreshCooldownMinutes()).isEqualTo(5);
        assertThat(openFinanceConfig.maxTransactionPages()).isEqualTo(20);
        assertThat(openFinanceConfig.webhookToleranceSeconds()).isEqualTo(300);
    }

    @Test
    void shouldAllowOptionalEncryptionKeyAndPublicBaseUrlToBeEmpty() {
        SmallRyeConfig config = new SmallRyeConfigBuilder()
                .withMapping(OpenFinanceConfig.class)
                .build();

        OpenFinanceConfig openFinanceConfig = config.getConfigMapping(OpenFinanceConfig.class);

        assertThat(openFinanceConfig.encryptionKey()).isEmpty();
        assertThat(openFinanceConfig.publicBaseUrl()).isEmpty();
    }

    @Test
    void shouldBindCustomValuesWhenProvided() {
        SmallRyeConfig config = new SmallRyeConfigBuilder()
                .withMapping(OpenFinanceConfig.class)
                .withDefaultValues(java.util.Map.of(
                        "lumo.open-finance.base-url", "https://sandbox.pluggy.ai",
                        "lumo.open-finance.encryption-key", "0123456789abcdef0123456789abcdef",
                        "lumo.open-finance.public-base-url", "https://api.lumo.app"
                ))
                .build();

        OpenFinanceConfig openFinanceConfig = config.getConfigMapping(OpenFinanceConfig.class);

        assertThat(openFinanceConfig.baseUrl()).isEqualTo("https://sandbox.pluggy.ai");
        assertThat(openFinanceConfig.encryptionKey()).contains("0123456789abcdef0123456789abcdef");
        assertThat(openFinanceConfig.publicBaseUrl()).contains("https://api.lumo.app");
    }
}
