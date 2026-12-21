package io.github.tiaggofg.lumo.infrastructure.config;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class DatasourceScaleToZeroConfigTest {

    private static Properties properties;

    @BeforeAll
    static void loadApplicationProperties() throws IOException {
        properties = new Properties();
        try (InputStream stream = DatasourceScaleToZeroConfigTest.class
                .getClassLoader()
                .getResourceAsStream("application.properties")) {
            assertThat(stream)
                    .as("application.properties must exist on the test classpath")
                    .isNotNull();
            properties.load(stream);
        }
    }

    @Test
    void shouldDisableDatasourceHealthCheckAtBuildTime() {
        assertThat(properties.getProperty("quarkus.datasource.health.enabled"))
                .isEqualTo("false");
    }

    @Test
    void shouldHoldZeroPinnedConnectionsAtRestInProd() {
        assertThat(properties.getProperty("%prod.quarkus.datasource.jdbc.min-size"))
                .isEqualTo("0");
        assertThat(properties.getProperty("%prod.quarkus.datasource.jdbc.initial-size"))
                .isEqualTo("0");
    }

    @Test
    void shouldDisableBackgroundValidationInProd() {
        assertThat(properties.getProperty("%prod.quarkus.datasource.jdbc.background-validation-interval"))
                .isEqualTo("0");
    }

    @Test
    void shouldCloseIdleConnectionsWithinOneMinuteInProd() {
        assertThat(properties.getProperty("%prod.quarkus.datasource.jdbc.idle-removal-interval"))
                .isEqualTo("PT1M");
    }

    @Test
    void shouldTolerateNeonColdStartAndRecycleConnectionsInProd() {
        assertThat(properties.getProperty("%prod.quarkus.datasource.jdbc.acquisition-timeout"))
                .isEqualTo("PT15S");
        assertThat(properties.getProperty("%prod.quarkus.datasource.jdbc.max-lifetime"))
                .isEqualTo("PT10M");
    }

    @Test
    void shouldPreserveDevAndTestDevServices() {
        assertThat(properties.getProperty("%dev.quarkus.datasource.devservices.enabled"))
                .isEqualTo("true");
        assertThat(properties.getProperty("%test.quarkus.datasource.devservices.enabled"))
                .isEqualTo("true");
    }
}
