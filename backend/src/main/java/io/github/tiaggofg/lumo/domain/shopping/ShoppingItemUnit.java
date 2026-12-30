package io.github.tiaggofg.lumo.domain.shopping;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;

import java.util.Locale;

public enum ShoppingItemUnit {
    UN,
    KG,
    G,
    L,
    ML,
    PCT,
    CX,
    DZ,
    M,
    PAR;

    public static ShoppingItemUnit parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainValidationException("unit", "Shopping item unit must not be blank.");
        }
        try {
            return ShoppingItemUnit.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DomainValidationException("unit", "Invalid shopping item unit: " + raw.trim());
        }
    }
}
