package br.com.anybank.pixautomatico.command.infrastructure.persistence;

import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.IdempotencyConflictException;
import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationEvent;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationEvents;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionCheck;
import software.amazon.awssdk.services.dynamodb.model.Delete;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.Put;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Slf4j
@RequiredArgsConstructor
public class DynamoDbCommandUnitOfWork implements CommandUnitOfWork, AuthorizationEvents {

    private final DynamoDbClient dynamoDbClient;
    private final DynamoDbTableNames tableNames;
    private final AuthorizationPersistenceEntityAssembler assembler;
    private final AuthorizationPersistenceEntityDisassembler disassembler;
    private final PayloadHasher payloadHasher;
    private final JsonMapper jsonMapper;

    @Override
    public CommandExecutionResult<AuthorizationCommandOutput> executeIdempotent(
            UUID recurrenceUuid,
            IdempotencyKey idempotencyKey,
            Object commandPayload,
            Supplier<CommandOutcome> outcomeSupplier
    ) {
        String currentHash = payloadHasher.hash(commandPayload);
        Optional<AuthorizationEvent> existing = findByRecurrenceUuidAndIdempotencyKey(recurrenceUuid, idempotencyKey);
        if (existing.isPresent()) {
            return resolveReplay(existing.get(), currentHash);
        }

        CommandOutcome outcome = outcomeSupplier.get();
        String responseSnapshot = jsonMapper.writeValueAsString(outcome.output());
        String stateSnapshot = outcome.stateSnapshot() == null
                ? null
                : jsonMapper.writeValueAsString(outcome.stateSnapshot());
        AuthorizationEvent event = AuthorizationEvent.create(
                recurrenceUuid,
                idempotencyKey,
                outcome.eventType(),
                outcome.recurrenceId(),
                currentHash,
                responseSnapshot,
                stateSnapshot,
                outcome.outboundDestination(),
                outcome.outboundPayload(),
                outcome.occurredAt()
        );

        return commitTransactionOrReplayOnRace(
                outcome.authorization(),
                outcome.unchangedSiblings(),
                event,
                currentHash
        );
    }

