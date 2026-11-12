package br.com.anybank.pixautomatico.command.application.dto;

public record CommandExecutionResult<T>(
        T output,
        boolean replayedFromIdempotency
) {
}

