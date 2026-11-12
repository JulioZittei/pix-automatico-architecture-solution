package br.com.anybank.pixautomatico.authorizationapi.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.sqs.queues")
public record SqsQueuesProperties(
        String authorizationRequestInbound,
        String authorizationRequestInboundDlq,
        String cancellationRequestInbound,
        String cancellationRequestInboundDlq,
        String authorizationResponseInbound,
        String authorizationResponseInboundDlq
) {
}

