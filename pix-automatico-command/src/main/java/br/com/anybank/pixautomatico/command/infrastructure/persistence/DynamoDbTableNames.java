package br.com.anybank.pixautomatico.command.infrastructure.persistence;

public record DynamoDbTableNames(
        String stateTableName,
        String eventsTableName
) {
    public static DynamoDbTableNames defaults() {
        return new DynamoDbTableNames("pix-authorizations-state", "pix-authorization-events");
    }
}

