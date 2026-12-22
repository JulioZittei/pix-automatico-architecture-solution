package br.com.anybank.pixautomatico.authorizationapi;

import com.sun.net.httpserver.HttpServer;
import io.awspring.cloud.sqs.operations.SqsOperations;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CqrsHttpAndSqsFlowIT {

    @Container
    static final LocalStackContainer LOCALSTACK = new LocalStackContainer(
            DockerImageName.parse("localstack/localstack:4.12.0")
    );

    private static HttpServer mockDownstreamServer;
    private static final List<String> recordedPaths = new CopyOnWriteArrayList<>();

    @LocalServerPort
    private int port;

    @Autowired
    private SqsOperations sqsOperations;

    @BeforeAll
    static void setUpInfra() throws IOException {
        try (SqsClient sqs = SqsClient.builder()
                .endpointOverride(LOCALSTACK.getEndpoint())
                .region(Region.of(LOCALSTACK.getRegion()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(LOCALSTACK.getAccessKey(), LOCALSTACK.getSecretKey())
                ))
                .build()) {
            for (String queue : List.of(
                    "authorization-request-inbound",
                    "authorization-request-inbound-dlq",
                    "cancellation-request-inbound",
                    "cancellation-request-inbound-dlq",
                    "authorization-response-inbound",
                    "authorization-response-inbound-dlq"
            )) {
                sqs.createQueue(b -> b.queueName(queue));
            }
        }

        mockDownstreamServer = HttpServer.create(new InetSocketAddress(0), 0);
        mockDownstreamServer.createContext("/internal/v1/commands", exchange -> {
            String path = exchange.getRequestURI().getPath();
            recordedPaths.add(path);
            int statusCode = path.endsWith("/confirm") || path.endsWith("/reject") || path.endsWith("/cancel")
                    ? 200
                    : 201;
            byte[] resp = "{\"productType\":\"PIX_AUTOMATICO\",\"recurrenceId\":\"RR1234567820260501ABCDEFGHIJK\",\"status\":\"PENDING\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.getResponseHeaders().add("X-Idempotent-Replay", "false");
            exchange.sendResponseHeaders(statusCode, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        mockDownstreamServer.createContext("/internal/v1/queries", exchange -> {
            recordedPaths.add(exchange.getRequestURI().getPath());
            byte[] resp = "{\"productType\":\"PIX_AUTOMATICO\",\"recurrenceId\":\"RR1234567820260501ABCDEFGHIJK\",\"status\":\"PENDING\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        mockDownstreamServer.start();
    }

    @AfterAll
    static void tearDownInfra() {
        if (mockDownstreamServer != null) {
            mockDownstreamServer.stop(0);
        }
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.aws.endpoint", () -> LOCALSTACK.getEndpoint().toString());
        registry.add("spring.cloud.aws.region.static", LOCALSTACK::getRegion);
        registry.add("spring.cloud.aws.credentials.access-key", LOCALSTACK::getAccessKey);
        registry.add("spring.cloud.aws.credentials.secret-key", LOCALSTACK::getSecretKey);
        registry.add("app.services.command-base-url",
                () -> "http://localhost:" + mockDownstreamServer.getAddress().getPort());
        registry.add("app.services.query-base-url",
                () -> "http://localhost:" + mockDownstreamServer.getAddress().getPort());
    }

    @Test
    void shouldOrchestrateHttpCommandsQueriesAndInboundSqsMessages() throws InterruptedException {
        RestClient client = RestClient.builder().baseUrl("http://localhost:" + port).build();

        assertThatThrownBy(() -> client.post()
                .uri("/v1/authorizations")
                .header("X-Product-Type", "PIX_AUTOMATICO")
                .header("Idempotency-Key", "idem-http-it-invalid")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"journey\": 2}")
                .retrieve()
                .toBodilessEntity())
                .isInstanceOf(org.springframework.web.client.HttpClientErrorException.BadRequest.class)
                .hasMessageContaining("violations");
        assertThat(recordedPaths).doesNotContain("/internal/v1/commands/authorizations");

        var qrResponse = client.post()
                .uri("/v1/authorizations")
                .header("X-Product-Type", "PIX_AUTOMATICO")
                .header("Idempotency-Key", "idem-http-it-qr")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "journey": 2,
                          "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                          "recurrenceType": "RCUR",
                          "frequency": "MNTH",
                          "firstCollectionDate": "2026-06-01",
                          "amount": 55.00,
                          "creditor": {"name": "Streaming", "document": "11222333000181", "ispb": "12345678"},
                          "payer": {"document": "52998224725", "branch": "0001", "accountNumber": "123456", "ispb": "87654321"},
                          "contractNumber": "CT-IT-001"
                        }
                        """)
                .retrieve()
                .toBodilessEntity();
        assertThat(qrResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        var postResponse = client.post()
                .uri("/v1/authorizations/RR1234567820260501ABCDEFGHIJK/confirm")
                .header("X-Product-Type", "PIX_AUTOMATICO")
                .header("Idempotency-Key", "idem-http-it-1")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"requestId\":\"SC1234567820260501ABCDEFGHIJK\",\"journey\":1,\"payerMunicipalityCode\":\"3550308\"}")
                .retrieve()
                .toBodilessEntity();
        assertThat(postResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        var getResponse = client.get()
                .uri("/v1/authorizations/RR1234567820260501ABCDEFGHIJK")
                .header("X-Product-Type", "PIX_AUTOMATICO")
                .retrieve()
                .toEntity(String.class);
        assertThat(getResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        sqsOperations.send("authorization-request-inbound", """
                {
                  "messageId": "M12345678ABCDEFGHIJKLMNOPQRSTUV1",
                  "senderIspb": "12345678",
                  "recurrenceId": "RR1234567820260501ABCDEFGHIJK",
                  "requestId": "SC1234567820260501ABCDEFGHIJK",
                  "recurrenceType": "RCUR",
                  "frequency": "MNTH",
                  "firstCollectionDate": "2026-06-01",
                  "mandatory": false,
                  "amount": 99.90
                }
                """);

        long deadline = System.currentTimeMillis() + Duration.ofSeconds(15).toMillis();
        while (System.currentTimeMillis() < deadline
                && !recordedPaths.contains("/internal/v1/commands/authorization-requests")) {
            Thread.sleep(250);
        }

        assertThat(recordedPaths).contains(
                "/internal/v1/commands/authorizations",
                "/internal/v1/commands/authorizations/RR1234567820260501ABCDEFGHIJK/confirm",
                "/internal/v1/queries/authorizations/RR1234567820260501ABCDEFGHIJK",
                "/internal/v1/commands/authorization-requests"
        );
    }
}
