package br.com.anybank.pixautomatico.commandservice.presentation;

import br.com.anybank.pixautomatico.command.application.AcknowledgeAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.AuthorizationCommandUseCaseFactory;
import br.com.anybank.pixautomatico.command.application.CancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.ConfirmAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.DdaCancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.DdaCreateAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.EmprestimoCancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.EmprestimoCreateAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.ReceiveAuthorizationRequestCommandService;
import br.com.anybank.pixautomatico.command.application.RejectAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.SeguroCancelAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.SeguroCreateAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.UpsertQrCodeAuthorizationCommandService;
import br.com.anybank.pixautomatico.command.application.dto.AuthorizationCommandOutput;
import br.com.anybank.pixautomatico.command.application.dto.CommandExecutionResult;
import br.com.anybank.pixautomatico.commandservice.presentation.validation.ProductGroupSequenceSupport;
import br.com.anybank.pixautomatico.domain.model.AuthorizationConflictException;
import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.IdempotencyConflictException;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InternalAuthorizationCommandController.class)
@Import({CommandExceptionHandler.class, InternalAuthorizationCommandControllerTest.FactoryTestConfig.class})
class InternalAuthorizationCommandControllerTest {

    private static final String RECURRENCE_ID = "RR1234567820260501ABCDEFGHIJK";

