package br.com.anybank.pixautomatico.authorizationapi.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.services")
public record DownstreamServicesProperties(
        String commandBaseUrl,
        String queryBaseUrl
) {
}

