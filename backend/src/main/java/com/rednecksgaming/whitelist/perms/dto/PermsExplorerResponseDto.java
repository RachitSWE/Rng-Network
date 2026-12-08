// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.dto;

import java.util.List;
import java.util.Map;

/**
 * Aggregated explorer payload delivering designation folders, managed servers, formatted display labels,
 * and active rank weights from the dynamic hierarchy.
 */
public record PermsExplorerResponseDto(
        List<PermsFolderDto> folders,
        List<PermsServerSummaryDto> servers,
        Map<String, String> labels,
        List<TemplateRankOptionDto> ranks
) {
    public PermsExplorerResponseDto(
            List<PermsFolderDto> folders,
            List<PermsServerSummaryDto> servers,
            Map<String, String> labels
    ) {
        this(folders, servers, labels, List.of());
    }
}
