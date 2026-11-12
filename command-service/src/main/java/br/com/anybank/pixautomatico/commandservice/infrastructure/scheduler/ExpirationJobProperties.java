package br.com.anybank.pixautomatico.commandservice.infrastructure.scheduler;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pix.jobs.expiration")
public record ExpirationJobProperties(
        Boolean enabled,
        Long fixedDelayMs,
        Integer batchSize
) {
    private static final int DEFAULT_BATCH_SIZE = 50;

    public boolean isEnabled() {
        return enabled == null || enabled;
    }

    public int resolvedBatchSize() {
        if (batchSize == null || batchSize <= 0) {
            return DEFAULT_BATCH_SIZE;
        }
        return batchSize;
    }
}