    @TestConfiguration
    static class FactoryTestConfig {
        @Bean
        AuthorizationCommandUseCaseFactory authorizationCommandUseCaseFactory(
                UpsertQrCodeAuthorizationCommandService qrCodeService,
                DdaCreateAuthorizationCommandService ddaCreateService,
                SeguroCreateAuthorizationCommandService seguroCreateService,
                EmprestimoCreateAuthorizationCommandService emprestimoCreateService,
                ConfirmAuthorizationCommandService confirmService,
                RejectAuthorizationCommandService rejectService,
                CancelAuthorizationCommandService cancelService,
                DdaCancelAuthorizationCommandService ddaCancelService,
                SeguroCancelAuthorizationCommandService seguroCancelService,
                EmprestimoCancelAuthorizationCommandService emprestimoCancelService
        ) {
            when(qrCodeService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
            when(ddaCreateService.supportedProductType()).thenReturn(ProductType.DDA);
            when(seguroCreateService.supportedProductType()).thenReturn(ProductType.SEGURO);
            when(emprestimoCreateService.supportedProductType()).thenReturn(ProductType.EMPRESTIMO);
            when(confirmService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
            when(rejectService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
            when(cancelService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
            when(ddaCancelService.supportedProductType()).thenReturn(ProductType.DDA);
            when(seguroCancelService.supportedProductType()).thenReturn(ProductType.SEGURO);
            when(emprestimoCancelService.supportedProductType()).thenReturn(ProductType.EMPRESTIMO);

            return new AuthorizationCommandUseCaseFactory(
                    List.of(qrCodeService, ddaCreateService, seguroCreateService, emprestimoCreateService),
                    List.of(cancelService, ddaCancelService, seguroCancelService, emprestimoCancelService),
                    List.of(confirmService),
                    List.of(rejectService)
            );
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReceiveAuthorizationRequestCommandService receiveService;

    @MockitoBean
    private UpsertQrCodeAuthorizationCommandService qrCodeService;

    @MockitoBean
    private DdaCreateAuthorizationCommandService ddaCreateService;

    @MockitoBean
    private SeguroCreateAuthorizationCommandService seguroCreateService;

    @MockitoBean
    private EmprestimoCreateAuthorizationCommandService emprestimoCreateService;

    @MockitoBean
    private ConfirmAuthorizationCommandService confirmService;

    @MockitoBean
    private RejectAuthorizationCommandService rejectService;

    @MockitoBean
    private CancelAuthorizationCommandService cancelService;

    @MockitoBean
    private DdaCancelAuthorizationCommandService ddaCancelService;

    @MockitoBean
    private SeguroCancelAuthorizationCommandService seguroCancelService;

    @MockitoBean
    private EmprestimoCancelAuthorizationCommandService emprestimoCancelService;

    @MockitoBean
    private AcknowledgeAuthorizationCommandService acknowledgeService;

    @BeforeEach
    void setUp() {
        when(qrCodeService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
        when(ddaCreateService.supportedProductType()).thenReturn(ProductType.DDA);
        when(seguroCreateService.supportedProductType()).thenReturn(ProductType.SEGURO);
        when(emprestimoCreateService.supportedProductType()).thenReturn(ProductType.EMPRESTIMO);
        when(confirmService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
        when(rejectService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
        when(cancelService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
        when(ddaCancelService.supportedProductType()).thenReturn(ProductType.DDA);
        when(seguroCancelService.supportedProductType()).thenReturn(ProductType.SEGURO);
        when(emprestimoCancelService.supportedProductType()).thenReturn(ProductType.EMPRESTIMO);
    }

    @Test
    void shouldReturn201CreatedWhenReceivingAuthorizationRequest() throws Exception {
        AuthorizationCommandOutput output = sampleOutput("PENDING", true, "PDNG");
        when(receiveService.execute(any())).thenReturn(new CommandExecutionResult<>(output, false));

        String json = """
                {
                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV1",
                  "senderIspb": "12345678",
                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                  "requestId": "SC1234567820260501ABCDEFGHIJK",
                  "recurrenceType": "RCUR",
                  "frequency": "MNTH",
                  "firstCollectionDate": "2026-06-01",
                  "mandatory": false,
                  "amount": 99.90,
                  "creditor": {"name": "Academia", "document": "11222333000181", "ispb": "12345678"},
                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456", "ispb": "87654321"},
                  "contractNumber": "CT-001",
                  "recurrenceCreatedAt": "2026-05-01T10:00:00Z",
                  "requestCreatedAt": "2026-05-01T10:00:00Z",
                  "requestExpiresAt": "2026-05-15T10:00:00Z"
                }
                """;

        mockMvc.perform(post("/internal/v1/commands/authorization-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Idempotent-Replay", "false"))
                .andExpect(jsonPath("$.recurrenceId").value(RECURRENCE_ID))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void shouldReturn201CreatedOnIdempotentReplayWhenUpsertingQrCodeAndCreatingOtherProducts() throws Exception {
        AuthorizationCommandOutput output = sampleOutput("PENDING", null, null);
        when(qrCodeService.execute(any())).thenReturn(new CommandExecutionResult<>(output, true));
        when(seguroCreateService.execute(any())).thenReturn(new CommandExecutionResult<>(sampleOutput("CONFIRMED", true, "CFDB"), false));
        when(ddaCreateService.execute(any())).thenReturn(new CommandExecutionResult<>(sampleOutput("CONFIRMED", true, "CFDB"), false));

        String json = """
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
                """;

        mockMvc.perform(post("/internal/v1/commands/authorizations")
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-qr-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Idempotent-Replay", "true"))
                .andExpect(jsonPath("$.recurrenceId").value(RECURRENCE_ID));

        String seguroJson = """
                {
                  "recurrenceId": "SEG-2026-0001",
                  "recurrenceType": "RCUR",
                  "frequency": "MNTH",
                  "firstCollectionDate": "2026-06-01",
                  "finalCollectionDate": "2027-06-01",
                  "amount": 180.00,
                  "creditor": {"name": "Seguradora AnyBank", "document": "11222333000181"},
                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456"},
                  "contractNumber": "APOLICE-01"
                }
                """;

        mockMvc.perform(post("/internal/v1/commands/authorizations")
                        .header("X-Product-Type", "SEGURO")
                        .header("Idempotency-Key", "idem-seg-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seguroJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        verify(seguroCreateService).execute(any());

        String ddaJson = """
                {
                  "recurrenceId": "DDA-2026-0001",
                  "recurrenceType": "RCUR",
                  "frequency": "MNTH",
                  "firstCollectionDate": "2026-06-01",
                  "creditor": {"name": "Concessionaria", "document": "11222333000181"},
                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456"}
                }
                """;

        mockMvc.perform(post("/internal/v1/commands/authorizations")
                        .header("X-Product-Type", "DDA")
                        .header("Idempotency-Key", "idem-dda-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ddaJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        verify(ddaCreateService).execute(any());
    }

    @Test
    void shouldConfirmRejectAndCancelReturning200AndAsyncReceiverCommandsReturning201() throws Exception {
        AuthorizationCommandOutput confirmed = sampleOutput("CONFIRMED", true, "CFDB");
        when(confirmService.execute(any())).thenReturn(new CommandExecutionResult<>(confirmed, false));
        when(rejectService.execute(any())).thenReturn(new CommandExecutionResult<>(sampleOutput("REJECTED", false, null), false));
        when(cancelService.cancelByPayer(any())).thenReturn(new CommandExecutionResult<>(sampleOutput("CANCELED", true, "CCLD"), false));
        when(seguroCancelService.cancelByPayer(any())).thenReturn(new CommandExecutionResult<>(sampleOutput("CANCELED", true, "CCLD"), false));
        when(cancelService.cancelByReceiver(any())).thenReturn(new CommandExecutionResult<>(sampleOutput("CANCELED", true, "CCLD"), false));
        when(acknowledgeService.execute(any())).thenReturn(new CommandExecutionResult<>(confirmed, false));

        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"SC1234567820260501ABCDEFGHIJK\", \"journey\": 1, \"payerMunicipalityCode\": \"3550308\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Idempotent-Replay", "false"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-1b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"IS8765432120260501ABCDEFGHIJK\", \"journey\": 2, \"payerMunicipalityCode\": \"3550308\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/reject", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"SC1234567820260501ABCDEFGHIJK\", \"journey\": 1, \"rejectionReason\": \"AP13\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Idempotent-Replay", "false"))
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/cancel", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLDB\", \"cancelerDocument\": \"52998224725\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Idempotent-Replay", "false"))
                .andExpect(jsonPath("$.status").value("CANCELED"));

        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/cancel", "SEG-2026-0001")
                        .header("X-Product-Type", "SEGURO")
                        .header("Idempotency-Key", "idem-seg-cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLDB\", \"cancelerDocument\": \"52998224725\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));
        verify(seguroCancelService).cancelByPayer(any());

        mockMvc.perform(post("/internal/v1/commands/receiver-cancellations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV1",
                                  "senderIspb": "12345678",
                                  "cancellationId": "IC1234567820260501ABCDEFGHIJK",
                                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                                  "requestId": "SC1234567820260501ABCDEFGHIJK",
                                  "cancellationReason": "SLCR",
                                  "cancelerDocument": "11222333000181"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/internal/v1/commands/receiver-acknowledgements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV2",
                                  "senderIspb": "12345678",
                                  "statusInformationId": "IS1234567820260501ABCDEFGHIJK",
                                  "originalMessageReferenceId": "IS8765432120260501ABCDEFGHIJK",
                                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                                  "accepted": true
                                }
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldMapDomainExceptionsToRfc7807ProblemDetails() throws Exception {
        when(confirmService.execute(any())).thenThrow(new AuthorizationNotFoundException(RECURRENCE_ID));
        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-404")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"SC1234567820260501ABCDEFGHIJK\", \"journey\": 1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        when(rejectService.execute(any())).thenThrow(new AuthorizationConflictException("Already confirmed"));
        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/reject", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-409")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\": \"SC1234567820260501ABCDEFGHIJK\", \"journey\": 1, \"rejectionReason\": \"AP13\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        when(cancelService.cancelByPayer(any())).thenThrow(new IdempotencyConflictException("idem-422"));
        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/cancel", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-422")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLDB\", \"cancelerDocument\": \"52998224725\"}"))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.status").value(422));

        when(acknowledgeService.execute(any())).thenThrow(new DomainValidationException("Invalid domain rule"));
        mockMvc.perform(post("/internal/v1/commands/receiver-acknowledgements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV2",
                                  "senderIspb": "12345678",
                                  "statusInformationId": "IS1234567820260501ABCDEFGHIJK",
                                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                                  "accepted": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/cancel", RECURRENCE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLDB\", \"cancelerDocument\": \"52998224725\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shouldValidateCommandRequestBodiesViaBeanValidationWhilePreservingAsyncRejectionFlow() throws Exception {
        assertThat(ProductGroupSequenceSupport.resolveGroups(Object.class, new Object()))
                .containsExactly(Object.class, br.com.anybank.pixautomatico.commandservice.presentation.validation.PixAutomaticoGroup.class);

        mockMvc.perform(post("/internal/v1/commands/authorizations")
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-qr")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "journey": 1,
                                  "recurrenceId": "BAD",
                                  "recurrenceType": "RCUR",
                                  "frequency": "MNTH",
                                  "firstCollectionDate": "2026-06-01",
                                  "amount": 10.999,
                                  "creditor": {"name": "", "document": "123", "ispb": "12"},
                                  "payer": {"document": "123", "branch": "99999", "accountNumber": "abc", "ispb": "12"},
                                  "debtor": {"name": "", "document": "123"},
                                  "contractNumber": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations").isArray())
                .andExpect(jsonPath("$.violations").isNotEmpty());

        mockMvc.perform(post("/internal/v1/commands/authorizations")
                        .header("X-Product-Type", "SEGURO")
                        .header("Idempotency-Key", "idem-bv-seguro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recurrenceId": "SEG-2026-0001",
                                  "recurrenceType": "RCUR",
                                  "frequency": "MNTH",
                                  "firstCollectionDate": "2026-06-01",
                                  "creditor": {"name": "Seguradora", "document": "11222333000181"},
                                  "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456"}
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations").isNotEmpty());

        mockMvc.perform(post("/internal/v1/commands/authorizations")
                        .header("X-Product-Type", "UNKNOWN_PRODUCT")
                        .header("Idempotency-Key", "idem-unknown-prod")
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

        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/confirm", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-c")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"journey\": 1, \"payerMunicipalityCode\": \"3550308\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations[0].field").value("requestId"));

        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/reject", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-r")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"journey\": 1, \"rejectionReason\": \"AP13\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations[0].field").value("requestId"));

        mockMvc.perform(post("/internal/v1/commands/authorizations/{id}/cancel", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-bv-x")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cancellationReason\": \"SLCR\", \"cancelerDocument\": \"bad\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations").isNotEmpty());

        mockMvc.perform(post("/internal/v1/commands/authorization-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recurrenceId\": \"\", \"requestId\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations").isNotEmpty());

        mockMvc.perform(post("/internal/v1/commands/receiver-cancellations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recurrenceId\": \"\", \"cancellationId\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations").isNotEmpty());

        mockMvc.perform(post("/internal/v1/commands/receiver-acknowledgements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body validation failed"))
                .andExpect(jsonPath("$.violations").isNotEmpty());

        verifyNoInteractions(qrCodeService, confirmService, rejectService, cancelService, acknowledgeService, receiveService);

        AuthorizationCommandOutput rejectedByDomain = sampleOutput(null, false, null);
        when(receiveService.execute(any())).thenReturn(new CommandExecutionResult<>(rejectedByDomain, false));

        mockMvc.perform(post("/internal/v1/commands/authorization-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV1",
                                  "senderIspb": "12345678",
                                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                                  "requestId": "SC1234567820260501ABCDEFGHIJK",
                                  "creditor": {"name": "Academia", "document": "INVALID_CNPJ", "ispb": "12345678"}
                                }
                                """))
                .andExpect(status().isCreated());

        when(qrCodeService.execute(any())).thenReturn(new CommandExecutionResult<>(sampleOutput("PENDING", null, null), false));
        mockMvc.perform(post("/internal/v1/commands/authorizations")
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .header("Idempotency-Key", "idem-qr-debtor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "journey": 3,
                                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                                  "recurrenceType": "RCUR",
                                  "frequency": "MNTH",
                                  "firstCollectionDate": "2026-06-01",
                                  "maximumAmountFloor": 120.00,
                                  "creditor": {"name": "Escola", "document": "11222333000181", "ispb": "12345678"},
                                  "payer": {"document": "52998224725", "branch": "", "accountNumber": "123456", "ispb": "87654321"},
                                  "debtor": {"name": "Aluno", "document": "11144477735"},
                                  "contractNumber": "CT-003",
                                  "description": "Mensalidade escolar"
                                }
                                """))
                .andExpect(status().isCreated());
    }

    private static AuthorizationCommandOutput sampleOutput(String status, Boolean accepted, String mandateStatus) {
        return new AuthorizationCommandOutput(
                "PIX_AUTOMATICO",
                RECURRENCE_ID,
                "11111111-1111-3111-8111-111111111111",
                "22222222-2222-3222-8222-222222222222",
                "SC1234567820260501ABCDEFGHIJK",
                1,
                status,
                accepted,
                mandateStatus,
                null,
                null,
                Instant.parse("2026-05-01T10:00:00Z"),
                null,
                null
        );
    }
}
