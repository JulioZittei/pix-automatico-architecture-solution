package br.com.anybank.pixautomatico.queryservice.infrastructure.config;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.util.List;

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
            var pix = config.authorizationQueryService(provider, clock);
            var dda = config.ddaAuthorizationQueryService(provider, clock);
            var seguro = config.seguroAuthorizationQueryService(provider, clock);
            var emprestimo = config.emprestimoAuthorizationQueryService(provider, clock);
            var factory = config.authorizationQueryUseCaseFactory(List.of(pix, dda, seguro, emprestimo));

            assertThat(factory.resolve("PIX_AUTOMATICO")).isSameAs(pix);
            assertThat(factory.resolve("DDA")).isSameAs(dda);
            assertThat(factory.resolve("SEGURO")).isSameAs(seguro);
            assertThat(factory.resolve("EMPRESTIMO")).isSameAs(emprestimo);
        }

        QueryDynamoDbProperties defaultProps = new QueryDynamoDbProperties("", null, null, null, null);
        try (DynamoDbClient defaultClient = config.dynamoDbClient(defaultProps)) {
            assertThat(defaultClient).isNotNull();
            assertThat(config.authorizationsQueryProvider(defaultClient, defaultProps)).isNotNull();
        }
    }
}
