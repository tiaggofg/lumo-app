package io.github.tiaggofg.lumo.infrastructure.persistence.shopping;

import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "shopping_lists")
public class ShoppingListJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @Column(name = "notes", length = 500)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ShoppingListStatus status;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShoppingListJpaEntity() {
    }

    public static ShoppingListJpaEntity fromDomain(ShoppingList list) {
        ShoppingListJpaEntity entity = new ShoppingListJpaEntity();
        entity.id = list.getId();
        entity.title = list.getTitle();
        entity.notes = list.getNotes();
        entity.status = list.getStatus();
        entity.completedAt = list.getCompletedAt();
        entity.createdAt = list.getCreatedAt();
        entity.updatedAt = list.getUpdatedAt();
        return entity;
    }

    public ShoppingList toDomain() {
        return ShoppingList.reconstitute(id, title, notes, status, completedAt, createdAt, updatedAt);
    }

    public UUID getId() {
        return id;
    }
}
