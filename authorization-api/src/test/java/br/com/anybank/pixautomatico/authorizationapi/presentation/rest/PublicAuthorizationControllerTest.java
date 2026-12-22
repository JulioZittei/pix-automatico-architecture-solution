package br.com.anybank.pixautomatico.authorizationapi.presentation.rest;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.CommandServiceClient;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.QueryServiceClient;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationDetailResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationSummaryResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CommandResultResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.PartyCreditorDto;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.PartyPayerDto;
import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.PixAutomaticoGroup;
import br.com.anybank.pixautomatico.authorizationapi.presentation.validation.ProductGroupSequenceSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PublicAuthorizationController.class)
@Import(ApiExceptionHandler.class)
class PublicAuthorizationControllerTest {

    private static final String RECURRENCE_ID = "RR1234567820260501ABCDEFGHIJK";
    private static final String PAYER_DOC = "52998224725";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommandServiceClient commandClient;

    @MockitoBean
    private QueryServiceClient queryClient;

    @Test
    void shouldDelegateQueriesToQueryServiceReturning200() throws Exception {
        AuthorizationSummaryResponse summary = new AuthorizationSummaryResponse(
                "PIX_AUTOMATICO",
                RECURRENCE_ID,
                "11111111-1111-3111-8111-111111111111",
                "SC1234567820260501ABCDEFGHIJK",
                1,
                "PENDING",
                "MNTH",
                LocalDate.of(2026, 6, 1),
                new BigDecimal("99.90"),
                null,
                "Academia",
                "11222333000181",
                "CT-001",
                Instant.parse("2026-05-15T10:00:00Z"),
                Instant.parse("2026-05-01T10:00:00Z")
        );
        AuthorizationDetailResponse detail = new AuthorizationDetailResponse(
                "PIX_AUTOMATICO",
                RECURRENCE_ID,
                "11111111-1111-3111-8111-111111111111",
                "22222222-2222-3222-8222-222222222222",
                "SC1234567820260501ABCDEFGHIJK",
                1,
                "PENDING",
                "RCUR",
                "MNTH",
                LocalDate.of(2026, 6, 1),
                null,
                false,
                new BigDecimal("99.90"),
                null,
                new PartyCreditorDto("Academia", "11222333000181", "12345678"),
                new PartyPayerDto(PAYER_DOC, "0001", "123456", "87654321"),
                null,
                "CT-001",
                "Mensalidade",
                null,
                null,
                null,
                null,
                Instant.parse("2026-05-01T10:00:00Z"),
                Instant.parse("2026-05-01T10:00:00Z"),
                Instant.parse("2026-05-15T10:00:00Z"),
                Instant.parse("2026-05-01T10:00:00Z"),
                null,
                null,
                1L
        );

        when(queryClient.listByPayer("PIX_AUTOMATICO", PAYER_DOC, "PENDING")).thenReturn(List.of(summary));
        when(queryClient.getAuthorization("PIX_AUTOMATICO", RECURRENCE_ID, null)).thenReturn(detail);
        when(queryClient.getAuthorization("PIX_AUTOMATICO", RECURRENCE_ID, "SC1234567820260501ABCDEFGHIJK")).thenReturn(detail);

        mockMvc.perform(get("/v1/payers/{doc}/authorizations", PAYER_DOC)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].recurrenceId").value(RECURRENCE_ID))
                .andExpect(jsonPath("$[0].requestId").value("SC1234567820260501ABCDEFGHIJK"));

        mockMvc.perform(get("/v1/authorizations/{id}", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recurrenceId").value(RECURRENCE_ID));

        mockMvc.perform(get("/v1/authorizations/{id}", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .param("requestId", "SC1234567820260501ABCDEFGHIJK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value("SC1234567820260501ABCDEFGHIJK"));
    }

    @Test
    void shouldDelegateAllPublicCommandsWithExpectedHttpStatusAndReplayHeader() throws Exception {
        ResponseEntity<CommandResultResponse> okConfirmed = ResponseEntity.status(HttpStatus.OK)
                .header("X-Idempotent-Replay", "false")
                .body(sampleCommandResult("CONFIRMED"));

        when(commandClient.confirmAuthorization(eq("PIX_AUTOMATICO"), eq(RECURRENCE_ID), any(), any())).thenReturn(okConfirmed);
        when(commandClient.rejectAuthorization(eq("PIX_AUTOMATICO"), eq(RECURRENCE_ID), any(), any()))
                .thenReturn(ResponseEntity.status(HttpStatus.OK).body(sampleCommandResult("REJECTED")));
        when(commandClient.cancelByPayer(eq("PIX_AUTOMATICO"), eq(RECURRENCE_ID), any(), any()))
                .thenReturn(ResponseEntity.status(HttpStatus.OK).body(sampleCommandResult("CANCELED")));
        when(commandClient.upsertQrCode(eq("PIX_AUTOMATICO"), any(), any()))
                .thenReturn(ResponseEntity.status(HttpStatus.CREATED)
                        .header("X-Idempotent-Replay", "true")
                        .body(sampleCommandResult("PENDING")));
        when(commandClient.upsertQrCode(eq("SEGURO"), any(), any()))
                .thenReturn(ResponseEntity.status(HttpStatus.CREATED)
                        .header("X-Idempotent-Replay", "false")
                        .body(sampleCommandResult("CONFIRMED")));
        when(commandClient.upsertQrCode(eq("DDA"), any(), any()))
                .thenReturn(ResponseEntity.status(HttpStatus.CREATED)
                        .header("X-Idempotent-Replay", "false")
                        .body(sampleCommandResult("CONFIRMED")));

        mockMvc.perform(post("/v1/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-c1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"SC1234567820260501ABCDEFGHIJK\", \"journey\": 1, \"payerMunicipalityCode\": \"3550308\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Idempotent-Replay", "false"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/v1/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-j3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"IS8765432120260501ABCDEFGHIJK\", \"journey\": 3, \"payerMunicipalityCode\": \"3550308\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/v1/authorizations/{id}/reject", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-r1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"SC1234567820260501ABCDEFGHIJK\", \"journey\": 1, \"rejectionReason\": \"AP13\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mockMvc.perform(post("/v1/authorizations/{id}/cancel", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-x1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLDB\", \"cancelerDocument\": \"52998224725\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        mockMvc.perform(post("/v1/authorizations")
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-qr-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "journey": 2,
                                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                                  "recurrenceType": "RCUR",
                                  "frequency": "MNTH",
                                  "firstCollectionDate": "2026-06-01",
                                  "amount": 55.00,
                                  "creditor": {"name": "Streaming", "document": "11222333000181", "ispb": "12345678"},
                                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456", "ispb": "87654321"},
                                  "contractNumber": "CT-002"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Idempotent-Replay", "true"));

        mockMvc.perform(post("/v1/authorizations")
                        .header("X-Product-Type", "SEGURO")
                        .header("Idempotency-Key", "idem-seg-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recurrenceId": "SEG-2026-0001",
                                  "recurrenceType": "RCUR",
                                  "frequency": "MNTH",
                                  "firstCollectionDate": "2026-06-01",
                                  "finalCollectionDate": "2027-06-01",
                                  "amount": 180.00,
                                  "creditor": {"name": "Seguradora AnyBank", "document": "11222333000181"},
                                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456"},
                                  "contractNumber": "APOLICE-001"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/v1/authorizations")
                        .header("X-Product-Type", "DDA")
                        .header("Idempotency-Key", "idem-dda-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recurrenceId": "DDA-2026-0001",
                                  "recurrenceType": "RCUR",
                                  "frequency": "MNTH",
                                  "firstCollectionDate": "2026-06-01",
                                  "creditor": {"name": "Concessionaria", "document": "11222333000181"},
                                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456"}
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void shouldRejectMissingIdempotencyKeyInvalidJourneyAndForwardDownstreamErrors() throws Exception {
        assertThat(ProductGroupSequenceSupport.resolveGroups(Object.class, new Object()))
                .containsExactly(Object.class, PixAutomaticoGroup.class);

        mockMvc.perform(post("/v1/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"SC1234567820260501ABCDEFGHIJK\", \"journey\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(post("/v1/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "   ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"SC1234567820260501ABCDEFGHIJK\", \"journey\": 1}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/v1/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-missing-reqid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"journey\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[0].field").value("requestId"));

        mockMvc.perform(post("/v1/authorizations")
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-invalid-j")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"journey\": 1}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/v1/authorizations")
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-null-j")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/v1/authorizations/{id}/reject", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-rej-j2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"journey\": 2, \"rejectionReason\": \"AP13\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/v1/authorizations/{id}/reject", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-rej-null-j")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rejectionReason\": \"AP13\"}"))
                .andExpect(status().isBadRequest());

        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        String problemJson = """
                {"type":"https://anybank.com.br/problems/422","title":"Idempotency Conflict","status":422,"detail":"Payload hash mismatch"}
                """;
        when(commandClient.cancelByPayer(eq("PIX_AUTOMATICO"), eq(RECURRENCE_ID), eq("idem-422"), any()))
                .thenThrow(HttpClientErrorException.create(
                        HttpStatusCode.valueOf(422),
                        "Unprocessable",
                        jsonHeaders,
                        problemJson.getBytes(StandardCharsets.UTF_8),
                        StandardCharsets.UTF_8
                ));

        mockMvc.perform(post("/v1/authorizations/{id}/cancel", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-422")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLDB\", \"cancelerDocument\": \"52998224725\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.status").value(422));

        when(queryClient.getAuthorization("PIX_AUTOMATICO", "MISSING", null))
                .thenThrow(HttpClientErrorException.create(
                        HttpStatus.NOT_FOUND,
                        "Not Found",
                        HttpHeaders.EMPTY,
                        new byte[0],
                        StandardCharsets.UTF_8
                ));

        mockMvc.perform(get("/v1/authorizations/MISSING")
                        .header("X-Product-Type", "PIX_AUTOMATICO"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldValidateQrCodeConfirmRejectAndCancelRequestBodiesViaBeanValidation() throws Exception {
        mockMvc.perform(post("/v1/authorizations")
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-qr-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "journey": 5,
                                  "recurrenceId": "INVALID",
                                  "recurrenceType": "OTHER",
                                  "frequency": "DAILY",
                                  "amount": 0.00,
                                  "creditor": {"name": "", "document": "123", "ispb": "99"},
                                  "payer": {"document": "abc", "branch": "12345", "accountNumber": "abc", "ispb": "99"},
                                  "debtor": {"name": "", "document": "bad"},
                                  "contractNumber": "123456789012345678901234567890123456"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations").isArray())
                .andExpect(jsonPath("$.violations").isNotEmpty());

        mockMvc.perform(post("/v1/authorizations")
                        .header("X-Product-Type", "EMPRESTIMO")
                        .header("Idempotency-Key", "idem-bv-emp-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recurrenceId": "EMP-2026-0001",
                                  "recurrenceType": "RCUR",
                                  "frequency": "MNTH",
                                  "firstCollectionDate": "2026-06-01",
                                  "creditor": {"name": "Financeira", "document": "11222333000181"},
                                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456"}
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations").isNotEmpty());

        mockMvc.perform(post("/v1/authorizations")
                        .header("X-Product-Type", "UNKNOWN_PRODUCT")
                        .header("Idempotency-Key", "idem-bv-unknown")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recurrenceId": "DDA-2026-0001",
                                  "recurrenceType": "RCUR",
                                  "frequency": "MNTH",
                                  "firstCollectionDate": "2026-06-01",
                                  "creditor": {"name": "Concessionaria", "document": "11222333000181"},
                                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456"}
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/v1/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-conf-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"journey\": 0, \"payerMunicipalityCode\": \"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations[0].field").exists());

        mockMvc.perform(post("/v1/authorizations/{id}/reject", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-rej-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"SC1234567820260501ABCDEFGHIJK\", \"journey\": 1, \"rejectionReason\": \"CH16\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations[0].field").value("rejectionReason"));

        mockMvc.perform(post("/v1/authorizations/{id}/reject", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-rej-missing-reqid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"journey\": 1, \"rejectionReason\": \"AP13\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations[0].field").value("requestId"));

        mockMvc.perform(post("/v1/authorizations/{id}/cancel", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-canc-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLCR\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations").isNotEmpty());

        mockMvc.perform(post("/v1/authorizations/{id}/cancel", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-canc-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLDB\", \"canceler\": {\"document\": \"invalid\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations[0].field").value("canceler.document"));

        verifyNoInteractions(commandClient);
    }

    @Test
    void shouldAcceptNestedCancelerInCancelRequestBodyWithoutLeakingSyntheticProperty() throws Exception {
        when(commandClient.cancelByPayer(eq("PIX_AUTOMATICO"), eq(RECURRENCE_ID), eq("idem-nested-canc"), any()))
                .thenAnswer(invocation -> {
                    var req = invocation.getArgument(3, br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CancelAuthorizationRequest.class);
                    String serialized = new tools.jackson.databind.json.JsonMapper().writeValueAsString(req.normalized());
                    assertThat(serialized).doesNotContain("cancelerProvided");
                    return ResponseEntity.status(HttpStatus.OK).body(sampleCommandResult("CANCELED"));
                });

        mockMvc.perform(post("/v1/authorizations/{id}/cancel", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-nested-canc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLDB\", \"canceler\": {\"document\": \"52998224725\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));
    }

    private static CommandResultResponse sampleCommandResult(String status) {
        return new CommandResultResponse(
                "PIX_AUTOMATICO",
                RECURRENCE_ID,
                "11111111-1111-3111-8111-111111111111",
                "22222222-2222-3222-8222-222222222222",
                "SC1234567820260501ABCDEFGHIJK",
                1,
                status,
                true,
                "CFDB",
                null,
                null,
                Instant.parse("2026-05-01T10:00:00Z"),
                Instant.parse("2026-05-01T10:00:00Z"),
                null
        );
    }
}
