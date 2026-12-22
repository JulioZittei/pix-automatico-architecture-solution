package br.com.anybank.pixautomatico.queryservice.presentation;

import br.com.anybank.pixautomatico.domain.model.AuthorizationNotFoundException;
import br.com.anybank.pixautomatico.domain.model.DomainValidationException;
import br.com.anybank.pixautomatico.domain.model.commons.ProductType;
import br.com.anybank.pixautomatico.query.application.AuthorizationQueryService;
import br.com.anybank.pixautomatico.query.application.AuthorizationQueryUseCaseFactory;
import br.com.anybank.pixautomatico.query.application.DdaAuthorizationQueryService;
import br.com.anybank.pixautomatico.query.application.EmprestimoAuthorizationQueryService;
import br.com.anybank.pixautomatico.query.application.SeguroAuthorizationQueryService;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationOutput;
import br.com.anybank.pixautomatico.query.application.dto.AuthorizationSummaryOutput;
import br.com.anybank.pixautomatico.query.application.dto.CreditorOutput;
import br.com.anybank.pixautomatico.query.application.dto.PayerOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InternalAuthorizationQueryController.class)
@Import({QueryExceptionHandler.class, InternalAuthorizationQueryControllerTest.FactoryTestConfig.class})
class InternalAuthorizationQueryControllerTest {

    private static final String RECURRENCE_ID = "RR1234567820260501ABCDEFGHIJK";
    private static final String PAYER_DOC = "52998224725";

    @TestConfiguration
    static class FactoryTestConfig {
        @Bean
        AuthorizationQueryUseCaseFactory authorizationQueryUseCaseFactory(
                AuthorizationQueryService queryService,
                DdaAuthorizationQueryService ddaQueryService,
                SeguroAuthorizationQueryService seguroQueryService,
                EmprestimoAuthorizationQueryService emprestimoQueryService
        ) {
            when(queryService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
            when(ddaQueryService.supportedProductType()).thenReturn(ProductType.DDA);
            when(seguroQueryService.supportedProductType()).thenReturn(ProductType.SEGURO);
            when(emprestimoQueryService.supportedProductType()).thenReturn(ProductType.EMPRESTIMO);
            return new AuthorizationQueryUseCaseFactory(
                    List.of(queryService, ddaQueryService, seguroQueryService, emprestimoQueryService)
            );
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthorizationQueryService queryService;

    @MockitoBean
    private DdaAuthorizationQueryService ddaQueryService;

    @MockitoBean
    private SeguroAuthorizationQueryService seguroQueryService;

    @MockitoBean
    private EmprestimoAuthorizationQueryService emprestimoQueryService;

    @BeforeEach
    void setUp() {
        when(queryService.supportedProductType()).thenReturn(ProductType.PIX_AUTOMATICO);
        when(ddaQueryService.supportedProductType()).thenReturn(ProductType.DDA);
        when(seguroQueryService.supportedProductType()).thenReturn(ProductType.SEGURO);
        when(emprestimoQueryService.supportedProductType()).thenReturn(ProductType.EMPRESTIMO);
    }

    @Test
    void shouldGetAuthorizationByRecurrenceIdAndOptionallyByAccount() throws Exception {
        AuthorizationOutput detailed = sampleOutput();
        when(queryService.findByRecurrenceId(RECURRENCE_ID)).thenReturn(detailed);
        when(queryService.findByRecurrenceAndRequestId(RECURRENCE_ID, "SC1234567820260501ABCDEFGHIJK")).thenReturn(detailed);
        when(queryService.findByRecurrenceAndAccount(RECURRENCE_ID, "0001", "123456")).thenReturn(detailed);
        when(seguroQueryService.findByRecurrenceId("SEG-2026-0001")).thenReturn(detailed);

        mockMvc.perform(get("/internal/v1/queries/authorizations/{id}", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recurrenceId").value(RECURRENCE_ID))
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(get("/internal/v1/queries/authorizations/{id}", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .param("requestId", "SC1234567820260501ABCDEFGHIJK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value("SC1234567820260501ABCDEFGHIJK"));
        verify(queryService).findByRecurrenceAndRequestId(RECURRENCE_ID, "SC1234567820260501ABCDEFGHIJK");

        mockMvc.perform(get("/internal/v1/queries/authorizations/{id}", RECURRENCE_ID)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .param("branch", "0001")
                        .param("accountNumber", "123456"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recurrenceId").value(RECURRENCE_ID));

        mockMvc.perform(get("/internal/v1/queries/authorizations/{id}", "SEG-2026-0001")
                        .header("X-Product-Type", "SEGURO"))
                .andExpect(status().isOk());
        verify(seguroQueryService).findByRecurrenceId("SEG-2026-0001");
    }

    @Test
    void shouldListAuthorizationsByPayerDocumentAndStatus() throws Exception {
        AuthorizationSummaryOutput summary = new AuthorizationSummaryOutput(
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
        when(queryService.listByPayerDocumentAndStatus(PAYER_DOC, "PENDING")).thenReturn(List.of(summary));

        mockMvc.perform(get("/internal/v1/queries/payers/{doc}/authorizations", PAYER_DOC)
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].recurrenceId").value(RECURRENCE_ID))
                .andExpect(jsonPath("$[0].requestId").value("SC1234567820260501ABCDEFGHIJK"))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void shouldReturn404And400ProblemDetailsWhenQueryFails() throws Exception {
        when(queryService.findByRecurrenceId("UNKNOWN")).thenThrow(new AuthorizationNotFoundException("UNKNOWN"));
        mockMvc.perform(get("/internal/v1/queries/authorizations/UNKNOWN")
                        .header("X-Product-Type", "PIX_AUTOMATICO"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        when(queryService.listByPayerDocumentAndStatus("INVALID", "PENDING"))
                .thenThrow(new DomainValidationException("Invalid document"));
        mockMvc.perform(get("/internal/v1/queries/payers/INVALID/authorizations")
                        .header("X-Product-Type", "PIX_AUTOMATICO")
                        .param("status", "PENDING"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/internal/v1/queries/authorizations/{id}", RECURRENCE_ID))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    private static AuthorizationOutput sampleOutput() {
        return new AuthorizationOutput(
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
                new CreditorOutput("Academia", "11222333000181", "12345678"),
                new PayerOutput(PAYER_DOC, "0001", "123456", "87654321"),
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
    }
}
