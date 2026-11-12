package br.com.anybank.pixautomatico.commandservice.infrastructure.config;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class CommandWiringConfigTest {

    @Test
    void shouldWireCommandBeansWithAndWithoutCustomEndpoint() {
        CommandWiringConfig config = new CommandWiringConfig();
        JsonMapper mapper = JsonMapper.builder().build();

        DynamoDbProperties customProps = new DynamoDbProperties(
                "http://localhost:4566",
                "us-east-1",
                "test",
                "test",
                "pix-authorizations-state",
                "pix-authorization-events"
        );
        try (DynamoDbClient customClient = config.dynamoDbClient(customProps)) {
            assertThat(customClient).isNotNull();
            var names = config.dynamoDbTableNames(customProps);
            var assembler = config.authorizationPersistenceEntityAssembler();
            var disassembler = config.authorizationPersistenceEntityDisassembler();
            var repo = config.authorizations(customClient, names, assembler, disassembler);
            var hasher = config.payloadHasher();
            var uow = config.commandUnitOfWork(customClient, names, assembler, disassembler, hasher, mapper);
            var msgFactory = config.outboundMessageFactory(mapper);
            var clock = config.systemClock();

            assertThat(config.receiveAuthorizationRequestCommandService(repo, uow, msgFactory, clock)).isNotNull();
            assertThat(config.upsertQrCodeAuthorizationCommandService(repo, uow, clock)).isNotNull();
            assertThat(config.confirmAuthorizationCommandService(repo, uow, msgFactory, clock)).isNotNull();
            assertThat(config.rejectAuthorizationCommandService(repo, uow, msgFactory, clock)).isNotNull();
            assertThat(config.cancelAuthorizationCommandService(repo, uow, msgFactory, clock)).isNotNull();
            assertThat(config.acknowledgeAuthorizationCommandService(repo, uow, msgFactory, clock)).isNotNull();
            assertThat(config.expireAuthorizationCommandService(repo, uow, clock)).isNotNull();
        }

        DynamoDbProperties defaultProps = new DynamoDbProperties(
                "",
                "sa-east-1",
                "test",
                "test",
                null,
                null
        );
        try (DynamoDbClient defaultClient = config.dynamoDbClient(defaultProps)) {
            assertThat(defaultClient).isNotNull();
            var defaultNames = config.dynamoDbTableNames(defaultProps);
            assertThat(defaultNames.stateTableName()).isEqualTo("pix-authorizations-state");
            assertThat(defaultNames.eventsTableName()).isEqualTo("pix-authorization-events");
        }
    }
}

