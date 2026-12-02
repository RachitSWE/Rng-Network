// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.dto;

import java.util.List;

/**
 * Result summary returned after applying a permission template across confirmed roles.
 */
public record ApplyTemplateResultDto(
        String templateId,
        String templateName,
        int updatedCount,
        List<String> updatedRoleIds
) {
}
