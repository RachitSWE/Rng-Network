// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Reusable rank-scoped permission template stored in PostgreSQL and applied onto matching roles.
 */
@Entity
@Table(name = "permission_templates")
public class PermissionTemplate {

    @Id
    @Column(name = "template_id", length = 100, nullable = false)
    private String templateId;

    @Column(name = "name", length = 150, nullable = false)
    private String name;

    @Column(name = "file_name", length = 150, nullable = false)
    private String fileName;

    @Column(name = "rank_code", length = 20, nullable = false)
    private String rankCode;

    @Column(name = "min_rank_weight", nullable = false)
    private Integer minRankWeight;

    @Column(name = "max_rank_weight", nullable = false)
    private Integer maxRankWeight;

    @Column(name = "excluded_designations", length = 500, nullable = false)
    private String excludedDesignations = "";

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "permissions", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> permissions;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public PermissionTemplate() {
    }

    public PermissionTemplate(
            String templateId,
            String name,
            String fileName,
            String rankCode,
            Integer minRankWeight,
            Integer maxRankWeight,
            String excludedDesignations,
            Integer displayOrder,
            Map<String, Object> permissions,
            String updatedBy
    ) {
        this.templateId = templateId;
        this.name = name;
        this.fileName = fileName;
        this.rankCode = rankCode;
        this.minRankWeight = minRankWeight;
        this.maxRankWeight = maxRankWeight;
        this.excludedDesignations = excludedDesignations != null ? excludedDesignations : "";
        this.displayOrder = displayOrder != null ? displayOrder : 0;
        this.permissions = permissions;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    @PrePersist
    protected void onPrePersist() {
        if (this.excludedDesignations == null) {
            this.excludedDesignations = "";
        }
        if (this.displayOrder == null) {
            this.displayOrder = 0;
        }
        if (this.updatedAt == null) {
            this.updatedAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onPreUpdate() {
        this.updatedAt = Instant.now();
    }

    /**
     * Parses {@code excludedDesignations} into a clean ordered set of designation IDs.
     *
     * @return immutable set of excluded designation IDs
     */
    public Set<String> parseExcludedDesignationSet() {
        if (excludedDesignations == null || excludedDesignations.isBlank()) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        Arrays.stream(excludedDesignations.split(","))
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .forEach(result::add);
        return Collections.unmodifiableSet(result);
    }

    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getRankCode() {
        return rankCode;
    }

    public void setRankCode(String rankCode) {
        this.rankCode = rankCode;
    }

    public Integer getMinRankWeight() {
        return minRankWeight;
    }

    public void setMinRankWeight(Integer minRankWeight) {
        this.minRankWeight = minRankWeight;
    }

    public Integer getMaxRankWeight() {
        return maxRankWeight;
    }

    public void setMaxRankWeight(Integer maxRankWeight) {
        this.maxRankWeight = maxRankWeight;
    }

    public String getExcludedDesignations() {
        return excludedDesignations;
    }

    public void setExcludedDesignations(String excludedDesignations) {
        this.excludedDesignations = excludedDesignations != null ? excludedDesignations : "";
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }

    public Map<String, Object> getPermissions() {
        return permissions;
    }

    public void setPermissions(Map<String, Object> permissions) {
        this.permissions = permissions;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PermissionTemplate that)) return false;
        return Objects.equals(templateId, that.templateId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(templateId);
    }
}
