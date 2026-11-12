package br.com.anybank.pixautomatico.commandservice.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.aws.dynamodb")
public record DynamoDbProperties(
        String endpoint,
        String region,
        String accessKey,
        String secretKey,
        String stateTableName,
        String eventsTableName
) {
}

