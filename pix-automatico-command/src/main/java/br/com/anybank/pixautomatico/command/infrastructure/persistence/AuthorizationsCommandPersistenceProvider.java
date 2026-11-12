package br.com.anybank.pixautomatico.command.infrastructure.persistence;

import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationStatus;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorizations;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RequiredArgsConstructor
public class AuthorizationsCommandPersistenceProvider implements Authorizations {

    private static final String GSI_PAYER_STATUS = "gsi-payer-status";
    private static final String GSI_STATUS_EXPIRATION = "gsi-status-expiration";

    private final DynamoDbClient dynamoDbClient;
    private final DynamoDbTableNames tableNames;
    private final AuthorizationPersistenceEntityAssembler assembler;
    private final AuthorizationPersistenceEntityDisassembler disassembler;

    @Override
    public Optional<Authorization> ofId(RecurrenceId id) {
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(id);
        GetItemResponse response = dynamoDbClient.getItem(GetItemRequest.builder()
                .tableName(tableNames.stateTableName())
                .key(Map.of(
                        "recurrenceUuid", AttributeValue.fromS(recurrenceUuid.toString()),
                        "recurrenceId", AttributeValue.fromS(id.value())
                ))
                .consistentRead(true)
                .build());
        if (!response.hasItem() || response.item().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(disassembler.toDomain(response.item()));
    }

    @Override
    public boolean exists(RecurrenceId id) {
        return ofId(id).isPresent();
    }

    @Override
    public void add(Authorization aggregateRoot) {
        long nextVersion = aggregateRoot.version() == null ? 1L : aggregateRoot.version() + 1L;
        dynamoDbClient.putItem(PutItemRequest.builder()
                .tableName(tableNames.stateTableName())
                .item(assembler.toAttributeMap(aggregateRoot, nextVersion))
                .build());
    }

    @Override
    public Optional<Authorization> ofRecurrenceAndAccount(RecurrenceId recurrenceId, PayerAccount payerAccount) {
        UUID expectedAccountUuid = DeterministicUuid.fromPayerAccount(payerAccount);
        return ofId(recurrenceId)
                .filter(auth -> expectedAccountUuid.equals(auth.accountUuid()));
    }

    @Override
    public List<Authorization> byPayerDocumentAndStatus(Document payerDocument, AuthorizationStatus status) {
        QueryRequest.Builder queryBuilder = QueryRequest.builder()
                .tableName(tableNames.stateTableName())
                .indexName(GSI_PAYER_STATUS);

        if (status == null) {
            queryBuilder.keyConditionExpression("payerDocument = :doc")
                    .expressionAttributeValues(Map.of(":doc", AttributeValue.fromS(payerDocument.value())));
            return dynamoDbClient.query(queryBuilder.build()).items().stream()
                    .map(disassembler::toDomain)
                    .toList();
        }

        queryBuilder.keyConditionExpression("payerDocument = :doc AND begins_with(gsiStatusSortKey, :prefix)")
                .expressionAttributeValues(Map.of(
                        ":doc", AttributeValue.fromS(payerDocument.value()),
                        ":prefix", AttributeValue.fromS(status.name() + "#")
                ));
        return dynamoDbClient.query(queryBuilder.build()).items().stream()
                .map(disassembler::toDomain)
                .toList();
    }

    @Override
    public List<Authorization> expiredPendingBefore(Instant referenceTime, int limit) {
        QueryRequest request = QueryRequest.builder()
                .tableName(tableNames.stateTableName())
                .indexName(GSI_STATUS_EXPIRATION)
                .keyConditionExpression("#st = :pending AND requestExpiresAtEpochMillis <= :cutoff")
                .expressionAttributeNames(Map.of("#st", "status"))
                .expressionAttributeValues(Map.of(
                        ":pending", AttributeValue.fromS(AuthorizationStatus.PENDING.name()),
                        ":cutoff", AttributeValue.fromN(Long.toString(referenceTime.toEpochMilli()))
                ))
                .limit(limit)
                .build();
        return dynamoDbClient.query(request).items().stream()
                .map(disassembler::toDomain)
                .toList();
    }
}
