// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.dto;

/**
 * Lightweight rank tier option exposed alongside the permission explorer for template creation.
 *
 * @param weight numeric hierarchy rank weight
 * @param code   canonical display rank code (e.g. {@code R5})
 */
public record TemplateRankOptionDto(
        int weight,
        String code
) {
}
