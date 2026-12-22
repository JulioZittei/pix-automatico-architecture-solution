package br.com.anybank.pixautomatico.command.infrastructure.persistence;

import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationEvent;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class AuthorizationPersistenceEntityAssembler {

    public Map<String, AttributeValue> toAttributeMap(Authorization auth, long nextVersion) {
        Map<String, AttributeValue> item = new HashMap<>();
        String recurrenceUuid = auth.recurrenceUuid().toString();
        String sortKeyValue = auth.sortKeyValue();
        putString(item, "productType", auth.productType().name());
        putString(item, "recurrenceUuid", recurrenceUuid);
        putString(item, "requestId", sortKeyValue);
        putString(item, "recurrenceId", auth.id().value());
        putString(item, "confirmationStatusInformationId", auth.confirmationStatusInformationIdValue());
        putString(item, "accountUuid", auth.accountUuid().toString());
        putString(item, "payerDocument", auth.payerDocumentValue());
        putString(item, "gsiStatusSortKey", auth.status().name() + "#" + recurrenceUuid + "#" + sortKeyValue);
        if (auth.journey() != null) {
            item.put("journey", AttributeValue.fromN(Integer.toString(auth.journey().number())));
        }
        putString(item, "status", auth.status().name());
        putString(item, "recurrenceType", auth.recurrenceType().name());
        putString(item, "frequency", auth.frequency().name());
        putDate(item, "firstCollectionDate", auth.firstCollectionDate());
        putDate(item, "finalCollectionDate", auth.finalCollectionDate());
        item.put("mandatory", AttributeValue.fromBool(auth.mandatory()));
        putDecimal(item, "amount", auth.fixedAmountValue());
        putDecimal(item, "maximumAmountFloor", auth.maximumAmountFloorValue());
        putString(item, "creditorName", auth.creditorName());
        putString(item, "creditorDocument", auth.creditorDocumentValue());
        putString(item, "creditorIspb", auth.creditorIspbValue());
        putString(item, "payerBranch", auth.payerBranch());
        putString(item, "payerAccountNumber", auth.payerAccountNumber());
        putString(item, "payerIspb", auth.payerIspbValue());
        putString(item, "debtorName", auth.debtorName());
        putString(item, "debtorDocument", auth.debtorDocumentValue());
        putString(item, "contractNumber", auth.contractNumber());
        putString(item, "description", auth.description());
        putString(item, "payerMunicipalityCode", auth.payerMunicipalityCodeValue());
        putString(item, "rejectionReason", auth.rejectionReason() == null ? null : auth.rejectionReason().name());
        putString(item, "cancellationReason", auth.cancellationReason() == null ? null : auth.cancellationReason().name());
        putString(item, "cancelerDocument", auth.cancelerDocumentValue());
        putInstant(item, "recurrenceCreatedAt", auth.recurrenceCreatedAt());
        putInstant(item, "requestCreatedAt", auth.requestCreatedAt());
        putInstant(item, "requestExpiresAt", auth.requestExpiresAt());
        putEpochMillis(item, "requestExpiresAtEpochMillis", auth.requestExpiresAt());
        putInstant(item, "updatedAt", auth.updatedAt());
        putInstant(item, "authorizedAt", auth.authorizedAt());
        putInstant(item, "canceledAt", auth.canceledAt());
        item.put("version", AttributeValue.fromN(Long.toString(nextVersion)));
        return item;
    }

    public Map<String, AttributeValue> toEventAttributeMap(AuthorizationEvent event) {
        Map<String, AttributeValue> item = new HashMap<>();
        putString(item, "recurrenceUuid", event.recurrenceUuid().toString());
        putString(item, "idempotencyKey", event.idempotencyKey().value());
        putString(item, "eventId", event.eventId().toString());
        putString(item, "eventType", event.eventType());
        putString(item, "recurrenceId", event.recurrenceId());
        putString(item, "payloadHash", event.payloadHash());
        putString(item, "responseSnapshot", event.responseSnapshot());
        putString(item, "stateSnapshot", event.stateSnapshot());
        putString(item, "outboundDestination", event.outboundDestination().name());
        putString(item, "outboundPayload", event.outboundPayload());
        putInstant(item, "createdAt", event.createdAt());
        item.put("ttl", AttributeValue.fromN(Long.toString(event.ttl())));
        return item;
    }

    private static void putString(Map<String, AttributeValue> item, String key, String value) {
        if (value == null) {
            return;
        }
        item.put(key, AttributeValue.fromS(value));
    }

    private static void putDate(Map<String, AttributeValue> item, String key, LocalDate value) {
        if (value == null) {
            return;
        }
        item.put(key, AttributeValue.fromS(value.toString()));
    }

    private static void putInstant(Map<String, AttributeValue> item, String key, Instant value) {
        if (value == null) {
            return;
        }
        item.put(key, AttributeValue.fromS(value.toString()));
    }

    private static void putEpochMillis(Map<String, AttributeValue> item, String key, Instant value) {
        if (value == null) {
            return;
        }
        item.put(key, AttributeValue.fromN(Long.toString(value.toEpochMilli())));
    }

    private static void putDecimal(Map<String, AttributeValue> item, String key, BigDecimal value) {
        if (value == null) {
            return;
        }
        item.put(key, AttributeValue.fromN(value.toPlainString()));
    }
}
