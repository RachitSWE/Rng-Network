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
import com.rednecksgaming.whitelist.perms.dto.PermissionTemplateDto;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.exception.RolePermissionsExceptionHandler;
import com.rednecksgaming.whitelist.perms.service.PermissionTemplateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
}
