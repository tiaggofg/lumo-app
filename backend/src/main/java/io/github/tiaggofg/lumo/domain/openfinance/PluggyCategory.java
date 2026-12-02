package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;

import java.time.Instant;
import java.util.Objects;

public record PluggyCategory(
        String id,
        String description,
        String descriptionTranslated,
        String parentId,
        Instant updatedAt
) {
    public PluggyCategory {
        if (id == null || id.isBlank()) {
            throw new DomainValidationException("id", "Pluggy category id is required.");
        }
        id = id.trim();
        description = (description == null || description.isBlank()) ? id : description.trim();
        descriptionTranslated = (descriptionTranslated == null || descriptionTranslated.isBlank())
                ? description
                : descriptionTranslated.trim();
        parentId = (parentId == null || parentId.isBlank()) ? null : parentId.trim();
        updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }
}
