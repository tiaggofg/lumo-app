package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "pluggy_categories")
public class PluggyCategoryJpaEntity {

    @Id
    @Column(name = "id", nullable = false, length = 32)
    private String id;

    @Column(name = "description", nullable = false, length = 120)
    private String description;

    @Column(name = "description_translated", nullable = false, length = 120)
    private String descriptionTranslated;

    @Column(name = "parent_id", length = 32)
    private String parentId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PluggyCategoryJpaEntity() {
    }

    public static PluggyCategoryJpaEntity fromDomain(PluggyCategory domain) {
        PluggyCategoryJpaEntity e = new PluggyCategoryJpaEntity();
        e.id = domain.id();
        e.description = domain.description();
        e.descriptionTranslated = domain.descriptionTranslated();
        e.parentId = domain.parentId();
        e.updatedAt = domain.updatedAt();
        return e;
    }

    public PluggyCategory toDomain() {
        return new PluggyCategory(id, description, descriptionTranslated, parentId, updatedAt);
    }
}
