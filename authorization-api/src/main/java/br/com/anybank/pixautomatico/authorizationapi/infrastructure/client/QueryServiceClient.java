package br.com.anybank.pixautomatico.authorizationapi.infrastructure.client;

import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationDetailResponse;
import br.com.anybank.pixautomatico.authorizationapi.infrastructure.client.dto.AuthorizationSummaryResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Optional;

@Component
public class QueryServiceClient {

    private static final ParameterizedTypeReference<List<AuthorizationSummaryResponse>> SUMMARY_LIST_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    public QueryServiceClient(@Qualifier("queryRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public AuthorizationDetailResponse getAuthorization(String recurrenceId) {
        return restClient.get()
                .uri("/internal/v1/queries/authorizations/{recurrenceId}", recurrenceId)
                .retrieve()
                .body(AuthorizationDetailResponse.class);
    }

    public List<AuthorizationSummaryResponse> listByPayer(String payerDocument, String status) {
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/internal/v1/queries/payers/{payerDocument}/authorizations")
                        .queryParamIfPresent("status", Optional.ofNullable(status).filter(s -> !s.isBlank()))
                        .build(payerDocument))
                .retrieve()
                .body(SUMMARY_LIST_TYPE);
    }
}

