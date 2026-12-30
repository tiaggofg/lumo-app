package io.github.tiaggofg.lumo.domain.shopping;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;

import java.util.Locale;

public enum ShoppingListStatus {
    ACTIVE,
    COMPLETED;

    public static ShoppingListStatus parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainValidationException("status", "Shopping list status must not be blank.");
        }
        try {
            return ShoppingListStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DomainValidationException("status", "Invalid shopping list status: " + raw.trim());
        }
    }
}
