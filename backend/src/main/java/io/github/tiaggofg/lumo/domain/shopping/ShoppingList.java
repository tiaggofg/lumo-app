package io.github.tiaggofg.lumo.domain.shopping;

import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.stereotype.AggregateRoot;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class ShoppingList implements AggregateRoot<UUID> {

    public static final int MAX_TITLE_LENGTH = 120;
    public static final int MAX_NOTES_LENGTH = 500;
    private static final String NOW_REQUIRED = "now must not be null";

    private final UUID id;
    private String title;
    private String notes;
    private ShoppingListStatus status;
    private Instant completedAt;
    private final Instant createdAt;
    private Instant updatedAt;

    private ShoppingList(
            UUID id,
            String title,
            String notes,
            ShoppingListStatus status,
            Instant completedAt,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.title = validateTitle(title);
        this.notes = normalizeOptionalText(notes, MAX_NOTES_LENGTH, "notes", "Shopping list notes");
        if (status == null) {
            throw new DomainValidationException("status", "Shopping list status is required.");
        }
        validateCompletionConsistency(status, completedAt);
        this.status = status;
        this.completedAt = completedAt;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static ShoppingList create(String title, String notes, Instant now) {
        Instant timestamp = Objects.requireNonNull(now, NOW_REQUIRED);
        return new ShoppingList(
                UUID.randomUUID(),
                title,
                notes,
                ShoppingListStatus.ACTIVE,
                null,
                timestamp,
                timestamp
        );
    }

    public static ShoppingList reconstitute(
            UUID id,
            String title,
            String notes,
            ShoppingListStatus status,
            Instant completedAt,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new ShoppingList(id, title, notes, status, completedAt, createdAt, updatedAt);
    }

    public void ensureActiveForMutation() {
        if (this.status == ShoppingListStatus.COMPLETED) {
            throw new BusinessRuleViolationException("Completed shopping list is read-only.");
        }
    }

    public ShoppingList update(String title, String notes, Instant now) {
        Instant timestamp = Objects.requireNonNull(now, NOW_REQUIRED);
        ensureActiveForMutation();
        this.title = validateTitle(title);
        this.notes = normalizeOptionalText(notes, MAX_NOTES_LENGTH, "notes", "Shopping list notes");
        this.updatedAt = timestamp;
        return this;
    }

    public ShoppingList complete(Instant now) {
        Instant timestamp = Objects.requireNonNull(now, NOW_REQUIRED);
        if (this.status == ShoppingListStatus.COMPLETED) {
            throw new BusinessRuleViolationException("Shopping list is already completed.");
        }
        this.status = ShoppingListStatus.COMPLETED;
        this.completedAt = timestamp;
        this.updatedAt = timestamp;
        return this;
    }

    public ShoppingList reopen(Instant now) {
        Instant timestamp = Objects.requireNonNull(now, NOW_REQUIRED);
        if (this.status == ShoppingListStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Shopping list is already active.");
        }
        this.status = ShoppingListStatus.ACTIVE;
        this.completedAt = null;
        this.updatedAt = timestamp;
        return this;
    }

    public ShoppingList touch(Instant now) {
        this.updatedAt = Objects.requireNonNull(now, NOW_REQUIRED);
        return this;
    }

    private static String validateTitle(String value) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException("title", "Shopping list title must not be blank.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_TITLE_LENGTH) {
            throw new DomainValidationException(
                    "title",
                    "Shopping list title must not exceed " + MAX_TITLE_LENGTH + " characters."
            );
        }
        return trimmed;
    }

    private static String normalizeOptionalText(String value, int maxLength, String field, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new DomainValidationException(
                    field,
                    label + " must not exceed " + maxLength + " characters."
            );
        }
        return trimmed;
    }

    private static void validateCompletionConsistency(ShoppingListStatus status, Instant completedAt) {
        if (status == ShoppingListStatus.ACTIVE && completedAt != null) {
            throw new DomainValidationException("completedAt", "Active shopping list must not have completedAt.");
        }
        if (status == ShoppingListStatus.COMPLETED && completedAt == null) {
            throw new DomainValidationException("completedAt", "Completed shopping list requires completedAt.");
        }
    }

    @Override
    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getNotes() {
        return notes;
    }

    public ShoppingListStatus getStatus() {
        return status;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ShoppingList other)) {
            return false;
        }
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
