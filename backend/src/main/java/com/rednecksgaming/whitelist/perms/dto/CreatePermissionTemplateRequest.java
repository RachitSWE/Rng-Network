// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Validated request payload for creating a new rank-scoped permission template.
 *
 * @param templateId           unique template identifier key
 * @param name                 human-readable template display name
 * @param fileName             case-preserving policy filename ending in {@code .json}
 * @param minRankWeight        inclusive minimum target rank weight
 * @param maxRankWeight        inclusive maximum target rank weight
 * @param excludedDesignations optional designation IDs excluded during bulk target resolution
 */
public record CreatePermissionTemplateRequest(
        @NotBlank(message = "Template ID is required")
        @Size(min = 2, max = 100, message = "Template ID must be between 2 and 100 characters")
        @Pattern(
                regexp = "^[a-z0-9][a-z0-9_-]*$",
                message = "Template ID must contain only lowercase letters, numbers, underscores, or hyphens"
        )
        String templateId,

        @NotBlank(message = "Template name is required")
        @Size(
                min = PermissionTemplateConstraints.NAME_MIN_LENGTH,
                max = PermissionTemplateConstraints.NAME_MAX_LENGTH,
                message = "Template name must be between 2 and 150 characters"
        )
        String name,

        @NotBlank(message = "File name is required")
        @Size(
                min = PermissionTemplateConstraints.FILE_NAME_MIN_LENGTH,
                max = PermissionTemplateConstraints.FILE_NAME_MAX_LENGTH,
                message = "File name must be between 6 and 150 characters"
        )
        @Pattern(
                regexp = PermissionTemplateConstraints.FILE_NAME_REGEX,
                message = "File name must end with .json and contain no invalid path characters"
        )
        String fileName,

        @NotNull(message = "Minimum rank weight is required")
        @Min(value = PermissionTemplateConstraints.MIN_RANK_WEIGHT, message = "Minimum rank weight must be >= 0")
        @Max(value = PermissionTemplateConstraints.MAX_RANK_WEIGHT, message = "Minimum rank weight must be <= 100")
        Integer minRankWeight,

        @NotNull(message = "Maximum rank weight is required")
        @Min(value = PermissionTemplateConstraints.MIN_RANK_WEIGHT, message = "Maximum rank weight must be >= 0")
        @Max(value = PermissionTemplateConstraints.MAX_RANK_WEIGHT, message = "Maximum rank weight must be <= 100")
        Integer maxRankWeight,

        List<String> excludedDesignations
) {
}
