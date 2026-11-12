package br.com.anybank.pixautomatico.authorizationapi.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class HttpClientsConfig {

    @Bean("commandRestClient")
    public RestClient commandRestClient(RestClient.Builder builder, DownstreamServicesProperties properties) {
        String baseUrl = hasText(properties.commandBaseUrl())
                ? properties.commandBaseUrl()
                : "http://localhost:8081";
        return builder.clone().baseUrl(baseUrl).build();
    }

    @Bean("queryRestClient")
    public RestClient queryRestClient(RestClient.Builder builder, DownstreamServicesProperties properties) {
        String baseUrl = hasText(properties.queryBaseUrl())
                ? properties.queryBaseUrl()
                : "http://localhost:8082";
        return builder.clone().baseUrl(baseUrl).build();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}

