package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMapping;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pluggy_category_mappings")
public class PluggyCategoryMappingJpaEntity {

    @Id
    @Column(name = "pluggy_category_id", nullable = false, length = 32)
    private String pluggyCategoryId;

    @Column(name = "lumo_category_id", nullable = false)
    private UUID lumoCategoryId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PluggyCategoryMappingJpaEntity() {
    }

    public static PluggyCategoryMappingJpaEntity fromDomain(PluggyCategoryMapping domain) {
        PluggyCategoryMappingJpaEntity e = new PluggyCategoryMappingJpaEntity();
        e.pluggyCategoryId = domain.pluggyCategoryId();
        e.lumoCategoryId = domain.lumoCategoryId();
        e.updatedAt = domain.updatedAt();
        return e;
    }

    public PluggyCategoryMapping toDomain() {
        return new PluggyCategoryMapping(pluggyCategoryId, lumoCategoryId, updatedAt);
    }
}
