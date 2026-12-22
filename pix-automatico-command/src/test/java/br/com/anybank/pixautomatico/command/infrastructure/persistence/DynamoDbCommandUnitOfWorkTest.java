package br.com.anybank.pixautomatico.command.infrastructure.persistence;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.IdempotencyConflictException;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationStatus;
import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.Money;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.OutboundMessageSample;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.CancellationReason;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsResponse;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DynamoDbCommandUnitOfWorkTest {

    @Mock
    private DynamoDbClient dynamoDbClient;

    private JsonMapper jsonMapper;
    private DynamoDbCommandUnitOfWork unitOfWork;

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();
        DynamoDbTableNames tableNames = new DynamoDbTableNames("pix-authorizations-state", "pix-authorization-events");
        AuthorizationPersistenceEntityAssembler assembler = new AuthorizationPersistenceEntityAssembler();
        AuthorizationPersistenceEntityDisassembler disassembler = new AuthorizationPersistenceEntityDisassembler();
        PayloadHasher hasher = new PayloadHasher(jsonMapper);
        unitOfWork = new DynamoDbCommandUnitOfWork(dynamoDbClient, tableNames, assembler, disassembler, hasher, jsonMapper);
    }

    private Authorization sampleAuthorization() {
        return Authorization.receiveRequest(
                new RecurrenceId("RR2222222220261030njua7shf40k"),
                new RequestId("SC2222222220261031np8c7shf40k"),
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 11, 15), LocalDate.of(2027, 11, 15)),
                false,
                new AmountPolicy(new Money(new BigDecimal("99.90")), null),
                new Creditor("Streaming S.A.", new Document("11222333000181"), new Ispb("22222222")),
                new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                null,
                new ContractReference("CONTR-001", "Plano Mensal"),
                Instant.parse("2026-10-30T09:00:00Z"),
                Instant.parse("2026-10-31T10:00:00Z"),
                Instant.parse("2026-11-10T10:00:00Z")
        );
    }

    @Test
    void should_PersistStateAndOutboxAtomicallyWithDeterministicUuidKeys_When_NewCommandExecuted() {
        Authorization auth = sampleAuthorization();
        UUID recurrenceUuid = auth.recurrenceUuid();
        IdempotencyKey idempotencyKey = new IdempotencyKey("SC2222222220261031np8c7shf40k");
        Map<String, String> payload = Map.of("requestId", idempotencyKey.value());

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());
        when(dynamoDbClient.transactWriteItems(any(TransactWriteItemsRequest.class)))
                .thenReturn(TransactWriteItemsResponse.builder().build());

        AuthorizationCommandOutput expectedOutput = AuthorizationCommandOutput.fromAuthorization(auth, true, "PDNG", null);

        CommandExecutionResult<AuthorizationCommandOutput> result = unitOfWork.executeIdempotent(
                recurrenceUuid,
                idempotencyKey,
                payload,
                () -> CommandOutcome.stateAndEvent(
                        auth,
                        "AUTHORIZATION_REQUEST_ACCEPTED",
                        auth.id().value(),
                        expectedOutput,
                        OutboundMessageSample.DEST_RESPONSE,
                        "{\"accepted\":true}",
                        Instant.parse("2026-10-31T10:00:00Z")
                )
        );

        assertThat(result.replayedFromIdempotency()).isFalse();
        assertThat(result.output().recurrenceId()).isEqualTo("RR2222222220261030njua7shf40k");
        assertThat(result.output().recurrenceUuid()).isEqualTo(recurrenceUuid.toString());
        assertThat(result.output().accountUuid()).isEqualTo(DeterministicUuid.fromPayerAccount(auth.payer().account()).toString());

        ArgumentCaptor<TransactWriteItemsRequest> captor = ArgumentCaptor.forClass(TransactWriteItemsRequest.class);
        verify(dynamoDbClient).transactWriteItems(captor.capture());
        assertThat(captor.getValue().transactItems()).hasSize(2);
    }

    @Test
    void should_BuildDeleteAndPutAndSiblingConditionCheck_When_QrCodeRotatesSortKey() {
        Authorization qrAuth = Authorization.scanQrCode(
                new RecurrenceId("RR2222222220261030njua7shf40k"),
                JourneyType.JOURNEY_2,
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 11, 15), null),
                new AmountPolicy(new Money(new BigDecimal("49.90")), null),
                new Creditor("Streaming S.A.", new Document("11222333000181"), new Ispb("22222222")),
                new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                null,
                new ContractReference("CONTR-001", "Plano"),
                Instant.parse("2026-10-30T09:00:00Z"),
                Instant.parse("2026-10-31T10:00:00Z")
        );
        AuthorizationPersistenceEntityAssembler assembler = new AuthorizationPersistenceEntityAssembler();
        AuthorizationPersistenceEntityDisassembler disassembler = new AuthorizationPersistenceEntityDisassembler();
        Authorization persistedQr = disassembler.toDomain(assembler.toAttributeMap(qrAuth, 1L));
        String oldSortKey = persistedQr.sortKeyValue();

        persistedQr.refreshFromQrCode(
                JourneyType.JOURNEY_2,
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 11, 15), null),
                new AmountPolicy(new Money(new BigDecimal("79.90")), null),
                new Creditor("Streaming S.A.", new Document("11222333000181"), new Ispb("22222222")),
                new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                null,
                new ContractReference("CONTR-001", "Plano Gold"),
                Instant.parse("2026-10-31T10:05:00Z")
        );

        Authorization sibling = disassembler.toDomain(assembler.toAttributeMap(sampleAuthorization(), 1L));

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());
        when(dynamoDbClient.transactWriteItems(any(TransactWriteItemsRequest.class)))
                .thenReturn(TransactWriteItemsResponse.builder().build());

        AuthorizationCommandOutput output = AuthorizationCommandOutput.fromAuthorization(persistedQr, null, null, null);
        unitOfWork.executeIdempotent(
                persistedQr.recurrenceUuid(),
                new IdempotencyKey("idem-qr-rotate"),
                Map.of("amount", "79.90"),
                () -> CommandOutcome.stateAndEventWithSiblings(
                        persistedQr,
                        List.of(sibling),
                        "QR_CODE_AUTHORIZATION_REFRESHED",
                        persistedQr.id().value(),
                        output,
                        br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination.NONE,
                        null,
                        Instant.parse("2026-10-31T10:05:00Z")
                )
        );

        ArgumentCaptor<TransactWriteItemsRequest> captor = ArgumentCaptor.forClass(TransactWriteItemsRequest.class);
        verify(dynamoDbClient).transactWriteItems(captor.capture());
        var txItems = captor.getValue().transactItems();
        assertThat(txItems).hasSize(4);
        assertThat(txItems.get(0).delete()).isNotNull();
        assertThat(txItems.get(0).delete().key().get("requestId").s()).isEqualTo(oldSortKey);
        assertThat(txItems.get(1).put()).isNotNull();
        assertThat(txItems.get(1).put().item().get("requestId").s()).isEqualTo(persistedQr.sortKeyValue());
        assertThat(txItems.get(2).conditionCheck()).isNotNull();
        assertThat(txItems.get(3).put()).isNotNull();
    }

    @Test
    void should_ReturnReplayedSnapshotWithoutWriting_When_SameIdempotencyKeyAndSamePayloadHashExist() {
        Authorization auth = sampleAuthorization();
        UUID recurrenceUuid = auth.recurrenceUuid();
        IdempotencyKey idempotencyKey = new IdempotencyKey("SC2222222220261031np8c7shf40k");
        Map<String, String> payload = Map.of("requestId", idempotencyKey.value());
        PayloadHasher hasher = new PayloadHasher(jsonMapper);
        AuthorizationCommandOutput storedOutput = AuthorizationCommandOutput.fromAuthorization(auth, true, "PDNG", null);
        String snapshotJson = jsonMapper.writeValueAsString(storedOutput);

        Map<String, AttributeValue> storedEventItem = Map.ofEntries(
                Map.entry("recurrenceUuid", AttributeValue.fromS(recurrenceUuid.toString())),
                Map.entry("idempotencyKey", AttributeValue.fromS(idempotencyKey.value())),
                Map.entry("eventId", AttributeValue.fromS(UUID.randomUUID().toString())),
                Map.entry("eventType", AttributeValue.fromS("AUTHORIZATION_REQUEST_ACCEPTED")),
                Map.entry("recurrenceId", AttributeValue.fromS(auth.id().value())),
                Map.entry("payloadHash", AttributeValue.fromS(hasher.hash(payload))),
                Map.entry("responseSnapshot", AttributeValue.fromS(snapshotJson)),
                Map.entry("stateSnapshot", AttributeValue.fromS("{}")),
                Map.entry("outboundDestination", AttributeValue.fromS("AUTHORIZATION_RESPONSE_OUTBOUND")),
                Map.entry("createdAt", AttributeValue.fromS("2026-10-31T10:00:00Z")),
                Map.entry("ttl", AttributeValue.fromN("1794000000"))
        );

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(storedEventItem).build());

        CommandExecutionResult<AuthorizationCommandOutput> result = unitOfWork.executeIdempotent(
                recurrenceUuid,
                idempotencyKey,
                payload,
                () -> {
                    throw new AssertionError("Should not execute supplier on idempotent replay");
                }
        );

        assertThat(result.replayedFromIdempotency()).isTrue();
        assertThat(result.output().status()).isEqualTo("PENDING");
        verify(dynamoDbClient, never()).transactWriteItems(any(TransactWriteItemsRequest.class));
    }

    @Test
    void should_ThrowIdempotencyConflictException_When_SameIdempotencyKeyArrivesWithDifferentPayloadHash() {
        UUID recurrenceUuid = UUID.randomUUID();
        IdempotencyKey idempotencyKey = new IdempotencyKey("idem-conflict-01");

        Map<String, AttributeValue> storedEventItem = Map.ofEntries(
                Map.entry("recurrenceUuid", AttributeValue.fromS(recurrenceUuid.toString())),
                Map.entry("idempotencyKey", AttributeValue.fromS(idempotencyKey.value())),
                Map.entry("eventId", AttributeValue.fromS(UUID.randomUUID().toString())),
                Map.entry("eventType", AttributeValue.fromS("QR_CODE_SCANNED")),
                Map.entry("recurrenceId", AttributeValue.fromS("RR2222222220261030njua7shf40k")),
                Map.entry("payloadHash", AttributeValue.fromS("different-sha256-hash")),
                Map.entry("responseSnapshot", AttributeValue.fromS("{}")),
                Map.entry("stateSnapshot", AttributeValue.fromS("{}")),
                Map.entry("outboundDestination", AttributeValue.fromS("NONE")),
                Map.entry("createdAt", AttributeValue.fromS("2026-10-31T10:00:00Z")),
                Map.entry("ttl", AttributeValue.fromN("1794000000"))
        );

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(storedEventItem).build());

        assertThatExceptionOfType(IdempotencyConflictException.class).isThrownBy(() ->
                unitOfWork.executeIdempotent(
                        recurrenceUuid,
                        idempotencyKey,
                        Map.of("newField", "changed"),
                        () -> null
                ));
    }

    @Test
    void should_ReplayExistingResponse_When_ConcurrentRaceTriggersTransactionCanceledException() {
        Authorization auth = sampleAuthorization();
        UUID recurrenceUuid = auth.recurrenceUuid();
        IdempotencyKey idempotencyKey = new IdempotencyKey("race-key-01");
        Map<String, String> payload = Map.of("key", "value");
        PayloadHasher hasher = new PayloadHasher(jsonMapper);
        AuthorizationCommandOutput storedOutput = AuthorizationCommandOutput.fromAuthorization(auth, true, "PDNG", null);

        Map<String, AttributeValue> storedEventItem = Map.ofEntries(
                Map.entry("recurrenceUuid", AttributeValue.fromS(recurrenceUuid.toString())),
                Map.entry("idempotencyKey", AttributeValue.fromS(idempotencyKey.value())),
                Map.entry("eventId", AttributeValue.fromS(UUID.randomUUID().toString())),
                Map.entry("eventType", AttributeValue.fromS("AUTHORIZATION_REQUEST_ACCEPTED")),
                Map.entry("recurrenceId", AttributeValue.fromS(auth.id().value())),
                Map.entry("payloadHash", AttributeValue.fromS(hasher.hash(payload))),
                Map.entry("responseSnapshot", AttributeValue.fromS(jsonMapper.writeValueAsString(storedOutput))),
                Map.entry("stateSnapshot", AttributeValue.fromS("{}")),
                Map.entry("outboundDestination", AttributeValue.fromS("AUTHORIZATION_RESPONSE_OUTBOUND")),
                Map.entry("createdAt", AttributeValue.fromS("2026-10-31T10:00:00Z")),
                Map.entry("ttl", AttributeValue.fromN("1794000000"))
        );

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build())
                .thenReturn(GetItemResponse.builder().item(storedEventItem).build());

        when(dynamoDbClient.transactWriteItems(any(TransactWriteItemsRequest.class)))
                .thenThrow(TransactionCanceledException.builder()
                        .cancellationReasons(
                                CancellationReason.builder().code("None").build(),
                                CancellationReason.builder().code("ConditionalCheckFailed").build()
                        )
                        .message("ConditionalCheckFailed")
                        .build());

        CommandExecutionResult<AuthorizationCommandOutput> result = unitOfWork.executeIdempotent(
                recurrenceUuid,
                idempotencyKey,
                payload,
                () -> CommandOutcome.stateAndEvent(
                        auth,
                        "AUTHORIZATION_REQUEST_ACCEPTED",
                        auth.id().value(),
                        storedOutput,
                        OutboundMessageSample.DEST_RESPONSE,
                        "{\"accepted\":true}",
                        Instant.parse("2026-10-31T10:00:00Z")
                )
        );

        assertThat(result.replayedFromIdempotency()).isTrue();
        assertThat(result.output().recurrenceId()).isEqualTo(auth.id().value());
    }

    @Test
    void should_AssembleAndDisassembleAuthorizationRoundTripPreservingAllFields() {
        Authorization auth = sampleAuthorization();
        auth.requestConfirmation(new MunicipalityCode("3550308"), JourneyType.JOURNEY_1, Instant.parse("2026-10-31T12:00:00Z"));
        auth.confirmByReceiver(Instant.parse("2026-10-31T12:30:00Z"));
        AuthorizationPersistenceEntityAssembler assembler = new AuthorizationPersistenceEntityAssembler();
        AuthorizationPersistenceEntityDisassembler disassembler = new AuthorizationPersistenceEntityDisassembler();

        Map<String, AttributeValue> item = assembler.toAttributeMap(auth, 2L);
        Authorization restored = disassembler.toDomain(item);

        assertThat(restored.id()).isEqualTo(auth.id());
        assertThat(restored.sortKeyValue()).isEqualTo(auth.sortKeyValue());
        assertThat(restored.confirmationStatusInformationIdValue()).isEqualTo(auth.confirmationStatusInformationIdValue());
        assertThat(restored.status()).isEqualTo(AuthorizationStatus.CONFIRMED);
        assertThat(restored.payerMunicipalityCodeValue()).isEqualTo("3550308");
        assertThat(restored.version()).isEqualTo(2L);
        assertThat(item.get("gsiStatusSortKey").s()).startsWith("CONFIRMED#").endsWith("#" + auth.sortKeyValue());
    }

    @Test
    void should_ThrowAuthorizationConflictException_When_OptimisticLockFailsWithoutEventPresent() {
        Authorization auth = sampleAuthorization();
        UUID recurrenceUuid = auth.recurrenceUuid();
        IdempotencyKey idempotencyKey = new IdempotencyKey("opt-lock-01");

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build())
                .thenReturn(GetItemResponse.builder().build());

        when(dynamoDbClient.transactWriteItems(any(TransactWriteItemsRequest.class)))
                .thenThrow(TransactionCanceledException.builder().message("Optimistic lock conflict").build());

        assertThatExceptionOfType(AuthorizationConflictException.class).isThrownBy(() ->
                unitOfWork.executeIdempotent(
                        recurrenceUuid,
                        idempotencyKey,
                        Map.of("k", "v"),
                        () -> CommandOutcome.stateAndEvent(
                                auth,
                                "AUTHORIZATION_CONFIRMED",
                                auth.id().value(),
                                AuthorizationCommandOutput.fromAuthorization(auth, true, "CFDB", null),
                                OutboundMessageSample.DEST_RESPONSE,
                                "{}",
                                Instant.parse("2026-10-31T12:00:00Z")
                        )
                ));
    }
}
