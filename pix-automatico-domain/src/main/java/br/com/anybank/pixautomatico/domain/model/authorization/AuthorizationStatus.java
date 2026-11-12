package br.com.anybank.pixautomatico.domain.model.authorization;

public enum AuthorizationStatus {
    PENDING,
    CONFIRMED,
    REJECTED,
    CANCELED,
    EXPIRED;

    public boolean isActive() {
        return this == PENDING || this == CONFIRMED;
    }

    public boolean canCancel() {
        return this == PENDING || this == CONFIRMED;
    }
}

