package br.com.anybank.pixautomatico.command.infrastructure.persistence;

import br.com.anybank.pixautomatico.domain.model.authorization.Authorization;
import br.com.anybank.pixautomatico.domain.model.authorization.AuthorizationStatus;
import br.com.anybank.pixautomatico.domain.model.commons.AmountPolicy;
import br.com.anybank.pixautomatico.domain.model.commons.CollectionDates;
import br.com.anybank.pixautomatico.domain.model.commons.ContractReference;
import br.com.anybank.pixautomatico.domain.model.commons.Creditor;
import br.com.anybank.pixautomatico.domain.model.commons.Debtor;
import br.com.anybank.pixautomatico.domain.model.commons.Document;
import br.com.anybank.pixautomatico.domain.model.commons.Frequency;
import br.com.anybank.pixautomatico.domain.model.commons.Ispb;
import br.com.anybank.pixautomatico.domain.model.commons.Money;
import br.com.anybank.pixautomatico.domain.model.commons.Payer;
import br.com.anybank.pixautomatico.domain.model.commons.PayerAccount;
import br.com.anybank.pixautomatico.domain.model.commons.RecurrenceId;
import br.com.anybank.pixautomatico.domain.model.commons.RequestId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemResponse;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthorizationsCommandPersistenceProviderTest {

    @Mock
    private DynamoDbClient dynamoDbClient;

    private AuthorizationsCommandPersistenceProvider provider;
    private AuthorizationPersistenceEntityAssembler assembler;

    @BeforeEach
    void setUp() {
        assembler = new AuthorizationPersistenceEntityAssembler();
        AuthorizationPersistenceEntityDisassembler disassembler = new AuthorizationPersistenceEntityDisassembler();
        provider = new AuthorizationsCommandPersistenceProvider(
                dynamoDbClient,
                DynamoDbTableNames.defaults(),
                assembler,
                disassembler
        );
    }

    private Authorization sampleAuth() {
        return Authorization.receiveRequest(
                new RecurrenceId("RR2222222220261030njua7shf40k"),
                new RequestId("SC2222222220261031np8c7shf40k"),
                Frequency.MNTH,
                new CollectionDates(LocalDate.of(2026, 11, 15), null),
                false,
                new AmountPolicy(null, new Money(new BigDecimal("250.00"))),
                new Creditor("Streaming S.A.", new Document("11222333000181"), new Ispb("22222222")),
                new Payer(new Document("52998224725"), new PayerAccount("0001", "1111108"), new Ispb("11111111")),
                new Debtor("Dependente Silva", new Document("11144477735")),
                new ContractReference("CONTR-001", null),
                Instant.parse("2026-10-30T09:00:00Z"),
                Instant.parse("2026-10-31T10:00:00Z"),
                Instant.parse("2026-11-10T10:00:00Z")
        );
    }

    @Test
    void should_QueryAddAndGetAuthorizationAcrossAllRepositoryMethods() {
        Authorization auth = sampleAuth();
        Map<String, AttributeValue> item = assembler.toAttributeMap(auth, 1L);

        when(dynamoDbClient.query(any(QueryRequest.class)))
                .thenReturn(QueryResponse.builder().items(List.of(item)).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build())
                .thenReturn(QueryResponse.builder().items(List.of(item)).build())
                .thenReturn(QueryResponse.builder().items(List.of(item)).build())
                .thenReturn(QueryResponse.builder().items(List.of(item)).build())
                .thenReturn(QueryResponse.builder().items(List.of(item)).build())
                .thenReturn(QueryResponse.builder().items(List.of()).build())
                .thenReturn(QueryResponse.builder().items(List.of(item)).build());

        assertThat(item).containsKey("requestExpiresAtEpochMillis");
        assertThat(item).containsEntry("requestId", AttributeValue.fromS(auth.sortKeyValue()));
        assertThat(provider.exists(auth.id())).isTrue();
        assertThat(provider.ofId(auth.id())).isEmpty();
        assertThat(provider.byPayerDocumentAndStatus(new Document("52998224725"), AuthorizationStatus.PENDING)).hasSize(1);
        assertThat(provider.byPayerDocumentAndStatus(new Document("52998224725"), null)).hasSize(1);
        assertThat(provider.expiredPendingBefore(Instant.parse("2026-11-11T00:00:00Z"), 25)).hasSize(1);

        assertThat(provider.ofRecurrenceAndAccount(auth.id(), auth.payer().account())).isPresent();
        assertThat(provider.ofRecurrenceAndAccount(auth.id(), auth.payer().account())).isEmpty();
        assertThat(provider.ofRecurrenceAndAccount(auth.id(), new PayerAccount("9999", "1"))).isEmpty();

        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(item).build())
                .thenReturn(GetItemResponse.builder().build());

        assertThat(provider.ofRecurrenceAndRequestId(auth.id(), auth.sortKeyValue())).isPresent();
        assertThat(provider.ofRecurrenceAndRequestId(auth.id(), "SC9999999920261031missing0001")).isEmpty();
        assertThat(provider.ofRecurrenceAndRequestId(auth.id(), "  ")).isEmpty();

        when(dynamoDbClient.putItem(any(PutItemRequest.class))).thenReturn(PutItemResponse.builder().build());
        provider.add(auth);
        verify(dynamoDbClient).putItem(any(PutItemRequest.class));

        PayloadHasher defaultHasher = new PayloadHasher();
        assertThat(defaultHasher.hash(Map.of("b", 1, "a", 2)))
                .isEqualTo(defaultHasher.hash(Map.of("a", 2, "b", 1)));
    }
}
