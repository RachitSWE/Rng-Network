// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rednecksgaming.identity.domain.User;
import com.rednecksgaming.identity.repository.UserRepository;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateRequest;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateResultDto;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateTargetRoleDto;
import com.rednecksgaming.whitelist.perms.dto.CreatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.dto.PermissionTemplateDto;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateMetadataRequest;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.exception.DuplicatePermissionTemplateException;
import com.rednecksgaming.whitelist.perms.exception.RolePermissionsExceptionHandler;
import com.rednecksgaming.whitelist.perms.service.PermissionTemplateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PermissionTemplateControllerTest {

    @Mock
    private PermissionTemplateService templateService;

    @Mock
    private UserRepository userRepository;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private Authentication auth;
    private User operator;

    @BeforeEach
    void setUp() {
        PermissionTemplateController controller = new PermissionTemplateController(templateService, userRepository);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new RolePermissionsExceptionHandler())
                .build();

        operator = new User();
        operator.setId(42L);
        operator.setEmail("chief@rng.gg");
        operator.setRole("ROLE_CHIEF_HIGH_COMMAND");

        auth = new UsernamePasswordAuthenticationToken(
                42L,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_CHIEF_HIGH_COMMAND"))
        );
    }

    @Test
    @DisplayName("GET /templates lists all permission templates")
    void shouldListTemplates() throws Exception {
        PermissionTemplateDto dto = new PermissionTemplateDto(
                "tpl_minister", "Minister Profile", "minister_profile.json", "R5",
                5, 5, List.of("des_supreme", "des_chancellory"),
                Map.of("dashboard", Map.of("enabled", true)), Map.of("dashboard", "Dashboard"),
                0L, "SYSTEM_SEED", Instant.now()
        );
        when(templateService.getAllTemplates()).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/v1/whitelist/perms/templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].templateId").value("tpl_minister"))
                .andExpect(jsonPath("$.data[0].fileName").value("minister_profile.json"));
    }

    @Test
    @DisplayName("PUT /templates/{templateId} updates template and propagates 409 conflict envelope")
    void shouldUpdateTemplateAndHandleVersionConflict() throws Exception {
        when(userRepository.findById(42L)).thenReturn(Optional.of(operator));
        PermissionTemplateDto updated = new PermissionTemplateDto(
                "tpl_staff", "Staff Profile", "staff_profile.json", "R0-R3",
                0, 3, List.of(), Map.of("dashboard", Map.of("enabled", true)), Map.of(),
                1L, "chief@rng.gg", Instant.now()
        );
        when(templateService.updateTemplate(eq("tpl_staff"), any(UpdatePermissionTemplateRequest.class), eq("chief@rng.gg")))
                .thenReturn(updated)
                .thenThrow(new OptimisticLockingFailureException("stale version"));

        String payload = objectMapper.writeValueAsString(
                new UpdatePermissionTemplateRequest(Map.of("dashboard", Map.of("enabled", true)), 0L)
        );

        mockMvc.perform(put("/api/v1/whitelist/perms/templates/tpl_staff")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.version").value(1));

        mockMvc.perform(put("/api/v1/whitelist/perms/templates/tpl_staff")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value(1001));
    }

    @Test
    @DisplayName("GET /templates/{templateId}/targets and POST /templates/{templateId}/apply execute cleanly")
    void shouldListTargetsAndApplyTemplate() throws Exception {
        when(userRepository.findById(42L)).thenReturn(Optional.of(operator));
        when(templateService.getApplyTargets("tpl_minister")).thenReturn(List.of(
                new ApplyTemplateTargetRoleDto("des_tech:Minister", "des_tech", "Ministry of Tech", "Minister", 5, "R5")
        ));
        when(templateService.applyTemplate(eq("tpl_minister"), any(ApplyTemplateRequest.class), eq("chief@rng.gg")))
                .thenReturn(new ApplyTemplateResultDto("tpl_minister", "Minister Profile", 1, List.of("des_tech:Minister")));

        mockMvc.perform(get("/api/v1/whitelist/perms/templates/tpl_minister/targets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].roleId").value("des_tech:Minister"));

        String applyBody = objectMapper.writeValueAsString(new ApplyTemplateRequest(List.of("des_tech:Minister")));
        mockMvc.perform(post("/api/v1/whitelist/perms/templates/tpl_minister/apply")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(applyBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.updatedCount").value(1));
    }

    @Test
    @DisplayName("GET /templates/{templateId} returns 404 code 1002 when absent")
    void shouldReturnNotFoundForMissingTemplate() throws Exception {
        when(templateService.getTemplate("tpl_missing"))
                .thenThrow(new NoSuchElementException("Permission template not found: tpl_missing"));

        mockMvc.perform(get("/api/v1/whitelist/perms/templates/tpl_missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value(1002));
    }

    @Test
    @DisplayName("POST /templates creates template with 201 Created and maps duplicates/validation cleanly")
    void shouldCreateTemplateAndHandleValidationAndConflicts() throws Exception {
        when(userRepository.findById(42L)).thenReturn(Optional.of(operator));
        PermissionTemplateDto created = new PermissionTemplateDto(
                "tpl_treasurer", "Treasurer Profile", "Treasurer Profile.json", "R2-R3",
                2, 3, List.of("des_supreme"),
                Map.of("dashboard", Map.of("enabled", false)), Map.of("dashboard", "Dashboard"),
                0L, "chief@rng.gg", Instant.now()
        );
        when(templateService.createTemplate(any(CreatePermissionTemplateRequest.class), eq("chief@rng.gg")))
                .thenReturn(created)
                .thenThrow(new DuplicatePermissionTemplateException("Template ID already exists: tpl_treasurer"))
                .thenThrow(new DataIntegrityViolationException("unique violation"));

        String validBody = objectMapper.writeValueAsString(new CreatePermissionTemplateRequest(
                "tpl_treasurer", "Treasurer Profile", "Treasurer Profile.json", 2, 3, List.of("des_supreme")
        ));

        mockMvc.perform(post("/api/v1/whitelist/perms/templates")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.templateId").value("tpl_treasurer"))
                .andExpect(jsonPath("$.data.fileName").value("Treasurer Profile.json"))
                .andExpect(jsonPath("$.data.permissions.dashboard.enabled").value(false));

        mockMvc.perform(post("/api/v1/whitelist/perms/templates")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value(1001));

        mockMvc.perform(post("/api/v1/whitelist/perms/templates")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value(1001));

        String badFileBody = objectMapper.writeValueAsString(new CreatePermissionTemplateRequest(
                "tpl_bad_file", "Bad File", "templateName", 1, 2, List.of()
        ));
        mockMvc.perform(post("/api/v1/whitelist/perms/templates")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badFileBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value(1004));
    }

    @Test
    @DisplayName("PATCH /templates/{templateId} updates metadata cleanly and maps 409/404/400 errors")
    void shouldPatchTemplateMetadataAndMapErrors() throws Exception {
        when(userRepository.findById(42L)).thenReturn(Optional.of(operator));
        PermissionTemplateDto updated = new PermissionTemplateDto(
                "tpl_treasurer", "Senior Treasurer", "SeniorTreasurer.json", "R2-R4",
                2, 4, List.of("des_supreme"),
                Map.of("dashboard", Map.of("enabled", true)), Map.of("dashboard", "Dashboard"),
                1L, "chief@rng.gg", Instant.now()
        );
        when(templateService.updateTemplateMetadata(
                eq("tpl_treasurer"),
                any(UpdatePermissionTemplateMetadataRequest.class),
                eq("chief@rng.gg")
        ))
                .thenReturn(updated)
                .thenThrow(new OptimisticLockingFailureException("stale version"))
                .thenThrow(new NoSuchElementException("Permission template not found: tpl_treasurer"));

        String validBody = objectMapper.writeValueAsString(new UpdatePermissionTemplateMetadataRequest(
                "Senior Treasurer", "SeniorTreasurer.json", 2, 4, List.of("des_supreme"), 0L
        ));

        mockMvc.perform(patch("/api/v1/whitelist/perms/templates/tpl_treasurer")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Senior Treasurer"))
                .andExpect(jsonPath("$.data.fileName").value("SeniorTreasurer.json"))
                .andExpect(jsonPath("$.data.version").value(1));

        mockMvc.perform(patch("/api/v1/whitelist/perms/templates/tpl_treasurer")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(1001));

        mockMvc.perform(patch("/api/v1/whitelist/perms/templates/tpl_treasurer")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(1002));

        String badFileBody = objectMapper.writeValueAsString(new UpdatePermissionTemplateMetadataRequest(
                "Senior Treasurer", "noExtension", 2, 4, List.of(), 1L
        ));
        mockMvc.perform(patch("/api/v1/whitelist/perms/templates/tpl_treasurer")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badFileBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(1004));
    }

    @Test
    @DisplayName("DELETE /templates/{templateId}?version= enforces optimistic locking and deletes template")
    void shouldDeleteTemplateWithOptimisticLocking() throws Exception {
        when(userRepository.findById(42L)).thenReturn(Optional.of(operator));
        doNothing().when(templateService).deleteTemplate("tpl_treasurer", 1L);
        doThrow(new OptimisticLockingFailureException("stale version"))
                .when(templateService).deleteTemplate("tpl_treasurer", 0L);
        doThrow(new NoSuchElementException("Permission template not found: tpl_missing"))
                .when(templateService).deleteTemplate("tpl_missing", 0L);

        mockMvc.perform(delete("/api/v1/whitelist/perms/templates/tpl_treasurer")
                        .principal(auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(1004));

        mockMvc.perform(delete("/api/v1/whitelist/perms/templates/tpl_treasurer")
                        .param("version", "0")
                        .principal(auth))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(1001));

        mockMvc.perform(delete("/api/v1/whitelist/perms/templates/tpl_missing")
                        .param("version", "0")
                        .principal(auth))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value(1002));

        mockMvc.perform(delete("/api/v1/whitelist/perms/templates/tpl_treasurer")
                        .param("version", "1")
                        .principal(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
