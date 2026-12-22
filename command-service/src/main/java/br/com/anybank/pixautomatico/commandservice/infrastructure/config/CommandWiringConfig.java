package br.com.anybank.pixautomatico.commandservice.infrastructure.config;

import br.com.anybank.pixautomatico.command.application.AcknowledgeAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.AuthorizationCommandUseCaseFactory;
import br.com.anybank.pixautomatico.command.application.CancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.ConfirmAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.DdaCancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.DdaCreateAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.EmprestimoCancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.EmprestimoCreateAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.ExpireAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.ReceiveAuthorizationRequestCommandService;
import br.com.anybank.pixautomatico.command.application.RejectAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.SeguroCancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.SeguroCreateAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.UpsertQrCodeAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.CancelAuthorizationByPayerUseCase;
import br.com.anybank.pixautomatico.command.application.ConfirmAuthorizationUseCase;
import br.com.anybank.pixautomatico.command.application.CreateAuthorizationUseCase;
import br.com.anybank.pixautomatico.command.application.RejectAuthorizationUseCase;
import br.com.anybank.pixautomatico.command.infrastructure.messaging.OutboundMessageFactory;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.AuthorizationPersistenceEntityAssembler;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.AuthorizationPersistenceEntityDisassembler;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.AuthorizationsCommandPersistenceProvider;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.CommandUnitOfWork;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.DynamoDbCommandUnitOfWork;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.DynamoDbTableNames;
import br.com.anybank.pixautomatico.command.infrastructure.persistence.PayloadHasher;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.time.Clock;
import java.util.List;

@Configuration
public class CommandWiringConfig {

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    @Bean
    public DynamoDbClient dynamoDbClient(DynamoDbProperties properties) {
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
    public DynamoDbTableNames dynamoDbTableNames(DynamoDbProperties properties) {
        String stateTable = hasText(properties.stateTableName())
                ? properties.stateTableName()
                : DynamoDbTableNames.defaults().stateTableName();
        String eventsTable = hasText(properties.eventsTableName())
                ? properties.eventsTableName()
                : DynamoDbTableNames.defaults().eventsTableName();
        return new DynamoDbTableNames(stateTable, eventsTable);
    }

    @Bean
    public AuthorizationPersistenceEntityAssembler authorizationPersistenceEntityAssembler() {
        return new AuthorizationPersistenceEntityAssembler();
    }

    @Bean
    public AuthorizationPersistenceEntityDisassembler authorizationPersistenceEntityDisassembler() {
        return new AuthorizationPersistenceEntityDisassembler();
    }

    @Bean
    public Authorizations authorizations(
            DynamoDbClient dynamoDbClient,
            DynamoDbTableNames tableNames,
            AuthorizationPersistenceEntityAssembler assembler,
            AuthorizationPersistenceEntityDisassembler disassembler
    ) {
        return new AuthorizationsCommandPersistenceProvider(dynamoDbClient, tableNames, assembler, disassembler);
    }

    @Bean
    public PayloadHasher payloadHasher() {
        return new PayloadHasher();
    }

    @Bean
    public CommandUnitOfWork commandUnitOfWork(
            DynamoDbClient dynamoDbClient,
            DynamoDbTableNames tableNames,
            AuthorizationPersistenceEntityAssembler assembler,
            AuthorizationPersistenceEntityDisassembler disassembler,
            PayloadHasher payloadHasher,
            JsonMapper jsonMapper
    ) {
        return new DynamoDbCommandUnitOfWork(
                dynamoDbClient,
                tableNames,
                assembler,
                disassembler,
                payloadHasher,
                jsonMapper
        );
    }

    @Bean
    public OutboundMessageFactory outboundMessageFactory(JsonMapper jsonMapper) {
        return new OutboundMessageFactory(jsonMapper);
    }

    @Bean
    public ReceiveAuthorizationRequestCommandService receiveAuthorizationRequestCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            OutboundMessageFactory messageFactory,
            Clock clock
    ) {
        return new ReceiveAuthorizationRequestCommandService(authorizations, unitOfWork, messageFactory, clock);
    }

    @Bean
    public UpsertQrCodeAuthorizationCommandService upsertQrCodeAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        return new UpsertQrCodeAuthorizationCommandService(authorizations, unitOfWork, clock);
    }

    @Bean
    public DdaCreateAuthorizationCommandService ddaCreateAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        return new DdaCreateAuthorizationCommandService(authorizations, unitOfWork, clock);
    }

    @Bean
    public SeguroCreateAuthorizationCommandService seguroCreateAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        return new SeguroCreateAuthorizationCommandService(authorizations, unitOfWork, clock);
    }

    @Bean
    public EmprestimoCreateAuthorizationCommandService emprestimoCreateAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        return new EmprestimoCreateAuthorizationCommandService(authorizations, unitOfWork, clock);
    }

    @Bean
    public ConfirmAuthorizationCommandService confirmAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            OutboundMessageFactory messageFactory,
            Clock clock
    ) {
        return new ConfirmAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
    }

    @Bean
    public RejectAuthorizationCommandService rejectAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            OutboundMessageFactory messageFactory,
            Clock clock
    ) {
        return new RejectAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
    }

    @Bean
    public CancelAuthorizationCommandService cancelAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            OutboundMessageFactory messageFactory,
            Clock clock
    ) {
        return new CancelAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
    }

    @Bean
    public DdaCancelAuthorizationCommandService ddaCancelAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        return new DdaCancelAuthorizationCommandService(authorizations, unitOfWork, clock);
    }

    @Bean
    public SeguroCancelAuthorizationCommandService seguroCancelAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        return new SeguroCancelAuthorizationCommandService(authorizations, unitOfWork, clock);
    }

    @Bean
    public EmprestimoCancelAuthorizationCommandService emprestimoCancelAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        return new EmprestimoCancelAuthorizationCommandService(authorizations, unitOfWork, clock);
    }

    @Bean
    public AuthorizationCommandUseCaseFactory authorizationCommandUseCaseFactory(
            List<CreateAuthorizationUseCase> createUseCases,
            List<CancelAuthorizationByPayerUseCase> cancelUseCases,
            List<ConfirmAuthorizationUseCase> confirmUseCases,
            List<RejectAuthorizationUseCase> rejectUseCases
    ) {
        return new AuthorizationCommandUseCaseFactory(
                createUseCases,
                cancelUseCases,
                confirmUseCases,
                rejectUseCases
        );
    }

    @Bean
    public AcknowledgeAuthorizationCommandService acknowledgeAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            OutboundMessageFactory messageFactory,
            Clock clock
    ) {
        return new AcknowledgeAuthorizationCommandService(authorizations, unitOfWork, messageFactory, clock);
    }

    @Bean
    public ExpireAuthorizationCommandService expireAuthorizationCommandService(
            Authorizations authorizations,
            CommandUnitOfWork unitOfWork,
            Clock clock
    ) {
        return new ExpireAuthorizationCommandService(authorizations, unitOfWork, clock);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
