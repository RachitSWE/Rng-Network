// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Full DTO representing a persisted reusable permission template with normalized schema and display labels.
 */
public record PermissionTemplateDto(
        String templateId,
        String name,
        String fileName,
        String rankCode,
        int minRankWeight,
        int maxRankWeight,
        List<String> excludedDesignations,
        Map<String, Object> permissions,
        Map<String, String> labels,
        Long version,
        String updatedBy,
        Instant updatedAt
) {
}
