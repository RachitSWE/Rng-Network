// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.mapper;

import com.rednecksgaming.whitelist.perms.domain.PermissionTemplate;
import com.rednecksgaming.whitelist.perms.domain.RolePermissions;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateTargetRoleDto;
import com.rednecksgaming.whitelist.perms.dto.PermissionTemplateDto;
import com.rednecksgaming.whitelist.perms.service.PermsTextFormatter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Maps {@link PermissionTemplate} entities and eligible target {@link RolePermissions} rows into DTOs.
 */
@Component
public class PermissionTemplateMapper {

    private final PermsTextFormatter textFormatter;

    public PermissionTemplateMapper(PermsTextFormatter textFormatter) {
        this.textFormatter = textFormatter;
    }

    /**
     * Converts a {@link PermissionTemplate} entity into a {@link PermissionTemplateDto}.
     *
     * @param entity            persisted template entity
     * @param normalizedPerms   normalized permission tree
     * @param serverNamesBySlug lookup map of server slug to managed guild display name
     * @return mapped {@link PermissionTemplateDto} or {@code null} when input is null
     */
    public PermissionTemplateDto toDto(
            PermissionTemplate entity,
            Map<String, Object> normalizedPerms,
            Map<String, String> serverNamesBySlug
    ) {
        if (entity == null) {
            return null;
        }
        Map<String, Object> permissions = normalizedPerms != null
                ? normalizedPerms
                : (entity.getPermissions() != null ? entity.getPermissions() : Map.of());
        Map<String, String> labels = textFormatter.extractLabels(permissions, serverNamesBySlug);

        return new PermissionTemplateDto(
                entity.getTemplateId(),
                entity.getName(),
                entity.getFileName(),
                entity.getRankCode(),
                entity.getMinRankWeight() != null ? entity.getMinRankWeight() : 0,
                entity.getMaxRankWeight() != null ? entity.getMaxRankWeight() : 0,
                List.copyOf(entity.parseExcludedDesignationSet()),
                permissions,
                labels,
                entity.getVersion(),
                entity.getUpdatedBy(),
                entity.getUpdatedAt()
        );
    }

    /**
     * Converts a matched {@link RolePermissions} row into an {@link ApplyTemplateTargetRoleDto}.
     *
     * @param entity               matched role permissions entity
     * @param designationNamesById lookup map of designation ID to display name
     * @return mapped target role summary or {@code null} when input is null
     */
    public ApplyTemplateTargetRoleDto toTargetRoleDto(
            RolePermissions entity,
            Map<String, String> designationNamesById
    ) {
        if (entity == null) {
            return null;
        }
        String desId = entity.getDesignationId();
        String desName = (designationNamesById != null && desId != null)
                ? designationNamesById.getOrDefault(desId, desId)
                : (desId != null ? desId : "");
        int weight = entity.getRankWeight() != null ? entity.getRankWeight() : 0;

        return new ApplyTemplateTargetRoleDto(
                entity.getRoleId(),
                desId,
                desName,
                entity.getRoleName(),
                weight,
                textFormatter.toRankCode(weight)
        );
    }
}
