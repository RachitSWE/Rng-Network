// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Request payload specifying the confirmed target role IDs to overwrite with a template.
 */
public record ApplyTemplateRequest(
        @NotEmpty(message = "At least one target role ID is required")
        List<@NotBlank(message = "Target role ID cannot be blank") String> targetRoleIds
) {
}
