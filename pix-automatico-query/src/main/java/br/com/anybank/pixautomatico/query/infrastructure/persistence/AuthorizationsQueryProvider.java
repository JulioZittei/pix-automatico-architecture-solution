package br.com.anybank.pixautomatico.query.infrastructure.persistence;

import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationStatus;
import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CancellationReason;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.Debtor;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.JourneyType;
import br.com.anybank.pixautomatico.domain.model.commons.Money;
import br.com.anybank.pixautomatico.domain.model.commons.MunicipalityCode;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceType;
import br.com.anybank.pixautomatico.domain.model.commons.RejectionReason;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import br.com.anybank.pixautomatico.domain.model.commons.StatusInformationId;
import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RequiredArgsConstructor
public class AuthorizationsQueryProvider {

    private static final String GSI_PAYER_STATUS = "gsi-payer-status";

    private static final Comparator<Authorization> EFFECTIVE_AUTHORIZATION_ORDER = Comparator
            .comparingInt(AuthorizationsQueryProvider::priorityRank)
            .thenComparing(Authorization::updatedAt, Comparator.nullsFirst(Comparator.reverseOrder()));

    private final DynamoDbClient dynamoDbClient;
    private final String stateTableName;

    public List<Authorization> findAllByRecurrenceId(RecurrenceId recurrenceId) {
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);
        QueryRequest queryRequest = QueryRequest.builder()
                .tableName(stateTableName)
                .keyConditionExpression("recurrenceUuid = :uuid")
                .expressionAttributeValues(Map.of(":uuid", AttributeValue.fromS(recurrenceUuid.toString())))
                .build();
        return dynamoDbClient.query(queryRequest).items().stream()
                .map(this::mapToDomain)
                .filter(auth -> recurrenceId.equals(auth.id()))
                .toList();
    }

    public Optional<Authorization> findByRecurrenceId(RecurrenceId recurrenceId) {
        return findAllByRecurrenceId(recurrenceId).stream()
                .min(EFFECTIVE_AUTHORIZATION_ORDER);
    }

    public Optional<Authorization> findByRecurrenceAndRequestId(RecurrenceId recurrenceId, String requestId) {
        UUID recurrenceUuid = DeterministicUuid.fromRecurrenceId(recurrenceId);
        GetItemResponse response = dynamoDbClient.getItem(GetItemRequest.builder()
                .tableName(stateTableName)
                .key(Map.of(
                        "recurrenceUuid", AttributeValue.fromS(recurrenceUuid.toString()),
                        "requestId", AttributeValue.fromS(requestId)
                ))
                .build());
        if (!response.hasItem() || response.item().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(mapToDomain(response.item()))
                .filter(auth -> recurrenceId.equals(auth.id()));
    }

    public Optional<Authorization> findByRecurrenceAndAccount(RecurrenceId recurrenceId, PayerAccount account) {
        UUID expectedAccountUuid = DeterministicUuid.fromPayerAccount(account);
        return findAllByRecurrenceId(recurrenceId).stream()
                .filter(auth -> expectedAccountUuid.equals(auth.accountUuid()))
                .min(EFFECTIVE_AUTHORIZATION_ORDER);
    }

    public List<Authorization> listByPayerDocumentAndStatus(Document payerDocument, AuthorizationStatus status) {
        QueryRequest.Builder builder = QueryRequest.builder()
                .tableName(stateTableName)
                .indexName(GSI_PAYER_STATUS);

        if (status == null) {
            builder.keyConditionExpression("payerDocument = :doc")
                    .expressionAttributeValues(Map.of(":doc", AttributeValue.fromS(payerDocument.value())));
            return dynamoDbClient.query(builder.build()).items().stream()
                    .map(this::mapToDomain)
                    .toList();
        }

        builder.keyConditionExpression("payerDocument = :doc AND begins_with(gsiStatusSortKey, :prefix)")
                .expressionAttributeValues(Map.of(
                        ":doc", AttributeValue.fromS(payerDocument.value()),
                        ":prefix", AttributeValue.fromS(status.name() + "#")
                ));
        return dynamoDbClient.query(builder.build()).items().stream()
                .map(this::mapToDomain)
                .toList();
    }

    private Authorization mapToDomain(Map<String, AttributeValue> item) {
        ProductType productType = ProductType.fromCodeOrDefault(readString(item, "productType"));
        String sortKeyStr = readString(item, "requestId");
        RequestId requestId = (sortKeyStr != null && sortKeyStr.startsWith("SC")) ? new RequestId(sortKeyStr) : null;
        StatusInformationId statusInfoId = (sortKeyStr != null && !sortKeyStr.startsWith("SC"))
                ? new StatusInformationId(sortKeyStr)
                : null;
        String confirmationStatusStr = readString(item, "confirmationStatusInformationId");
        String debtorName = readString(item, "debtorName");
        String debtorDoc = readString(item, "debtorDocument");
        String creditorIspb = readString(item, "creditorIspb");
        String payerIspb = readString(item, "payerIspb");
        String municipality = readString(item, "payerMunicipalityCode");
        String rejection = readString(item, "rejectionReason");
        String cancellation = readString(item, "cancellationReason");
        String cancelerDoc = readString(item, "cancelerDocument");
        AttributeValue journeyAttr = item.get("journey");
        JourneyType journey = (journeyAttr == null || journeyAttr.n() == null)
                ? null
                : JourneyType.fromNumber(Integer.parseInt(journeyAttr.n()));

        return Authorization.existing()
                .productType(productType)
                .id(new RecurrenceId(readString(item, "recurrenceId")))
                .requestId(requestId)
                .statusInformationId(statusInfoId)
                .confirmationStatusInformationId(
                        confirmationStatusStr == null ? null : new StatusInformationId(confirmationStatusStr)
                )
                .journey(journey)
                .status(AuthorizationStatus.valueOf(readString(item, "status")))
                .recurrenceType(RecurrenceType.fromCode(readString(item, "recurrenceType")))
                .frequency(Frequency.fromCode(readString(item, "frequency")))
                .collectionDates(new CollectionDates(
                        readDate(item, "firstCollectionDate"),
                        readDate(item, "finalCollectionDate")
                ))
                .mandatory(item.containsKey("mandatory") && Boolean.TRUE.equals(item.get("mandatory").bool()))
                .amountPolicy(new AmountPolicy(
                        readMoney(item, "amount"),
                        readMoney(item, "maximumAmountFloor")
                ))
                .creditor(new Creditor(
                        readString(item, "creditorName"),
                        new Document(readString(item, "creditorDocument")),
                        creditorIspb == null ? null : new Ispb(creditorIspb)
                ))
                .payer(new Payer(
                        new Document(readString(item, "payerDocument")),
                        new PayerAccount(readString(item, "payerBranch"), readString(item, "payerAccountNumber")),
                        payerIspb == null ? null : new Ispb(payerIspb)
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

    private static int priorityRank(Authorization auth) {
        if (auth.isConfirmed()) {
            return 0;
        }
        if (auth.isConfirmationDispatched()) {
            return 1;
        }
        if (auth.isPending()) {
            return 2;
        }
        if (auth.isCanceled()) {
            return 3;
        }
        return 4;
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
