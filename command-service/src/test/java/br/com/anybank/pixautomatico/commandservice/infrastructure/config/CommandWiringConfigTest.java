package br.com.anybank.pixautomatico.commandservice.infrastructure.config;

import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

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

            var receive = config.receiveAuthorizationRequestCommandService(repo, uow, msgFactory, clock);
            var pixCreate = config.upsertQrCodeAuthorizationCommandService(repo, uow, clock);
            var ddaCreate = config.ddaCreateAuthorizationCommandService(repo, uow, clock);
            var seguroCreate = config.seguroCreateAuthorizationCommandService(repo, uow, clock);
            var emprestimoCreate = config.emprestimoCreateAuthorizationCommandService(repo, uow, clock);
            var confirm = config.confirmAuthorizationCommandService(repo, uow, msgFactory, clock);
            var reject = config.rejectAuthorizationCommandService(repo, uow, msgFactory, clock);
            var pixCancel = config.cancelAuthorizationCommandService(repo, uow, msgFactory, clock);
            var ddaCancel = config.ddaCancelAuthorizationCommandService(repo, uow, clock);
            var seguroCancel = config.seguroCancelAuthorizationCommandService(repo, uow, clock);
            var emprestimoCancel = config.emprestimoCancelAuthorizationCommandService(repo, uow, clock);
            var factory = config.authorizationCommandUseCaseFactory(
                    List.of(pixCreate, ddaCreate, seguroCreate, emprestimoCreate),
                    List.of(pixCancel, ddaCancel, seguroCancel, emprestimoCancel),
                    List.of(confirm),
                    List.of(reject)
            );

            assertThat(receive).isNotNull();
            assertThat(factory.forCreation(ProductType.PIX_AUTOMATICO)).isSameAs(pixCreate);
            assertThat(factory.forCreation(ProductType.DDA)).isSameAs(ddaCreate);
            assertThat(factory.forCreation(ProductType.SEGURO)).isSameAs(seguroCreate);
            assertThat(factory.forCreation(ProductType.EMPRESTIMO)).isSameAs(emprestimoCreate);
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
