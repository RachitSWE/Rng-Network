// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.dto;

/**
 * Compile-time Bean Validation constants shared across permission template creation and metadata update DTOs.
 */
public final class PermissionTemplateConstraints {

    public static final int NAME_MIN_LENGTH = 2;
    public static final int NAME_MAX_LENGTH = 150;
    public static final int FILE_NAME_MIN_LENGTH = 6;
    public static final int FILE_NAME_MAX_LENGTH = 150;
    public static final String FILE_NAME_REGEX = "^(?!.*\\.\\.)\\S[^/\\\\<>:\"|?*]*\\.json$";
    public static final int MIN_RANK_WEIGHT = 0;
    public static final int MAX_RANK_WEIGHT = 100;

    private PermissionTemplateConstraints() {
    }
}
