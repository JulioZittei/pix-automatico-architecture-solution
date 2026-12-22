package br.com.anybank.pixautomatico.query.application;

import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.commons.DeterministicUuid;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationOutput;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationSummaryOutput;
import br.com.anybank.pixautomatico.query.application.usecase.ProductAuthorizationQueryUseCase;
import br.com.anybank.pixautomatico.query.infrastructure.persistence.AuthorizationsQueryProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthorizationQueryServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-10-31T15:00:00Z");

    @Mock
    private DynamoDbClient dynamoDbClient;

    private AuthorizationQueryService queryService;

    @BeforeEach
    void setUp() {
        AuthorizationsQueryProvider provider = new AuthorizationsQueryProvider(
                dynamoDbClient,
                "pix-authorizations-state"
        );
        queryService = new AuthorizationQueryService(provider, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
    }

    private Map<String, AttributeValue> buildItem(
            String recurrenceId,
            String requestId,
            String status,
            String expiresAt,
            String authorizedAt
    ) {
        UUID recUuid = DeterministicUuid.fromRecurrenceId(new RecurrenceId(recurrenceId));
        UUID acctUuid = DeterministicUuid.fromPayerAccount(new PayerAccount("0001", "1111108"));
        Map<String, AttributeValue> item = new HashMap<>();
        item.put("recurrenceUuid", AttributeValue.fromS(recUuid.toString()));
        item.put("accountUuid", AttributeValue.fromS(acctUuid.toString()));
        item.put("recurrenceId", AttributeValue.fromS(recurrenceId));
        item.put("requestId", AttributeValue.fromS(requestId));
        item.put("journey", AttributeValue.fromN("1"));
        item.put("status", AttributeValue.fromS(status));
        item.put("recurrenceType", AttributeValue.fromS("RCUR"));
        item.put("frequency", AttributeValue.fromS("MNTH"));
        item.put("firstCollectionDate", AttributeValue.fromS("2026-11-15"));
        item.put("finalCollectionDate", AttributeValue.fromS("2027-11-15"));
        item.put("mandatory", AttributeValue.fromBool(false));
        item.put("amount", AttributeValue.fromN("99.90"));
        item.put("creditorName", AttributeValue.fromS("Streaming S.A."));
        item.put("creditorDocument", AttributeValue.fromS("11222333000181"));
        item.put("creditorIspb", AttributeValue.fromS("22222222"));
        item.put("payerDocument", AttributeValue.fromS("52998224725"));
        item.put("payerBranch", AttributeValue.fromS("0001"));
        item.put("payerAccountNumber", AttributeValue.fromS("1111108"));
        item.put("payerIspb", AttributeValue.fromS("11111111"));
        item.put("debtorName", AttributeValue.fromS("Dependente Silva"));
        item.put("debtorDocument", AttributeValue.fromS("11144477735"));
        item.put("contractNumber", AttributeValue.fromS("CONTR-001"));
        item.put("description", AttributeValue.fromS("Plano Mensal"));
        item.put("recurrenceCreatedAt", AttributeValue.fromS("2026-10-30T09:00:00Z"));
        item.put("requestCreatedAt", AttributeValue.fromS("2026-10-31T10:00:00Z"));
        if (expiresAt != null) {
            item.put("requestExpiresAt", AttributeValue.fromS(expiresAt));
        }
        item.put("updatedAt", AttributeValue.fromS("2026-10-31T10:00:00Z"));
        if (authorizedAt != null) {
            item.put("authorizedAt", AttributeValue.fromS(authorizedAt));
        }
        item.put("version", AttributeValue.fromN("1"));
        return item;
    }

    @Test
    void should_FindAuthorizationByRecurrenceIdPrioritizingConfirmed_And_ByRequestIdUsingDirectGetItem() {
        String recId = "RR2222222220261030njua7shf40k";
        Map<String, AttributeValue> canceledJ1 = buildItem(
                recId,
                "SC2222222220261031np8c7shf40k",
                "CANCELED",
                "2026-11-10T10:00:00Z",
                null
        );
        Map<String, AttributeValue> confirmedJ2 = buildItem(
                recId,
                "IS1111111120261031qrstatus001",
                "CONFIRMED",
                null,
                "2026-10-31T13:30:00Z"
        );
        confirmedJ2.put("journey", AttributeValue.fromN("2"));

        when(dynamoDbClient.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(canceledJ1, confirmedJ2)).build());

        AuthorizationOutput output = queryService.findByRecurrenceId(recId);

        assertThat(output.recurrenceId()).isEqualTo(recId);
        assertThat(output.requestId()).isEqualTo("IS1111111120261031qrstatus001");
        assertThat(output.status()).isEqualTo("CONFIRMED");
        assertThat(output.creditor().name()).isEqualTo("Streaming S.A.");
        assertThat(output.payer().accountNumber()).isEqualTo("1111108");
        assertThat(output.debtor().name()).isEqualTo("Dependente Silva");

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(canceledJ1).build())
                .thenReturn(GetItemResponse.builder().item(confirmedJ2).build())
                .thenReturn(GetItemResponse.builder().build());

        AuthorizationOutput specificJ1 = queryService.findByRecurrenceAndRequestId(recId, "SC2222222220261031np8c7shf40k");
        assertThat(specificJ1.status()).isEqualTo("CANCELED");

        AuthorizationOutput specificJ2 = queryService.findByRecurrenceAndRequestId(recId, "IS1111111120261031qrstatus001");
        assertThat(specificJ2.status()).isEqualTo("CONFIRMED");

        assertThatExceptionOfType(AuthorizationNotFoundException.class)
                .isThrownBy(() -> queryService.findByRecurrenceAndRequestId(recId, "SC2222222220261031np8c7shf40k"));
    }

    @Test
    void should_FindByRecurrenceAndAccountAndThrowNotFoundWhenMissing() {
        String recId = "RR2222222220261030njua7shf40k";
        Map<String, AttributeValue> item = buildItem(
                recId,
                "SC2222222220261031np8c7shf40k",
                "PENDING",
                "2026-11-10T10:00:00Z",
                null
        );

        when(dynamoDbClient.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(item)).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build());

        AuthorizationOutput found = queryService.findByRecurrenceAndAccount(recId, "0001", "1111108");
        assertThat(found.status()).isEqualTo("PENDING");

        assertThatExceptionOfType(AuthorizationNotFoundException.class)
                .isThrownBy(() -> queryService.findByRecurrenceAndAccount(recId, "0001", "1111108"));

        assertThatExceptionOfType(AuthorizationNotFoundException.class)
                .isThrownBy(() -> queryService.findByRecurrenceId(recId));
    }

    @Test
    void should_ListByPayerDocumentAndStatus_FilteringOutExpiredItemsFromPendingList() {
        Map<String, AttributeValue> activePending = buildItem(
                "RR2222222220261030njua7shf40k",
                "SC2222222220261031np8c7shf40k",
                "PENDING",
                "2026-11-10T10:00:00Z",
                null
        );
        Map<String, AttributeValue> expiredPending = buildItem(
                "RR2222222220261030expired0001",
                "SC2222222220261031expired0001",
                "PENDING",
                "2026-10-31T12:00:00Z",
                null
        );

        when(dynamoDbClient.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(activePending, expiredPending)).build())
                .thenReturn(QueryResponse.builder().items(List.of(activePending, expiredPending)).build());

        List<AuthorizationSummaryOutput> pendingOnly = queryService.listByPayerDocumentAndStatus("52998224725", "PENDING");
        assertThat(pendingOnly).hasSize(1);
        assertThat(pendingOnly.getFirst().recurrenceId()).isEqualTo("RR2222222220261030njua7shf40k");
        assertThat(pendingOnly.getFirst().requestId()).isEqualTo("SC2222222220261031np8c7shf40k");

        List<AuthorizationSummaryOutput> all = queryService.listByPayerDocumentAndStatus("52998224725", null);
        assertThat(all).hasSize(2);
        assertThat(all).extracting(AuthorizationSummaryOutput::status)
                .containsExactly("PENDING", "EXPIRED");

        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> queryService.listByPayerDocumentAndStatus("52998224725", "INVALID_STATUS"));
    }

    @Test
    void should_ResolveProductQueryServicesThroughFactoryAndFilterByProductType() {
        AuthorizationsQueryProvider provider = new AuthorizationsQueryProvider(
                dynamoDbClient,
                "pix-authorizations-state"
        );
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        DdaAuthorizationQueryService ddaService = new DdaAuthorizationQueryService(provider, fixedClock);
        SeguroAuthorizationQueryService seguroService = new SeguroAuthorizationQueryService(provider, fixedClock);
        EmprestimoAuthorizationQueryService emprestimoService = new EmprestimoAuthorizationQueryService(provider, fixedClock);
        AuthorizationQueryUseCaseFactory factory = new AuthorizationQueryUseCaseFactory(
                List.of(queryService, ddaService, seguroService, emprestimoService)
        );

        assertThat(factory.resolve("PIX_AUTOMATICO")).isSameAs(queryService);
        assertThat(factory.resolve("DDA")).isSameAs(ddaService);
        assertThat(factory.resolve("SEGURO")).isSameAs(seguroService);
        assertThat(factory.resolve("EMPRESTIMO")).isSameAs(emprestimoService);
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> factory.resolve((ProductType) null));

        AuthorizationQueryUseCaseFactory emptyFactory = new AuthorizationQueryUseCaseFactory(List.of());
        assertThatExceptionOfType(DomainValidationException.class)
                .isThrownBy(() -> emptyFactory.resolve(ProductType.DDA));

        Map<String, AttributeValue> seguroItem = buildItem(
                "SEG-2026-0001",
                "IS1111111120261031segstatus01",
                "CONFIRMED",
                null,
                "2026-10-31T13:30:00Z"
        );
        seguroItem.put("productType", AttributeValue.fromS("SEGURO"));
        seguroItem.remove("journey");
        seguroItem.remove("creditorIspb");
        seguroItem.remove("payerIspb");

        when(dynamoDbClient.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(seguroItem)).build())
                .thenReturn(QueryResponse.builder().items(List.of(seguroItem)).build());

        ProductAuthorizationQueryUseCase resolvedSeguro = factory.resolve(ProductType.SEGURO);
        AuthorizationOutput seguroOutput = resolvedSeguro.findByRecurrenceId("SEG-2026-0001");
        assertThat(seguroOutput.productType()).isEqualTo("SEGURO");
        assertThat(seguroOutput.requestId()).isEqualTo("IS1111111120261031segstatus01");
        assertThat(seguroOutput.journey()).isNull();
        assertThat(seguroOutput.status()).isEqualTo("CONFIRMED");

        assertThatExceptionOfType(AuthorizationNotFoundException.class)
                .isThrownBy(() -> factory.resolve(ProductType.EMPRESTIMO).findByRecurrenceId("SEG-2026-0001"));
    }
}
