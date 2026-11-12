package br.com.anybank.pixautomatico.queryservice.infrastructure.config;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import static org.assertj.core.api.Assertions.assertThat;

class QueryWiringConfigTest {

    @Test
    void shouldWireQueryBeansWithAndWithoutCustomEndpoint() {
        QueryWiringConfig config = new QueryWiringConfig();

        QueryDynamoDbProperties customProps = new QueryDynamoDbProperties(
                "http://localhost:4566",
                "us-east-1",
                "test",
                "test",
                "pix-authorizations-state"
        );
        try (DynamoDbClient customClient = config.dynamoDbClient(customProps)) {
            assertThat(customClient).isNotNull();
            var provider = config.authorizationsQueryProvider(customClient, customProps);
            var clock = config.systemClock();
            assertThat(config.authorizationQueryService(provider, clock)).isNotNull();
        }

        QueryDynamoDbProperties defaultProps = new QueryDynamoDbProperties("", null, null, null, null);
        try (DynamoDbClient defaultClient = config.dynamoDbClient(defaultProps)) {
            assertThat(defaultClient).isNotNull();
            assertThat(config.authorizationsQueryProvider(defaultClient, defaultProps)).isNotNull();
        }
    }
}

