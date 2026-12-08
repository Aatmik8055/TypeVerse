package com.typeverse.config;

import com.typeverse.security.PlayerAuthenticationInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final PlayerAuthenticationInterceptor playerAuthenticationInterceptor;
    private final String[] allowedOriginPatterns;

    public CorsConfig(PlayerAuthenticationInterceptor playerAuthenticationInterceptor,
                      @Value("${app.cors.allowed-origins:*}") String allowedOrigins) {
        this.playerAuthenticationInterceptor = playerAuthenticationInterceptor;
        this.allowedOriginPatterns = parseOriginPatterns(allowedOrigins);
    }

    /**
     * Splits a comma-separated CORS/WebSocket origins property into trimmed non-empty patterns.
     */
    static String[] parseOriginPatterns(String allowedOrigins) {
        if (allowedOrigins == null || allowedOrigins.isBlank()) {
            return new String[]{"*"};
        }
        String[] patterns = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
        return patterns.length > 0 ? patterns : new String[]{"*"};
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(allowedOriginPatterns)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH", "HEAD")
                .allowedHeaders("*")
                .exposedHeaders("Authorization", "X-Player-Token")
                .allowCredentials(true)
                .maxAge(3600);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(playerAuthenticationInterceptor)
                .addPathPatterns("/api/**");
    }
}