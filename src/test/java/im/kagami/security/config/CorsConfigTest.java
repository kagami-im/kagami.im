package im.kagami.security.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigTest {

    @Test
    void allowsConfiguredOriginsAndRequiredHeaders() {
        SecurityConfig config = new SecurityConfig(null, null, null, null);
        ReflectionTestUtils.setField(config, "allowedOrigins", new String[] {"https://kagami.im"});

        CorsConfiguration cors = config.corsConfigurationSource()
                .getCorsConfiguration(new MockHttpServletRequest());

        assertThat(cors).isNotNull();
        assertThat(cors.checkOrigin("https://kagami.im")).isEqualTo("https://kagami.im");
        assertThat(cors.checkOrigin("https://evil.example")).isNull();
        assertThat(cors.getAllowedMethods()).contains("GET", "POST", "PUT", "DELETE", "OPTIONS");
        assertThat(cors.getAllowedHeaders()).contains("Authorization", "Content-Type");
        assertThat(cors.getExposedHeaders()).contains("Retry-After");
        assertThat(cors.getAllowCredentials()).isNull();
        assertThat(cors.getMaxAge()).isEqualTo(3600L);
    }
}
