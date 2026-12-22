package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationRequestPayload;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationResponseInboundPayload;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.CancelAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.ConfirmAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.PartyCreditorDto;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.PartyPayerDto;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.ReceiverCancellationCommandDto;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.RejectAuthorizationRequest;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.config.DownstreamServicesProperties;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.config.HttpClientsConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DownstreamClientsTest {

    private static final String RECURRENCE_ID = "RR1234567820260501ABCDEFGHIJK";

    @Test
    void shouldInvokeAllCommandServiceEndpointsWithHeadersAndBodies() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://command-service:8081");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CommandServiceClient client = new CommandServiceClient(builder.build());

        String commandJson = """
                {"productType":"PIX_AUTOMATICO","recurrenceId":"RR1234567820260501ABCDEFGHIJK","status":"PENDING"}
                """;

        server.expect(requestTo("http://command-service:8081/internal/v1/commands/authorization-requests"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .header("X-Idempotent-Replay", "false")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(commandJson));

        server.expect(requestTo("http://command-service:8081/internal/v1/commands/authorizations"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Product-Type", "PIX_AUTOMATICO"))
                .andExpect(header("Idempotency-Key", "idem-1"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body(commandJson));

        server.expect(requestTo("http://command-service:8081/internal/v1/commands/authorizations/" + RECURRENCE_ID + "/confirm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Product-Type", "PIX_AUTOMATICO"))
                .andExpect(header("Idempotency-Key", "idem-2"))
                .andRespond(withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body(commandJson));

        server.expect(requestTo("http://command-service:8081/internal/v1/commands/authorizations/" + RECURRENCE_ID + "/reject"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Product-Type", "PIX_AUTOMATICO"))
                .andExpect(header("Idempotency-Key", "idem-3"))
                .andRespond(withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body(commandJson));

        server.expect(requestTo("http://command-service:8081/internal/v1/commands/authorizations/" + RECURRENCE_ID + "/cancel"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Product-Type", "PIX_AUTOMATICO"))
                .andExpect(header("Idempotency-Key", "idem-4"))
                .andRespond(withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body(commandJson));

        server.expect(requestTo("http://command-service:8081/internal/v1/commands/receiver-cancellations"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body(commandJson));

        server.expect(requestTo("http://command-service:8081/internal/v1/commands/receiver-acknowledgements"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body(commandJson));

        var r1 = client.receiveAuthorizationRequest(new AuthorizationRequestPayload(
                "M12345678ABCDEFGHIJKLMNOPQRSTUV1", "12345678", RECURRENCE_ID, "SC1234567820260501ABCDEFGHIJK",
                "RCUR", "MNTH", LocalDate.of(2026, 6, 1), null, false, new BigDecimal("50.00"), null,
                new PartyCreditorDto("Loja", "11222333000181", "12345678"),
                new PartyPayerDto("52998224725", "0001", "123456", "87654321"),
                null, "CT-1", null, Instant.now(), Instant.now(), Instant.now()
        ));
        assertThat(r1.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        client.upsertQrCode("PIX_AUTOMATICO", "idem-1", new AuthorizationRequest(
                2, RECURRENCE_ID, "RCUR", "MNTH", LocalDate.of(2026, 6, 1), null, new BigDecimal("50.00"), null,
                new PartyCreditorDto("Loja", "11222333000181", "12345678"),
                new PartyPayerDto("52998224725", "0001", "123456", "87654321"),
                null, "CT-1", null, null
        ));
        client.confirmAuthorization("PIX_AUTOMATICO", RECURRENCE_ID, "idem-2",
                new ConfirmAuthorizationRequest("SC1234567820260501ABCDEFGHIJK", 1, "3550308"));
        client.rejectAuthorization("PIX_AUTOMATICO", RECURRENCE_ID, "idem-3",
                new RejectAuthorizationRequest("SC1234567820260501ABCDEFGHIJK", 1, "AP13"));
        client.cancelByPayer("PIX_AUTOMATICO", RECURRENCE_ID, "idem-4", new CancelAuthorizationRequest("SLDB", "52998224725"));
        client.cancelByReceiver(new ReceiverCancellationCommandDto(
                "M12345678ABCDEFGHIJKLMNOPQRSTUV1", "12345678", "IC1234567820260501ABCDEFGHIJK",
                RECURRENCE_ID, "SC1234567820260501ABCDEFGHIJK", "SLCR", "11222333000181", Instant.now()
        ));
        client.acknowledgeByReceiver(new AuthorizationResponseInboundPayload(
                "M12345678ABCDEFGHIJKLMNOPQRSTUV2", "12345678", "IS1234567820260501ABCDEFGHIJK",
                "IS8765432120260501ABCDEFGHIJK", RECURRENCE_ID, true, null
        ));

        server.verify();
    }

    @Test
    void shouldInvokeQueryServiceEndpointsAndWireRestClients() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://query-service:8082");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        QueryServiceClient queryClient = new QueryServiceClient(builder.build());

        server.expect(requestTo("http://query-service:8082/internal/v1/queries/authorizations/" + RECURRENCE_ID))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Product-Type", "PIX_AUTOMATICO"))
                .andRespond(withSuccess("""
                        {"productType":"PIX_AUTOMATICO","recurrenceId":"RR1234567820260501ABCDEFGHIJK","journey":1,"status":"PENDING","mandatory":false}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo("http://query-service:8082/internal/v1/queries/authorizations/" + RECURRENCE_ID + "?requestId=SC1234567820260501ABCDEFGHIJK"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Product-Type", "PIX_AUTOMATICO"))
                .andRespond(withSuccess("""
                        {"productType":"PIX_AUTOMATICO","recurrenceId":"RR1234567820260501ABCDEFGHIJK","requestId":"SC1234567820260501ABCDEFGHIJK","journey":1,"status":"PENDING","mandatory":false}
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo("http://query-service:8082/internal/v1/queries/payers/52998224725/authorizations?status=PENDING"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Product-Type", "PIX_AUTOMATICO"))
                .andRespond(withSuccess("""
                        [{"productType":"PIX_AUTOMATICO","recurrenceId":"RR1234567820260501ABCDEFGHIJK","requestId":"SC1234567820260501ABCDEFGHIJK","journey":1,"status":"PENDING"}]
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo("http://query-service:8082/internal/v1/queries/payers/52998224725/authorizations"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Product-Type", "PIX_AUTOMATICO"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(queryClient.getAuthorization("PIX_AUTOMATICO", RECURRENCE_ID, null).recurrenceId()).isEqualTo(RECURRENCE_ID);
        assertThat(queryClient.getAuthorization("PIX_AUTOMATICO", RECURRENCE_ID, "SC1234567820260501ABCDEFGHIJK").requestId())
                .isEqualTo("SC1234567820260501ABCDEFGHIJK");
        assertThat(queryClient.listByPayer("PIX_AUTOMATICO", "52998224725", "PENDING")).hasSize(1);
        assertThat(queryClient.listByPayer("PIX_AUTOMATICO", "52998224725", null)).isEmpty();
        server.verify();

        HttpClientsConfig config = new HttpClientsConfig();
        DownstreamServicesProperties props = new DownstreamServicesProperties("http://localhost:8081", "http://localhost:8082");
        assertThat(config.commandRestClient(RestClient.builder(), props)).isNotNull();
        assertThat(config.queryRestClient(RestClient.builder(), props)).isNotNull();

        DownstreamServicesProperties blankProps = new DownstreamServicesProperties("", null);
        assertThat(config.commandRestClient(RestClient.builder(), blankProps)).isNotNull();
        assertThat(config.queryRestClient(RestClient.builder(), blankProps)).isNotNull();
    }

    @Test
    void shouldAutoConfigureRestClientBuilderAndWireDownstreamClientsInSpringContext() {
        Class<?>[] autoConfigs = ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader())
                .getCandidates()
                .stream()
                .filter(name -> name.startsWith("org.springframework.boot.restclient."))
                .map(DownstreamClientsTest::loadClassOrNull)
                .filter(java.util.Objects::nonNull)
                .toArray(Class<?>[]::new);

        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(autoConfigs))
                .withUserConfiguration(PropsTestConfig.class, HttpClientsConfig.class, CommandServiceClient.class, QueryServiceClient.class)
                .withPropertyValues(
                        "pix.downstream.command-base-url=http://command-service:8081",
                        "pix.downstream.query-base-url=http://query-service:8082"
                )
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(RestClient.Builder.class);
                    assertThat(context).hasSingleBean(CommandServiceClient.class);
                    assertThat(context).hasSingleBean(QueryServiceClient.class);
                });
    }

    private static Class<?> loadClassOrNull(String className) {
        try {
            return Class.forName(className);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Configuration
    @EnableConfigurationProperties(DownstreamServicesProperties.class)
    static class PropsTestConfig {
    }
}
