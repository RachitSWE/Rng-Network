// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.controller;

import com.rednecksgaming.identity.domain.User;
import com.rednecksgaming.identity.repository.UserRepository;
import com.rednecksgaming.security.AuthenticatedPermsUserHelper;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateRequest;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateResultDto;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateTargetRoleDto;
import com.rednecksgaming.whitelist.perms.dto.PermissionTemplateDto;
import com.rednecksgaming.whitelist.perms.dto.PermsApiResponse;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.service.PermissionTemplateService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST API controller for listing, editing, target-previewing, and bulk-applying permission templates.
 */
@Validated
@RestController
@RequestMapping("/api/v1/whitelist/perms/templates")
public class PermissionTemplateController {

    private final PermissionTemplateService templateService;
    private final UserRepository userRepository;

    public PermissionTemplateController(PermissionTemplateService templateService, UserRepository userRepository) {
        this.templateService = templateService;
        this.userRepository = userRepository;
    }

    /**
     * Lists all persisted permission templates ordered for explorer rendering.
     *
     * @return ordered list of {@link PermissionTemplateDto}
     */
    @GetMapping
    public ResponseEntity<PermsApiResponse<List<PermissionTemplateDto>>> getAllTemplates() {
        return ResponseEntity.ok(PermsApiResponse.ok(templateService.getAllTemplates()));
    }

    /**
     * Retrieves a single permission template by ID.
     *
     * @param templateId template identifier
     * @return {@link PermissionTemplateDto}
     */
    @GetMapping("/{templateId}")
    public ResponseEntity<PermsApiResponse<PermissionTemplateDto>> getTemplate(
            @PathVariable @NotBlank String templateId
    ) {
        return ResponseEntity.ok(PermsApiResponse.ok(templateService.getTemplate(templateId)));
    }

    /**
     * Updates a permission template's JSONB permissions with optimistic concurrency control.
     *
     * @param templateId     target template identifier
     * @param request        validated permissions payload and expected version
     * @param authentication active Spring Security authentication
     * @return updated {@link PermissionTemplateDto}
     */
    @PutMapping("/{templateId}")
    public ResponseEntity<PermsApiResponse<PermissionTemplateDto>> updateTemplate(
            @PathVariable @NotBlank String templateId,
            @Valid @RequestBody UpdatePermissionTemplateRequest request,
            Authentication authentication
    ) {
        User operator = AuthenticatedPermsUserHelper.resolveAuthenticatedUser(authentication, userRepository);
        PermissionTemplateDto updated = templateService.updateTemplate(templateId, request, operator.getEmail());
        return ResponseEntity.ok(PermsApiResponse.ok("Template permissions updated successfully", updated));
    }

    /**
     * Lists all explicit role permissions records eligible to receive the specified template.
     *
     * @param templateId template identifier
     * @return ordered list of {@link ApplyTemplateTargetRoleDto}
     */
    @GetMapping("/{templateId}/targets")
    public ResponseEntity<PermsApiResponse<List<ApplyTemplateTargetRoleDto>>> getApplyTargets(
            @PathVariable @NotBlank String templateId
    ) {
        return ResponseEntity.ok(PermsApiResponse.ok(templateService.getApplyTargets(templateId)));
    }

    /**
     * Bulk-overwrites confirmed target roles with the template's normalized permission tree.
     *
     * @param templateId     source template identifier
     * @param request        validated target role identifiers
     * @param authentication active Spring Security authentication
     * @return {@link ApplyTemplateResultDto}
     */
    @PostMapping("/{templateId}/apply")
    public ResponseEntity<PermsApiResponse<ApplyTemplateResultDto>> applyTemplate(
            @PathVariable @NotBlank String templateId,
            @Valid @RequestBody ApplyTemplateRequest request,
            Authentication authentication
    ) {
        User operator = AuthenticatedPermsUserHelper.resolveAuthenticatedUser(authentication, userRepository);
        ApplyTemplateResultDto result = templateService.applyTemplate(templateId, request, operator.getEmail());
        return ResponseEntity.ok(PermsApiResponse.ok("Template applied successfully", result));
    }
}
