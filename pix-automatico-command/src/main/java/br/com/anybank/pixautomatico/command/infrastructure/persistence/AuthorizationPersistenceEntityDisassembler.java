package br.com.anybank.pixautomatico.command.infrastructure.persistence;

import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationEvent;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationStatus;
import br.com.anybank.pixautomatico.domain.model.authorization.OutboundDestination;
import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationReason;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.Debtor;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.IdempotencyKey;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.Money;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

public class AuthorizationPersistenceEntityDisassembler {

    public Authorization toDomain(Map<String, AttributeValue> item) {
        String requestIdStr = readString(item, "requestId");
        String debtorName = readString(item, "debtorName");
        String debtorDoc = readString(item, "debtorDocument");
        String municipality = readString(item, "payerMunicipalityCode");
        String rejection = readString(item, "rejectionReason");
        String cancellation = readString(item, "cancellationReason");
        String cancelerDoc = readString(item, "cancelerDocument");

        return Authorization.existing()
                .id(new RecurrenceId(readString(item, "recurrenceId")))
                .requestId(requestIdStr == null ? null : new RequestId(requestIdStr))
                .journey(JourneyType.fromNumber(Integer.parseInt(item.get("journey").n())))
                .status(AuthorizationStatus.valueOf(readString(item, "status")))
                .recurrenceType(RecurrenceType.fromCode(readString(item, "recurrenceType")))
                .frequency(Frequency.fromCode(readString(item, "frequency")))
                .collectionDates(new CollectionDates(
                        readDate(item, "firstCollectionDate"),
                        readDate(item, "finalCollectionDate")
                ))
                .mandatory(Boolean.TRUE.equals(item.get("mandatory").bool()))
                .amountPolicy(new AmountPolicy(
                        readMoney(item, "amount"),
                        readMoney(item, "maximumAmountFloor")
                ))
                .creditor(new Creditor(
                        readString(item, "creditorName"),
                        new Document(readString(item, "creditorDocument")),
                        new Ispb(readString(item, "creditorIspb"))
                ))
                .payer(new Payer(
                        new Document(readString(item, "payerDocument")),
                        new PayerAccount(readString(item, "payerBranch"), readString(item, "payerAccountNumber")),
                        new Ispb(readString(item, "payerIspb"))
                ))
                .debtor(debtorName == null ? null : new Debtor(debtorName, new Document(debtorDoc)))
                .contractReference(new ContractReference(
                        readString(item, "contractNumber"),
                        readString(item, "description")
                ))
                .payerMunicipalityCode(municipality == null ? null : new MunicipalityCode(municipality))
                .rejectionReason(rejection == null ? null : RejectionReason.fromCode(rejection))
                .cancellationReason(cancellation == null ? null : CancellationReason.fromCode(cancellation))
                .cancelerDocument(cancelerDoc == null ? null : new Document(cancelerDoc))
                .recurrenceCreatedAt(readInstant(item, "recurrenceCreatedAt"))
                .requestCreatedAt(readInstant(item, "requestCreatedAt"))
                .requestExpiresAt(readInstant(item, "requestExpiresAt"))
                .updatedAt(readInstant(item, "updatedAt"))
                .authorizedAt(readInstant(item, "authorizedAt"))
                .canceledAt(readInstant(item, "canceledAt"))
                .version(item.containsKey("version") ? Long.parseLong(item.get("version").n()) : null)
                .build();
    }

    public AuthorizationEvent toEvent(Map<String, AttributeValue> item) {
        return new AuthorizationEvent(
                UUID.fromString(readString(item, "recurrenceUuid")),
                new IdempotencyKey(readString(item, "idempotencyKey")),
                UUID.fromString(readString(item, "eventId")),
                readString(item, "eventType"),
                readString(item, "recurrenceId"),
                readString(item, "payloadHash"),
                readString(item, "responseSnapshot"),
                readString(item, "stateSnapshot"),
                OutboundDestination.valueOf(readString(item, "outboundDestination")),
                readString(item, "outboundPayload"),
                readInstant(item, "createdAt"),
                Long.parseLong(item.get("ttl").n())
        );
    }

    private static String readString(Map<String, AttributeValue> item, String key) {
        AttributeValue attr = item.get(key);
        return (attr == null || attr.s() == null) ? null : attr.s();
    }

    private static LocalDate readDate(Map<String, AttributeValue> item, String key) {
        String raw = readString(item, key);
        return raw == null ? null : LocalDate.parse(raw);
    }

    private static Instant readInstant(Map<String, AttributeValue> item, String key) {
        String raw = readString(item, key);
        return raw == null ? null : Instant.parse(raw);
    }

    private static Money readMoney(Map<String, AttributeValue> item, String key) {
        AttributeValue attr = item.get(key);
        if (attr == null || attr.n() == null) {
            return null;
        }
        return new Money(new BigDecimal(attr.n()));
    }
}
