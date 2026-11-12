package br.com.anybank.pixautomatico.queryservice.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.aws.dynamodb")
public record QueryDynamoDbProperties(
        String endpoint,
        String region,
        String accessKey,
        String secretKey,
        String stateTableName
) {
}

