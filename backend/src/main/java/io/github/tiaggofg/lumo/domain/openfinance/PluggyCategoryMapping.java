package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PluggyCategoryMapping(
        String pluggyCategoryId,
        UUID lumoCategoryId,
        Instant updatedAt
) {
    public PluggyCategoryMapping {
        if (pluggyCategoryId == null || pluggyCategoryId.isBlank()) {
            throw new DomainValidationException("pluggyCategoryId", "Pluggy category id is required.");
        }
        if (lumoCategoryId == null) {
            throw new DomainValidationException("lumoCategoryId", "Lumo category id is required.");
        }
        pluggyCategoryId = pluggyCategoryId.trim();
        updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }
}