    @Override
    public Optional<AuthorizationEvent> findByRecurrenceUuidAndIdempotencyKey(
            UUID recurrenceUuid,
            IdempotencyKey idempotencyKey
    ) {
        GetItemResponse response = dynamoDbClient.getItem(GetItemRequest.builder()
                .tableName(tableNames.eventsTableName())
                .key(Map.of(
                        "recurrenceUuid", AttributeValue.fromS(recurrenceUuid.toString()),
                        "idempotencyKey", AttributeValue.fromS(idempotencyKey.value())
                ))
                .consistentRead(true)
                .build());
        if (!response.hasItem() || response.item().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(disassembler.toEvent(response.item()));
    }

    private CommandExecutionResult<AuthorizationCommandOutput> commitTransactionOrReplayOnRace(
            Authorization authorization,
            List<Authorization> unchangedSiblings,
            AuthorizationEvent event,
            String currentHash
    ) {
        List<TransactWriteItem> items = new ArrayList<>();
        if (authorization != null) {
            appendStateMutations(items, authorization);
        }
        appendSiblingConditionChecks(items, unchangedSiblings);
        items.add(buildEventPutItem(event));

        try {
            dynamoDbClient.transactWriteItems(TransactWriteItemsRequest.builder()
                    .transactItems(items)
                    .build());
            log.info("Committed command eventType={} recurrenceId={} recurrenceUuid={} idempotencyKey={}",
                    event.eventType(), event.recurrenceId(), event.recurrenceUuid(), event.idempotencyKey());
            AuthorizationCommandOutput output = jsonMapper.readValue(
                    event.responseSnapshot(),
                    AuthorizationCommandOutput.class
            );
            return new CommandExecutionResult<>(output, false);
        } catch (TransactionCanceledException ex) {
            Optional<AuthorizationEvent> racedEvent = findByRecurrenceUuidAndIdempotencyKey(
                    event.recurrenceUuid(),
                    event.idempotencyKey()
            );
            if (racedEvent.isPresent()) {
                return resolveReplay(racedEvent.get(), currentHash);
            }
            throw new AuthorizationConflictException("Concurrent modification conflict for recurrence " + event.recurrenceId());
        }
    }

    private void appendStateMutations(List<TransactWriteItem> items, Authorization authorization) {
        String replacedSortKey = authorization.replacedSortKeyValue();
        if (replacedSortKey != null) {
            long expectedVersion = authorization.version() == null ? 1L : authorization.version();
            long nextVersion = expectedVersion + 1L;
            Delete deletePrevious = Delete.builder()
                    .tableName(tableNames.stateTableName())
                    .key(Map.of(
                            "recurrenceUuid", AttributeValue.fromS(authorization.recurrenceUuid().toString()),
                            "requestId", AttributeValue.fromS(replacedSortKey)
                    ))
                    .conditionExpression("#ver = :expectedVersion")
                    .expressionAttributeNames(Map.of("#ver", "version"))
                    .expressionAttributeValues(Map.of(":expectedVersion", AttributeValue.fromN(Long.toString(expectedVersion))))
                    .build();
            Put putRotated = Put.builder()
                    .tableName(tableNames.stateTableName())
                    .item(assembler.toAttributeMap(authorization, nextVersion))
                    .conditionExpression("attribute_not_exists(requestId)")
                    .build();
            items.add(TransactWriteItem.builder().delete(deletePrevious).build());
            items.add(TransactWriteItem.builder().put(putRotated).build());
            return;
        }

        items.add(buildStandardStatePutItem(authorization));
    }

    private TransactWriteItem buildStandardStatePutItem(Authorization authorization) {
        Long currentVersion = authorization.version();
        long nextVersion = currentVersion == null ? 1L : currentVersion + 1L;
        Put.Builder putBuilder = Put.builder()
                .tableName(tableNames.stateTableName())
                .item(assembler.toAttributeMap(authorization, nextVersion));

        if (currentVersion == null) {
            putBuilder.conditionExpression("attribute_not_exists(requestId)");
            return TransactWriteItem.builder().put(putBuilder.build()).build();
        }

        putBuilder.conditionExpression("#ver = :expectedVersion")
                .expressionAttributeNames(Map.of("#ver", "version"))
                .expressionAttributeValues(Map.of(":expectedVersion", AttributeValue.fromN(currentVersion.toString())));
        return TransactWriteItem.builder().put(putBuilder.build()).build();
    }

    private void appendSiblingConditionChecks(List<TransactWriteItem> items, List<Authorization> unchangedSiblings) {
        if (unchangedSiblings == null || unchangedSiblings.isEmpty()) {
            return;
        }
        for (Authorization sibling : unchangedSiblings) {
            if (sibling.version() == null) {
                continue;
            }
            ConditionCheck check = ConditionCheck.builder()
                    .tableName(tableNames.stateTableName())
                    .key(Map.of(
                            "recurrenceUuid", AttributeValue.fromS(sibling.recurrenceUuid().toString()),
                            "requestId", AttributeValue.fromS(sibling.sortKeyValue())
                    ))
                    .conditionExpression("#ver = :expectedVersion")
                    .expressionAttributeNames(Map.of("#ver", "version"))
                    .expressionAttributeValues(Map.of(":expectedVersion", AttributeValue.fromN(sibling.version().toString())))
                    .build();
            items.add(TransactWriteItem.builder().conditionCheck(check).build());
        }
    }

    private TransactWriteItem buildEventPutItem(AuthorizationEvent event) {
        Put eventPut = Put.builder()
                .tableName(tableNames.eventsTableName())
                .item(assembler.toEventAttributeMap(event))
                .conditionExpression("attribute_not_exists(idempotencyKey)")
                .build();
        return TransactWriteItem.builder().put(eventPut).build();
    }

    private CommandExecutionResult<AuthorizationCommandOutput> resolveReplay(
            AuthorizationEvent existingEvent,
            String currentHash
    ) {
        if (!existingEvent.payloadHash().equals(currentHash)) {
            throw new IdempotencyConflictException(existingEvent.idempotencyKey().value());
        }
        log.info("Replaying idempotent command recurrenceId={} recurrenceUuid={} idempotencyKey={}",
                existingEvent.recurrenceId(), existingEvent.recurrenceUuid(), existingEvent.idempotencyKey());
        AuthorizationCommandOutput snapshot = jsonMapper.readValue(
                existingEvent.responseSnapshot(),
                AuthorizationCommandOutput.class
        );
        return new CommandExecutionResult<>(snapshot, true);
    }
}
