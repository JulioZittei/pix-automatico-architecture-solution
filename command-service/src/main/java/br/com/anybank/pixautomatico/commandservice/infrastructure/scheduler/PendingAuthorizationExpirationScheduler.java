package br.com.anybank.pixautomatico.commandservice.infrastructure.scheduler;

import br.com.anybank.pixautomatico.command.application.ExpireAuthorizationCommandService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PendingAuthorizationExpirationScheduler {

    private final ExpireAuthorizationCommandService expireService;
    private final ExpirationJobProperties properties;

    @Scheduled(fixedDelayString = "${pix.jobs.expiration.fixed-delay-ms:30000}")
    public void expireOverdueAuthorizations() {
        if (!properties.isEnabled()) {
            return;
        }
        runBatchExpiration();
    }

    private void runBatchExpiration() {
        try {
            int expired = expireService.expireOverduePending(properties.resolvedBatchSize());
            logIfAnyExpired(expired);
        } catch (RuntimeException ex) {
            log.error("Failed to execute overdue authorization expiration job", ex);
        }
    }

    private void logIfAnyExpired(int expired) {
        if (expired <= 0) {
            return;
        }
        log.info("Expired {} overdue PENDING authorization(s)", expired);
    }
}

