package io.github.windowispark.rightsalert.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * OpenDART 설정. api-key는 .env의 DART_API_KEY에서 온다.
 */
@ConfigurationProperties(prefix = "dart")
public record DartProperties(String apiKey, String baseUrl) {

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }
}
