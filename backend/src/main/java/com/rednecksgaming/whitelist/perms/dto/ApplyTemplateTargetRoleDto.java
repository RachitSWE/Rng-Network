// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.dto;

/**
 * Candidate role summary eligible to receive a permission template overwrite.
 */
public record ApplyTemplateTargetRoleDto(
        String roleId,
        String designationId,
        String designationName,
        String roleName,
        int rankWeight,
        String rankCode
) {
}
