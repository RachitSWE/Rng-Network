// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rednecksgaming.common.security.TokenService;
import com.rednecksgaming.identity.domain.AuthProvider;
import com.rednecksgaming.identity.domain.User;
import com.rednecksgaming.identity.repository.UserRepository;
import com.rednecksgaming.whitelist.perms.domain.RolePermissions;
import com.rednecksgaming.whitelist.perms.dto.CreatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateMetadataRequest;
import com.rednecksgaming.whitelist.perms.dto.UpdateRolePermissionsRequest;
import com.rednecksgaming.whitelist.perms.repository.PermissionTemplateRepository;
import com.rednecksgaming.whitelist.perms.repository.RolePermissionsRepository;
import com.rednecksgaming.server.client.DiscordServerClient;
import com.rednecksgaming.server.domain.Server;
import com.rednecksgaming.server.dto.discord.DiscordGuildDto;
import com.rednecksgaming.server.repository.ServerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GranularPermissionsEnforcementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RolePermissionsRepository rolePermissionsRepository;

    @Autowired
    private PermissionTemplateRepository permissionTemplateRepository;

    @Autowired
    private ServerRepository serverRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private CacheManager cacheManager;

    @MockitoBean
    private DiscordServerClient discordClient;

    private User r9User;
    private User multiRoleStaff;
    private String r9Token;
    private String multiRoleToken;

    @BeforeEach
    void setUp() {
        evictAllPermsCaches();

        serverRepository.saveAndFlush(Server.builder().id("srv-1").slug("server-1").name("Server 1").build());
        serverRepository.saveAndFlush(Server.builder().id("srv-2").slug("server-2").name("Server 2").build());

        when(discordClient.getBotGuilds()).thenReturn(List.of(
                DiscordGuildDto.builder().id("srv-1").name("Server 1").approximateMemberCount(100).approximatePresenceCount(20).build(),
                DiscordGuildDto.builder().id("srv-2").name("Server 2").approximateMemberCount(50).approximatePresenceCount(10).build()
        ));

        r9User = userRepository.saveAndFlush(User.builder()
                .email("r9.chief@rng.gg")
                .fullName("Chief")
                .provider(AuthProvider.EMAIL)
                .role("ROLE_CHIEF_HIGH_COMMAND")
                .designations("Supreme")
                .roles("des_supreme:Chief High Command")
                .status("ACTIVE")
                .build());

        multiRoleStaff = userRepository.saveAndFlush(User.builder()
                .email("staff.multi@rng.gg")
                .fullName("Multi Role Staff")
                .provider(AuthProvider.EMAIL)
                .role("ROLE_USER")
                .designations("Ministry of Tech, Ministry of Finances")
                .roles("des_tech:Junior Dev, des_finances:Regional treasurer")
                .status("ACTIVE")
                .build());

        r9Token = tokenService.generateAccessToken(r9User.getId(), r9User.getEmail(), r9User.getRole());
        multiRoleToken = tokenService.generateAccessToken(multiRoleStaff.getId(), multiRoleStaff.getEmail(), multiRoleStaff.getRole());
    }

    @Test
    @DisplayName("Toggling Server 1 OFF hides it from /api/v1/servers and returns 403 on /api/v1/servers/server-1")
    void shouldFilterDisabledServerAndBlockDirectApiAccess() throws Exception {
        RolePermissions juniorDev = rolePermissionsRepository.findById("des_tech:Junior Dev").orElseThrow();
        Map<String, Object> perms = new LinkedHashMap<>(juniorDev.getPermissions());
        perms.put("dashboard", Map.of("enabled", true));
        perms.put("dashboard.servers", Map.of(
                "enabled", true,
                "dashboard.servers.[serverId]", Map.of(
                        "server-1", Map.of("enabled", false),
                        "server-2", Map.of("enabled", true)
                )
        ));
        juniorDev.setPermissions(perms);
        rolePermissionsRepository.saveAndFlush(juniorDev);
        evictAllPermsCaches();

        mockMvc.perform(get("/api/v1/servers").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].slug", hasItem("server-2")))
                .andExpect(jsonPath("$.data[*].slug", not(hasItem("server-1"))));

        mockMvc.perform(get("/api/v1/servers/server-1").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));
    }

    @Test
    @DisplayName("Multi-role additive union combines permissions across roles and allows granted R9-R0 edits")
    void shouldComputeAdditiveUnionAndAllowGrantedUnrestrictedRoleEdit() throws Exception {
        RolePermissions roleA = rolePermissionsRepository.findById("des_tech:Junior Dev").orElseThrow();
        Map<String, Object> permsA = new LinkedHashMap<>(roleA.getPermissions());
        permsA.put("dashboard", Map.of("enabled", true));
        permsA.put("dashboard.whitelist", Map.of(
                "enabled", true,
                "staff", Map.of("enabled", true, "fullAccess", false),
                "roles", Map.of("enabled", false),
                "perms", Map.of("enabled", false)
        ));
        roleA.setPermissions(permsA);
        rolePermissionsRepository.saveAndFlush(roleA);

        RolePermissions roleB = rolePermissionsRepository.findById("des_finances:Regional treasurer").orElseThrow();
        Map<String, Object> permsB = new LinkedHashMap<>(roleB.getPermissions());
        permsB.put("dashboard", Map.of("enabled", true));
        permsB.put("dashboard.whitelist", Map.of(
                "enabled", true,
                "staff", Map.of("enabled", false, "fullAccess", false),
                "roles", Map.of("enabled", false),
                "perms", Map.of("enabled", true)
        ));
        roleB.setPermissions(permsB);
        rolePermissionsRepository.saveAndFlush(roleB);
        evictAllPermsCaches();

        mockMvc.perform(get("/api/v1/whitelist/staff").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/whitelist/perms/explorer").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/whitelist/roles/matrix").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));

        RolePermissions r9Role = rolePermissionsRepository.findById("des_supreme:Chief High Command").orElseThrow();
        UpdateRolePermissionsRequest updateReq = new UpdateRolePermissionsRequest(r9Role.getPermissions(), r9Role.getVersion());

        mockMvc.perform(put("/api/v1/whitelist/perms/des_supreme:Chief High Command")
                        .header("Authorization", "Bearer " + multiRoleToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("Sub-tab isolation: roles=true & staff=false blocks /api/v1/whitelist/staff (403) while allowing hierarchy matrix (200)")
    void shouldIsolateWhitelistStaffFromRolesSubTab() throws Exception {
        RolePermissions roleA = rolePermissionsRepository.findById("des_tech:Junior Dev").orElseThrow();
        Map<String, Object> permsA = new LinkedHashMap<>(roleA.getPermissions());
        permsA.put("dashboard", Map.of("enabled", true));
        permsA.put("dashboard.whitelist", Map.of(
                "enabled", true,
                "staff", Map.of("enabled", false, "fullAccess", false),
                "roles", Map.of("enabled", true),
                "perms", Map.of("enabled", false)
        ));
        roleA.setPermissions(permsA);
        rolePermissionsRepository.saveAndFlush(roleA);
        evictAllPermsCaches();

        mockMvc.perform(get("/api/v1/whitelist/staff").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));

        mockMvc.perform(get("/api/v1/whitelist/staff/hierarchy").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));

        mockMvc.perform(get("/api/v1/whitelist/roles/matrix").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isOk());

        permsA.put("dashboard.whitelist", Map.of(
                "enabled", true,
                "staff", Map.of("enabled", true, "fullAccess", false),
                "roles", Map.of("enabled", false),
                "perms", Map.of("enabled", false)
        ));
        roleA.setPermissions(permsA);
        rolePermissionsRepository.saveAndFlush(roleA);
        evictAllPermsCaches();

        mockMvc.perform(get("/api/v1/whitelist/staff/hierarchy").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/whitelist/staff/hierarchy/weights").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/whitelist/roles/matrix").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));

        mockMvc.perform(get("/api/v1/whitelist/perms/explorer").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));
    }

    @Test
    @DisplayName("R9 preview mode enforces previewed role gates while keeping safety allowlist open, and rejects non-R9/R8 preview")
    void shouldEnforcePreviewModeAndSafetyAllowlist() throws Exception {
        mockMvc.perform(get("/api/v1/whitelist/perms/me")
                        .header("Authorization", "Bearer " + r9Token)
                        .header("X-Preview-Role-Id", "des_tech:Junior Dev"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isPreviewMode").value(true));

        mockMvc.perform(get("/api/v1/whitelist/perms/preview-options")
                        .header("Authorization", "Bearer " + r9Token)
                        .header("X-Preview-Role-Id", "des_tech:Junior Dev"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + r9Token)
                        .header("X-Preview-Role-Id", "des_tech:Junior Dev"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/whitelist/staff")
                        .header("Authorization", "Bearer " + r9Token)
                        .header("X-Preview-Role-Id", "des_tech:Junior Dev"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));

        mockMvc.perform(get("/api/v1/whitelist/perms/me")
                        .header("Authorization", "Bearer " + multiRoleToken)
                        .header("X-Preview-Role-Id", "des_supreme:Chief High Command"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));
    }

    @Test
    @DisplayName("Whitelist fullAccess=true elevates R4 operator to global whitelist visibility")
    void shouldElevateWhitelistVisibilityWhenFullAccessEnabled() throws Exception {
        RolePermissions roleA = rolePermissionsRepository.findById("des_tech:Junior Dev").orElseThrow();
        Map<String, Object> permsA = new LinkedHashMap<>(roleA.getPermissions());
        permsA.put("dashboard", Map.of("enabled", true));
        permsA.put("dashboard.whitelist", Map.of(
                "enabled", true,
                "staff", Map.of("enabled", true, "fullAccess", true),
                "roles", Map.of("enabled", false),
                "perms", Map.of("enabled", false)
        ));
        roleA.setPermissions(permsA);
        rolePermissionsRepository.saveAndFlush(roleA);
        evictAllPermsCaches();

        mockMvc.perform(get("/api/v1/whitelist/staff").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].email", hasItem("r9.chief@rng.gg")));
    }

    @Test
    @DisplayName("CVE-2026-29-11-001: Blocks multi-role privilege escalation from dormant children and sanitizes PUT payloads")
    void shouldPreventMultiRoleDormantChildLeakageAndSanitizePutPayload() throws Exception {
        RolePermissions roleA = rolePermissionsRepository.findById("des_tech:Junior Dev").orElseThrow();
        Map<String, Object> permsA = new LinkedHashMap<>(roleA.getPermissions());
        permsA.put("dashboard", Map.of("enabled", true));
        permsA.put("dashboard.whitelist", Map.of(
                "enabled", true,
                "staff", Map.of("enabled", true, "fullAccess", false),
                "roles", Map.of("enabled", false),
                "perms", Map.of("enabled", false)
        ));
        permsA.put("dashboard.servers", Map.of(
                "enabled", true,
                "dashboard.servers.[serverId]", Map.of(
                        "server-1", Map.of(
                                "enabled", true,
                                "settings", Map.of("enabled", false)
                        ),
                        "server-2", Map.of("enabled", false)
                )
        ));
        roleA.setPermissions(permsA);
        rolePermissionsRepository.saveAndFlush(roleA);

        RolePermissions roleB = rolePermissionsRepository.findById("des_finances:Regional treasurer").orElseThrow();
        Map<String, Object> permsB = new LinkedHashMap<>(roleB.getPermissions());
        permsB.put("dashboard", Map.of("enabled", false));
        permsB.put("dashboard.whitelist", Map.of(
                "enabled", true,
                "staff", Map.of("enabled", true, "fullAccess", true),
                "roles", Map.of("enabled", true),
                "perms", Map.of("enabled", true)
        ));
        permsB.put("dashboard.servers", Map.of(
                "enabled", false,
                "dashboard.servers.[serverId]", Map.of(
                        "server-1", Map.of(
                                "enabled", false,
                                "settings", Map.of("enabled", true)
                        ),
                        "server-2", Map.of("enabled", true)
                )
        ));
        roleB.setPermissions(permsB);
        rolePermissionsRepository.saveAndFlush(roleB);
        evictAllPermsCaches();

        mockMvc.perform(get("/api/v1/whitelist/roles/matrix").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));
        mockMvc.perform(get("/api/v1/whitelist/perms/explorer").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));
        mockMvc.perform(get("/api/v1/whitelist/staff").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].email", not(hasItem("r9.chief@rng.gg"))));
        mockMvc.perform(get("/api/v1/servers/server-2").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));
        mockMvc.perform(get("/api/v1/servers/server-1/settings").header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));

        Map<String, Object> dirtyPut = new LinkedHashMap<>();
        dirtyPut.put("dashboard", Map.of("enabled", true));
        dirtyPut.put("dashboard.whitelist", Map.of(
                "enabled", false,
                "staff", Map.of("enabled", true, "fullAccess", true),
                "roles", Map.of("enabled", true),
                "perms", Map.of("enabled", true)
        ));
        UpdateRolePermissionsRequest putReq = new UpdateRolePermissionsRequest(dirtyPut, roleB.getVersion());

        mockMvc.perform(put("/api/v1/whitelist/perms/des_finances:Regional treasurer")
                        .header("Authorization", "Bearer " + r9Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(putReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.permissions['dashboard.whitelist'].enabled").value(false))
                .andExpect(jsonPath("$.data.permissions['dashboard.whitelist'].staff.enabled").value(false))
                .andExpect(jsonPath("$.data.permissions['dashboard.whitelist'].staff.fullAccess").value(false))
                .andExpect(jsonPath("$.data.permissions['dashboard.whitelist'].roles.enabled").value(false))
                .andExpect(jsonPath("$.data.permissions['dashboard.whitelist'].perms.enabled").value(false));
    }

    @Test
    @DisplayName("POST /templates enforces dashboard.whitelist.perms only (independent of roles) and persists all-off schema")
    void shouldEnforcePermsPermissionAndPersistNewTemplate() throws Exception {
        CreatePermissionTemplateRequest createReq = new CreatePermissionTemplateRequest(
                "tpl_custom_audit",
                "Custom Audit Profile",
                "Custom Audit Profile.json",
                2,
                5,
                List.of("des_supreme")
        );
        String body = objectMapper.writeValueAsString(createReq);

        // multiRoleStaff starts without dashboard.whitelist.perms -> 403 (1003)
        mockMvc.perform(post("/api/v1/whitelist/perms/templates")
                        .header("Authorization", "Bearer " + multiRoleToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));

        // Grant only dashboard.whitelist.perms (roles = false) to verify decoupling
        RolePermissions juniorDev = rolePermissionsRepository.findById("des_tech:Junior Dev").orElseThrow();
        Map<String, Object> perms = new LinkedHashMap<>(juniorDev.getPermissions());
        perms.put("dashboard", Map.of("enabled", true));
        perms.put("dashboard.whitelist", Map.of(
                "enabled", true,
                "staff", Map.of("enabled", false, "fullAccess", false),
                "roles", Map.of("enabled", false),
                "perms", Map.of("enabled", true)
        ));
        juniorDev.setPermissions(perms);
        rolePermissionsRepository.saveAndFlush(juniorDev);
        evictAllPermsCaches();

        mockMvc.perform(post("/api/v1/whitelist/perms/templates")
                        .header("Authorization", "Bearer " + multiRoleToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.templateId").value("tpl_custom_audit"))
                .andExpect(jsonPath("$.data.rankCode").value("R2-R5"))
                .andExpect(jsonPath("$.data.permissions.dashboard.enabled").value(false));

        var persisted = permissionTemplateRepository.findById("tpl_custom_audit").orElseThrow();
        org.assertj.core.api.Assertions.assertThat(persisted.getFileName()).isEqualTo("Custom Audit Profile.json");
        org.assertj.core.api.Assertions.assertThat(persisted.getPermissions().get("dashboard"))
                .isEqualTo(Map.of("enabled", false));
    }

    @Test
    @DisplayName("PATCH /templates/{id} and DELETE /templates/{id}?version= enforce perms and optimistic @Version end-to-end")
    void shouldPatchMetadataAndDeleteTemplateWithOptimisticLocking() throws Exception {
        UpdatePermissionTemplateMetadataRequest patchReq = new UpdatePermissionTemplateMetadataRequest(
                "Updated Staff Profile",
                "UpdatedStaff.json",
                1,
                4,
                List.of("des_supreme"),
                0L
        );
        String patchBody = objectMapper.writeValueAsString(patchReq);

        mockMvc.perform(patch("/api/v1/whitelist/perms/templates/tpl_staff")
                        .header("Authorization", "Bearer " + multiRoleToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));

        mockMvc.perform(delete("/api/v1/whitelist/perms/templates/tpl_staff")
                        .param("version", "0")
                        .header("Authorization", "Bearer " + multiRoleToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value(1003));

        mockMvc.perform(patch("/api/v1/whitelist/perms/templates/tpl_staff")
                        .header("Authorization", "Bearer " + r9Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Updated Staff Profile"))
                .andExpect(jsonPath("$.data.fileName").value("UpdatedStaff.json"))
                .andExpect(jsonPath("$.data.rankCode").value("R1-R4"))
                .andExpect(jsonPath("$.data.version").value(1));

        // Missing version query param returns 400
        mockMvc.perform(delete("/api/v1/whitelist/perms/templates/tpl_staff")
                        .header("Authorization", "Bearer " + r9Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value(1004));

        // Stale version returns 409 Conflict and preserves template row
        mockMvc.perform(delete("/api/v1/whitelist/perms/templates/tpl_staff")
                        .param("version", "0")
                        .header("Authorization", "Bearer " + r9Token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value(1001));
        org.assertj.core.api.Assertions.assertThat(permissionTemplateRepository.findById("tpl_staff")).isPresent();

        // Matching version deletes cleanly from persistence
        mockMvc.perform(delete("/api/v1/whitelist/perms/templates/tpl_staff")
                        .param("version", "1")
                        .header("Authorization", "Bearer " + r9Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        org.assertj.core.api.Assertions.assertThat(permissionTemplateRepository.findById("tpl_staff")).isEmpty();
    }

    private void evictAllPermsCaches() {
        Cache permsCache = cacheManager.getCache("personnel:role_perms");
        if (permsCache != null) {
            permsCache.clear();
        }
        Cache guildsCache = cacheManager.getCache("guilds:summary");
        if (guildsCache != null) {
            guildsCache.clear();
        }
    }
}
