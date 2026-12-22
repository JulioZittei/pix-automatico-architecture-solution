package br.com.anybank.pixautomatico.queryservice.infrastructure.config;

import br.com.anybank.pixautomatico.query.application.AuthorizationQueryService;
import br.com.anybank.pixautomatico.query.application.AuthorizationQueryUseCaseFactory;
import br.com.anybank.pixautomatico.query.application.DdaAuthorizationQueryService;
import br.com.anybank.pixautomatico.query.application.EmprestimoAuthorizationQueryService;
import br.com.anybank.pixautomatico.query.application.SeguroAuthorizationQueryService;
import br.com.anybank.pixautomatico.query.application.usecase.ProductAuthorizationQueryUseCase;
import br.com.anybank.pixautomatico.query.infrastructure.persistence.AuthorizationsQueryProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;

import java.net.URI;
import java.time.Clock;
import java.util.List;

@Configuration
public class QueryWiringConfig {

    private static final String DEFAULT_STATE_TABLE = "pix-authorizations-state";

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    public DynamoDbClient dynamoDbClient(QueryDynamoDbProperties properties) {
        String regionValue = hasText(properties.region()) ? properties.region() : "us-east-1";
        String accessKey = hasText(properties.accessKey()) ? properties.accessKey() : "test";
        String secretKey = hasText(properties.secretKey()) ? properties.secretKey() : "test";

        DynamoDbClientBuilder builder = DynamoDbClient.builder()
                .region(Region.of(regionValue))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)
                ));

        if (hasText(properties.endpoint())) {
            builder.endpointOverride(URI.create(properties.endpoint()));
        }
        return builder.build();
    }

    @Bean
    public AuthorizationsQueryProvider authorizationsQueryProvider(
            DynamoDbClient dynamoDbClient,
            QueryDynamoDbProperties properties
    ) {
        String stateTable = hasText(properties.stateTableName()) ? properties.stateTableName() : DEFAULT_STATE_TABLE;
        return new AuthorizationsQueryProvider(dynamoDbClient, stateTable);
    }

    @Bean
    public AuthorizationQueryService authorizationQueryService(
            AuthorizationsQueryProvider queryProvider,
            Clock clock
    ) {
        return new AuthorizationQueryService(queryProvider, clock);
    }

    @Bean
    public DdaAuthorizationQueryService ddaAuthorizationQueryService(
            AuthorizationsQueryProvider queryProvider,
            Clock clock
    ) {
        return new DdaAuthorizationQueryService(queryProvider, clock);
    }

    @Bean
    public SeguroAuthorizationQueryService seguroAuthorizationQueryService(
            AuthorizationsQueryProvider queryProvider,
            Clock clock
    ) {
        return new SeguroAuthorizationQueryService(queryProvider, clock);
    }

    @Bean
    public EmprestimoAuthorizationQueryService emprestimoAuthorizationQueryService(
            AuthorizationsQueryProvider queryProvider,
            Clock clock
    ) {
        return new EmprestimoAuthorizationQueryService(queryProvider, clock);
    }

    @Bean
    public AuthorizationQueryUseCaseFactory authorizationQueryUseCaseFactory(
            List<ProductAuthorizationQueryUseCase> queryServices
    ) {
        return new AuthorizationQueryUseCaseFactory(queryServices);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
