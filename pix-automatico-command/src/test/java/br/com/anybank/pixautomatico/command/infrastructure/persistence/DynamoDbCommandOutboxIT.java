package br.com.anybank.pixautomatico.command.infrastructure.persistence;

import br.com.anybank.pixautomatico.command.application.CancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.ConfirmAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.ExpireAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.ReceiveAuthorizationRequestCommandService;
import br.com.anybank.pixautomatico.command.application.UpsertQrCodeAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CancelAuthorizationByPayerInput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.command.application.dto.ConfirmAuthorizationInput;
import br.com.anybank.pixautomatico.command.application.dto.CreditorData;
import br.com.anybank.pixautomatico.command.application.dto.PayerData;
import br.com.anybank.pixautomatico.command.application.dto.ReceiveAuthorizationRequestInput;
import br.com.anybank.pixautomatico.command.application.dto.UpsertQrCodeAuthorizationInput;
import br.com.anybank.pixautomatico.command.infrastructure.messaging.OutboundMessageFactory;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.IdempotencyConflictException;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationEvent;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.GlobalSecondaryIndex;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.Projection;
import software.amazon.awssdk.services.dynamodb.model.ProjectionType;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.dynamodb.model.StreamSpecification;
import software.amazon.awssdk.services.dynamodb.model.StreamViewType;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class DynamoDbCommandOutboxIT {

    @Container
    static final LocalStackContainer LOCALSTACK = new LocalStackContainer(
            DockerImageName.parse("localstack/localstack:4.12.0")
    );

    private static DynamoDbClient dynamoDbClient;
    private static DynamoDbTableNames tableNames;
    private static AuthorizationsCommandPersistenceProvider repository;
    private static DynamoDbCommandUnitOfWork unitOfWork;

    @BeforeAll
    static void setUpTables() {
        dynamoDbClient = DynamoDbClient.builder()
                .endpointOverride(LOCALSTACK.getEndpoint())
                .region(Region.of(LOCALSTACK.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(LOCALSTACK.getAccessKey(), LOCALSTACK.getSecretKey())
                ))
                .build();

        tableNames = DynamoDbTableNames.defaults();
        dynamoDbClient.createTable(CreateTableRequest.builder()
                .tableName(tableNames.stateTableName())
                .attributeDefinitions(
                        AttributeDefinition.builder().attributeName("recurrenceUuid").attributeType(ScalarAttributeType.S).build(),
                        AttributeDefinition.builder().attributeName("recurrenceId").attributeType(ScalarAttributeType.S).build(),
                        AttributeDefinition.builder().attributeName("payerDocument").attributeType(ScalarAttributeType.S).build(),
                        AttributeDefinition.builder().attributeName("gsiStatusSortKey").attributeType(ScalarAttributeType.S).build(),
                        AttributeDefinition.builder().attributeName("status").attributeType(ScalarAttributeType.S).build(),
                        AttributeDefinition.builder().attributeName("requestExpiresAtEpochMillis").attributeType(ScalarAttributeType.N).build()
                )
                .keySchema(
                        KeySchemaElement.builder().attributeName("recurrenceUuid").keyType(KeyType.HASH).build(),
                        KeySchemaElement.builder().attributeName("recurrenceId").keyType(KeyType.RANGE).build()
                )
                .globalSecondaryIndexes(
                        GlobalSecondaryIndex.builder()
                                .indexName("gsi-payer-status")
                                .keySchema(
                                        KeySchemaElement.builder().attributeName("payerDocument").keyType(KeyType.HASH).build(),
                                        KeySchemaElement.builder().attributeName("gsiStatusSortKey").keyType(KeyType.RANGE).build()
                                )
                                .projection(Projection.builder().projectionType(ProjectionType.ALL).build())
                                .build(),
                        GlobalSecondaryIndex.builder()
                                .indexName("gsi-status-expiration")
                                .keySchema(
                                        KeySchemaElement.builder().attributeName("status").keyType(KeyType.HASH).build(),
                                        KeySchemaElement.builder().attributeName("requestExpiresAtEpochMillis").keyType(KeyType.RANGE).build()
                                )
                                .projection(Projection.builder().projectionType(ProjectionType.ALL).build())
                                .build()
                )
                .billingMode(BillingMode.PAY_PER_REQUEST)
                .build());

        dynamoDbClient.createTable(CreateTableRequest.builder()
                .tableName(tableNames.eventsTableName())
                .attributeDefinitions(
                        AttributeDefinition.builder().attributeName("recurrenceUuid").attributeType(ScalarAttributeType.S).build(),
                        AttributeDefinition.builder().attributeName("idempotencyKey").attributeType(ScalarAttributeType.S).build()
                )
                .keySchema(
                        KeySchemaElement.builder().attributeName("recurrenceUuid").keyType(KeyType.HASH).build(),
                        KeySchemaElement.builder().attributeName("idempotencyKey").keyType(KeyType.RANGE).build()
                )
                .streamSpecification(StreamSpecification.builder()
                        .streamEnabled(true)
                        .streamViewType(StreamViewType.NEW_IMAGE)
                        .build())
                .billingMode(BillingMode.PAY_PER_REQUEST)
                .build());

        var assembler = new AuthorizationPersistenceEntityAssembler();
        var disassembler = new AuthorizationPersistenceEntityDisassembler();
        JsonMapper mapper = JsonMapper.builder().build();
        repository = new AuthorizationsCommandPersistenceProvider(dynamoDbClient, tableNames, assembler, disassembler);
        unitOfWork = new DynamoDbCommandUnitOfWork(
                dynamoDbClient, tableNames, assembler, disassembler, new PayloadHasher(), mapper
        );
    }

    @Test
    void shouldPersistAtomicallyWithUuidKeysReplayIdempotentlyRefreshQrAndConfirm() {
        Clock clock = Clock.systemUTC();
        JsonMapper mapper = JsonMapper.builder().build();
        var qrService = new UpsertQrCodeAuthorizationCommandService(repository, unitOfWork, clock);
        var confirmService = new ConfirmAuthorizationCommandService(
                repository, unitOfWork, new OutboundMessageFactory(mapper), clock
        );

        String recIdStr = "RR1234567820260501IT000000001";
        UpsertQrCodeAuthorizationInput scan1 = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("idem-it-scan-1")
                .journey(2)
                .recurrenceId(recIdStr)
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.now().plusDays(10))
                .amount(new BigDecimal("45.00"))
                .creditor(new CreditorData("Streaming IT", "11222333000181", "12345678"))
                .payer(new PayerData("52998224725", "0001", "123456", "87654321"))
                .contractNumber("CT-IT-1")
                .build();

        CommandExecutionResult<AuthorizationCommandOutput> r1 = qrService.execute(scan1);
        assertThat(r1.replayedFromIdempotency()).isFalse();
        assertThat(r1.output().status()).isEqualTo("PENDING");

        UUID expectedRecUuid = DeterministicUuid.fromRecurrenceId(new RecurrenceId(recIdStr));
        assertThat(r1.output().recurrenceUuid()).isEqualTo(expectedRecUuid.toString());

        assertThat(repository.ofRecurrenceAndAccount(
                new RecurrenceId(recIdStr),
                new PayerAccount("0001", "123456")
        )).isPresent();

        CommandExecutionResult<AuthorizationCommandOutput> replay = qrService.execute(scan1);
        assertThat(replay.replayedFromIdempotency()).isTrue();
        assertThat(replay.output()).isEqualTo(r1.output());

        UpsertQrCodeAuthorizationInput hashConflict = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("idem-it-scan-1")
                .journey(2)
                .recurrenceId(recIdStr)
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.now().plusDays(10))
                .amount(new BigDecimal("99.00"))
                .creditor(new CreditorData("Streaming IT", "11222333000181", "12345678"))
                .payer(new PayerData("52998224725", "0001", "123456", "87654321"))
                .contractNumber("CT-IT-1")
                .build();
        assertThatThrownBy(() -> qrService.execute(hashConflict))
                .isInstanceOf(IdempotencyConflictException.class);

        UpsertQrCodeAuthorizationInput scan2 = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("idem-it-scan-2")
                .journey(2)
                .recurrenceId(recIdStr)
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.now().plusDays(10))
                .amount(new BigDecimal("85.00"))
                .creditor(new CreditorData("Streaming IT", "11222333000181", "12345678"))
                .payer(new PayerData("52998224725", "0001", "123456", "87654321"))
                .contractNumber("CT-IT-1")
                .build();
        qrService.execute(scan2);
        assertThat(repository.ofId(new RecurrenceId(recIdStr)).orElseThrow().fixedAmountValue())
                .isEqualByComparingTo("85.00");

        confirmService.execute(new ConfirmAuthorizationInput("idem-it-confirm-1", recIdStr, 2, "3550308"));
        assertThat(repository.ofId(new RecurrenceId(recIdStr)).orElseThrow().status().name()).isEqualTo("PENDING");
        Optional<AuthorizationEvent> confirmEvent = unitOfWork.findByRecurrenceUuidAndIdempotencyKey(
                expectedRecUuid, new IdempotencyKey("idem-it-confirm-1")
        );
        assertThat(confirmEvent).isPresent();
        assertThat(confirmEvent.get().outboundPayload()).contains("CFDB");
        assertThat(confirmEvent.get().eventType()).isEqualTo("AUTHORIZATION_CONFIRMATION_SENT");
        assertThat(confirmEvent.get().stateSnapshot()).contains("\"creditorName\":\"Streaming IT\"");

        var ackService = new br.com.anybank.pixautomatico.command.application.AcknowledgeAuthorizationCommandService(
                repository, unitOfWork, new OutboundMessageFactory(mapper), clock
        );
        ackService.execute(new br.com.anybank.pixautomatico.command.application.dto.AcknowledgeAuthorizationInput(
                "M2222222212345678901234567890123", "12345678", "IS1234567820260501itack000001",
                "IS8765432120260501itorg000001", recIdStr, true, null
        ));
        assertThat(repository.ofId(new RecurrenceId(recIdStr)).orElseThrow().status().name()).isEqualTo("CONFIRMED");

        UpsertQrCodeAuthorizationInput scanAfterConfirm = UpsertQrCodeAuthorizationInput.builder()
                .idempotencyKey("idem-it-scan-3")
                .journey(2)
                .recurrenceId(recIdStr)
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.now().plusDays(10))
                .amount(new BigDecimal("95.00"))
                .creditor(new CreditorData("Streaming IT", "11222333000181", "12345678"))
                .payer(new PayerData("52998224725", "0001", "123456", "87654321"))
                .contractNumber("CT-IT-1")
                .build();
        assertThatThrownBy(() -> qrService.execute(scanAfterConfirm))
                .isInstanceOf(AuthorizationConflictException.class);

        var cancelService = new CancelAuthorizationCommandService(
                repository, unitOfWork, new OutboundMessageFactory(mapper), clock
        );
        var c1 = cancelService.cancelByPayer(new CancelAuthorizationByPayerInput(
                "idem-it-cancel-1", recIdStr, "SLDB", "52998224725"
        ));
        assertThat(c1.output().status()).isEqualTo("CANCELED");

        var c2 = cancelService.cancelByPayer(new CancelAuthorizationByPayerInput(
                "idem-it-cancel-2", recIdStr, "SLDB", "52998224725"
        ));
        assertThat(c2.output().status()).isEqualTo("CANCELED");

        Instant intakeNow = Instant.parse("2026-10-31T10:00:00Z");
        var receiveService = new ReceiveAuthorizationRequestCommandService(
                repository, unitOfWork, new OutboundMessageFactory(mapper), Clock.fixed(intakeNow, ZoneOffset.UTC)
        );
        String expRecId = "RR1234567820260501ITEXP000001";
        receiveService.execute(ReceiveAuthorizationRequestInput.builder()
                .messageId("M12345678ABCDEFGHIJKLMNOPQRSTUV9")
                .senderIspb("12345678")
                .recurrenceId(expRecId)
                .requestId("SC1234567820260501ITEXP000001")
                .recurrenceType("RCUR")
                .frequency("MNTH")
                .firstCollectionDate(LocalDate.of(2026, 11, 20))
                .mandatory(false)
                .amount(new BigDecimal("49.90"))
                .creditor(new CreditorData("Streaming IT", "11222333000181", "12345678"))
                .payer(new PayerData("52998224725", "0001", "123456", "87654321"))
                .contractNumber("CT-EXP-1")
                .recurrenceCreatedAt(intakeNow)
                .requestCreatedAt(intakeNow)
                .requestExpiresAt(intakeNow.plusSeconds(60))
                .build());

        var expireService = new ExpireAuthorizationCommandService(
                repository, unitOfWork, Clock.fixed(intakeNow.plusSeconds(120), ZoneOffset.UTC)
        );
        int expiredCount = expireService.expireOverduePending(50);
        assertThat(expiredCount).isEqualTo(1);
        assertThat(repository.ofId(new RecurrenceId(expRecId)).orElseThrow().status().name()).isEqualTo("EXPIRED");
    }
}

