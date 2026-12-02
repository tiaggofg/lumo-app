package io.github.tiaggofg.lumo.domain.openfinance;

import java.util.Locale;

public enum BankItemExecutionStatus {
    CREATED,
    UPDATING,
    UPDATED,
    WAITING_USER_INPUT,
    LOGIN_ERROR,
    OUTDATED,
    ERROR;

    public static BankItemExecutionStatus fromPluggy(String raw) {
        if (raw == null || raw.isBlank()) {
            return UPDATED;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "CREATED" -> CREATED;
            case "UPDATING", "MERGE_IN_PROGRESS", "PARTIAL_SUCCESS" -> UPDATING;
            case "UPDATED", "SUCCESS" -> UPDATED;
            case "WAITING_USER_INPUT", "WAITING_USER_ACTION" -> WAITING_USER_INPUT;
            case "LOGIN_ERROR", "INVALID_CREDENTIALS", "USER_AUTHORIZATION_REVOKED", "USER_AUTHORIZATION_NOT_GRANTED" -> LOGIN_ERROR;
            case "OUTDATED" -> OUTDATED;
            default -> ERROR;
        };
    }

    public boolean needsReauthentication() {
        return this == LOGIN_ERROR || this == OUTDATED || this == WAITING_USER_INPUT;
    }
}
