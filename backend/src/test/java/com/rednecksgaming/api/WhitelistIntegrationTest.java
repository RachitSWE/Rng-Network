// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rednecksgaming.common.security.SecurityConstants;
import com.rednecksgaming.common.security.TokenService;
import com.rednecksgaming.identity.domain.AuthProvider;
import com.rednecksgaming.identity.domain.User;
import com.rednecksgaming.whitelist.staff.dto.UpdateWhitelistedUserRequest;
import com.rednecksgaming.whitelist.staff.dto.WhitelistUserRequest;
import com.rednecksgaming.identity.repository.UserRepository;
import com.rednecksgaming.whitelist.perms.domain.RolePermissions;
import com.rednecksgaming.whitelist.perms.repository.RolePermissionsRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WhitelistIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private RolePermissionsRepository rolePermissionsRepository;

    @Autowired
    private com.rednecksgaming.whitelist.roles.repository.MatrixDesignationRepository matrixDesignationRepository;

    @Autowired
    private com.rednecksgaming.whitelist.roles.repository.DesignationRoleRepository designationRoleRepository;

    @Autowired
    private org.springframework.cache.CacheManager cacheManager;

    private User chiefHighCommand;
    private User regularHighCommand;
    private User ministerTech;
    private User regularDev;
    private User internalAgent;

    private String chiefHighCommandToken;
    private String regularHighCommandToken;
    private String ministerTechToken;
    private String regularDevToken;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();

        rolePermissionsRepository.findById("des_tech:Minister").ifPresent(ministerPerms -> {
            Map<String, Object> perms = new LinkedHashMap<>(ministerPerms.getPermissions());
            perms.put("dashboard", Map.of("enabled", true));
            perms.put("dashboard.whitelist", Map.of(
                    "enabled", true,
                    "staff", Map.of("enabled", true, "fullAccess", false),
                    "roles", Map.of("enabled", false),
                    "perms", Map.of("enabled", false)
            ));
            ministerPerms.setPermissions(perms);
            rolePermissionsRepository.saveAndFlush(ministerPerms);
            var cache = cacheManager.getCache("personnel:role_perms");
            if (cache != null) {
                cache.evict("des_tech:Minister");
            }
        });

        chiefHighCommand = userRepository.save(User.builder()
                .email("arzenic@rednecksgaming.com")
                .fullName("Arzenic")
                .provider(AuthProvider.EMAIL)
                .role("ROLE_HIGH_COMMAND")
                .designations("Supreme")
                .roles("High Command, Chief High Command")
                .status("ACTIVE")
                .build());

        regularHighCommand = userRepository.save(User.builder()
                .email("peer.hc@rng.com")
                .fullName("Peer HC")
                .provider(AuthProvider.EMAIL)
                .role("ROLE_HIGH_COMMAND")
                .designations("Supreme")
                .roles("High Command")
                .status("ACTIVE")
                .build());

        ministerTech = userRepository.save(User.builder()
                .email("minister.tech@rng.com")
                .fullName("Tech Minister")
                .provider(AuthProvider.EMAIL)
                .role("ROLE_MINISTER")
                .designations("Ministry of Tech")
                .roles("Minister")
                .status("ACTIVE")
                .build());

        regularDev = userRepository.save(User.builder()
                .email("dev@rng.com")
                .fullName("Junior Dev")
                .provider(AuthProvider.EMAIL)
                .role("ROLE_USER")
                .designations("Ministry of Tech")
                .roles("Junior Dev")
                .status("ACTIVE")
                .build());

        internalAgent = userRepository.save(User.builder()
                .email("agent@rng.com")
                .fullName("Agent 007")
                .provider(AuthProvider.EMAIL)
                .role("ROLE_USER")
                .designations("Ministry of Growth, GFX and External Relations")
                .roles("Agent")
                .status("ACTIVE")
                .build());

        chiefHighCommandToken = tokenService.generateAccessToken(chiefHighCommand.getId(), chiefHighCommand.getEmail(), chiefHighCommand.getRole());
        regularHighCommandToken = tokenService.generateAccessToken(regularHighCommand.getId(), regularHighCommand.getEmail(), regularHighCommand.getRole());
        ministerTechToken = tokenService.generateAccessToken(ministerTech.getId(), ministerTech.getEmail(), ministerTech.getRole());
        regularDevToken = tokenService.generateAccessToken(regularDev.getId(), regularDev.getEmail(), regularDev.getRole());
    }

    @AfterEach
    void tearDown() {
        rolePermissionsRepository.findById("des_tech:Minister").ifPresent(ministerPerms -> {
            Map<String, Object> perms = new LinkedHashMap<>(ministerPerms.getPermissions());
            perms.put("dashboard", Map.of("enabled", false));
            perms.put("dashboard.whitelist", Map.of(
                    "enabled", false,
                    "staff", Map.of("enabled", false, "fullAccess", false),
                    "roles", Map.of("enabled", false),
                    "perms", Map.of("enabled", false)
            ));
            ministerPerms.setPermissions(perms);
            rolePermissionsRepository.saveAndFlush(ministerPerms);
            var cache = cacheManager.getCache("personnel:role_perms");
            if (cache != null) {
                cache.evict("des_tech:Minister");
            }
        });
    }

    @Test
    @DisplayName("GET /api/v1/whitelist/staff - High Command views all whitelisted users")
    void testHighCommandViewsAllWhitelistedUsers() throws Exception {
        mockMvc.perform(get("/api/v1/whitelist/staff")
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + chiefHighCommandToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(5)))
                .andExpect(jsonPath("$.data[*].email", hasItems(
                        "arzenic@rednecksgaming.com",
                        "peer.hc@rng.com",
                        "minister.tech@rng.com",
                        "dev@rng.com",
                        "agent@rng.com"
                )));
    }

    @Test
    @DisplayName("GET /api/v1/whitelist/staff - Minister views only users in their Ministry")
    void testMinisterViewsOnlyOwnMinistry() throws Exception {
        mockMvc.perform(get("/api/v1/whitelist/staff")
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + ministerTechToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[*].email", containsInAnyOrder("dev@rng.com")));
    }

    @Test
    @DisplayName("GET /api/v1/whitelist/staff - Regular user is forbidden")
    void testRegularUserForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/whitelist/staff")
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + regularDevToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/v1/whitelist/staff - High Command creates multi-designation user")
    void testHighCommandCreatesUser() throws Exception {
        WhitelistUserRequest request = WhitelistUserRequest.builder()
                .email("chancellor@rng.com")
                .userName("Chancellor of Rivals")
                .provider(AuthProvider.EMAIL)
                .designations(List.of("Chancellory", "Ministry of Tech"))
                .roles(List.of("Chancellor of Rivals", "Senior Dev"))
                .build();

        mockMvc.perform(post("/api/v1/whitelist/staff")
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + chiefHighCommandToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.email", is("chancellor@rng.com")))
                .andExpect(jsonPath("$.data.designations", hasItems("Chancellory", "Ministry of Tech")))
                .andExpect(jsonPath("$.data.roles", hasItems("Chancellor of Rivals", "Senior Dev")));
    }

    @Test
    @DisplayName("POST /api/v1/whitelist/staff - Minister cannot assign other Ministries")
    void testMinisterCannotAssignOtherMinistries() throws Exception {
        WhitelistUserRequest request = WhitelistUserRequest.builder()
                .email("imposter@rng.com")
                .userName("Imposter")
                .provider(AuthProvider.EMAIL)
                .designations(List.of("Ministry of Growth, GFX and External Relations"))
                .roles(List.of("Agent"))
                .build();

        mockMvc.perform(post("/api/v1/whitelist/staff")
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + ministerTechToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("Ministers may only assign their own assigned ministries")));
    }

    @Test
    @DisplayName("PUT /api/v1/whitelist/staff/{id} - Minister cannot edit users from other Ministries")
    void testMinisterCannotEditOtherMinistryUsers() throws Exception {
        UpdateWhitelistedUserRequest request = UpdateWhitelistedUserRequest.builder()
                .userName("Tampered Agent")
                .designations(List.of("Ministry of Tech"))
                .roles(List.of("Junior Dev"))
                .build();

        mockMvc.perform(put("/api/v1/whitelist/staff/" + internalAgent.getId())
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + ministerTechToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("Ministers can only edit users within their own assigned Ministries")));
    }

    @Test
    @DisplayName("PUT /api/v1/whitelist/staff/{id} - Chief High Command can edit regular High Command")
    void testChiefHighCommandCanEditRegularHighCommand() throws Exception {
        UpdateWhitelistedUserRequest request = UpdateWhitelistedUserRequest.builder()
                .userName("Updated Peer HC")
                .designations(List.of("Supreme", "Chancellory"))
                .roles(List.of("High Command", "Chancellor of Rivals"))
                .build();

        mockMvc.perform(put("/api/v1/whitelist/staff/" + regularHighCommand.getId())
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + chiefHighCommandToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.userName", is("Updated Peer HC")));
    }

    @Test
    @DisplayName("PUT /api/v1/whitelist/staff/{id} - Regular High Command cannot edit other High Command")
    void testRegularHighCommandCannotEditOtherHighCommand() throws Exception {
        UpdateWhitelistedUserRequest request = UpdateWhitelistedUserRequest.builder()
                .userName("Tampered Chief")
                .designations(List.of("Supreme"))
                .roles(List.of("High Command"))
                .build();

        mockMvc.perform(put("/api/v1/whitelist/staff/" + chiefHighCommand.getId())
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + regularHighCommandToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("High Command administrators cannot modify other High Command members")));
    }

    @Test
    @DisplayName("DELETE /api/v1/whitelist/staff/{id} - Chief High Command can delete regular High Command")
    void testChiefHighCommandCanDeleteRegularHighCommand() throws Exception {
        mockMvc.perform(delete("/api/v1/whitelist/staff/" + regularHighCommand.getId())
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + chiefHighCommandToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));
    }

    @Test
    @DisplayName("DELETE /api/v1/whitelist/staff/{id} - Regular High Command cannot delete other High Command")
    void testRegularHighCommandCannotDeleteOtherHighCommand() throws Exception {
        mockMvc.perform(delete("/api/v1/whitelist/staff/" + chiefHighCommand.getId())
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + regularHighCommandToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("Chief High Command administrator accounts cannot be deleted")));
    }

    @Test
    @DisplayName("GET /api/v1/whitelist/staff/hierarchy - Returns canonical hierarchy map including Chief High Command")
    void testGetPersonnelHierarchy() throws Exception {
        mockMvc.perform(get("/api/v1/whitelist/staff/hierarchy")
                        .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + chiefHighCommandToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.Supreme", hasItems("Chief High Command", "High Command")))
                .andExpect(jsonPath("$.data['Ministry of Tech']", hasItems("Minister", "Secretary", "Tech Specialist", "Senior Dev", "Junior Dev")));
    }

    @Test
    @DisplayName("Custom ROLE_USER role created in Role Hierarchy with dashboard.whitelist enabled accesses and uses whitelist endpoints")
    void testCustomRoleUserWithWhitelistPermission_fullLifecycle() throws Exception {
        com.rednecksgaming.whitelist.roles.domain.MatrixDesignation secDes =
                matrixDesignationRepository.saveAndFlush(new com.rednecksgaming.whitelist.roles.domain.MatrixDesignation("des_sec_it", "Security Ops IT", 99));
        com.rednecksgaming.whitelist.roles.domain.DesignationRole leadRole =
                designationRoleRepository.saveAndFlush(new com.rednecksgaming.whitelist.roles.domain.DesignationRole("des_sec_it", "Security Ops IT", "Security Lead"));
        com.rednecksgaming.whitelist.roles.domain.DesignationRole watcherRole =
                designationRoleRepository.saveAndFlush(new com.rednecksgaming.whitelist.roles.domain.DesignationRole("des_sec_it", "Security Ops IT", "Security Watcher"));

        RolePermissions leadPerms = new RolePermissions(
                "des_sec_it:Security Lead",
                "des_sec_it",
                "Security Lead",
                4,
                Map.of(
                        "dashboard", Map.of("enabled", true),
                        "dashboard.whitelist", Map.of(
                                "enabled", true,
                                "staff", Map.of("enabled", true, "fullAccess", false),
                                "roles", Map.of("enabled", false),
                                "perms", Map.of("enabled", false)
                        )
                ),
                "TEST"
        );
        RolePermissions watcherPerms = new RolePermissions(
                "des_sec_it:Security Watcher",
                "des_sec_it",
                "Security Watcher",
                2,
                Map.of("dashboard", Map.of("enabled", false)),
                "TEST"
        );
        rolePermissionsRepository.saveAllAndFlush(List.of(leadPerms, watcherPerms));

        try {
            User customOperator = userRepository.save(User.builder()
                    .email("sec.lead.it@rng.com")
                    .fullName("Security Lead IT")
                    .provider(AuthProvider.EMAIL)
                    .role("ROLE_USER")
                    .designations("Security Ops IT")
                    .roles("Security Ops IT: Security Lead")
                    .status("ACTIVE")
                    .build());
            String customToken = tokenService.generateAccessToken(customOperator.getId(), customOperator.getEmail(), "ROLE_USER");

            mockMvc.perform(get("/api/v1/whitelist/staff")
                            .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + customToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success", is(true)));

            mockMvc.perform(get("/api/v1/whitelist/staff/hierarchy/weights")
                            .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + customToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data['Security Ops IT:Security Lead']", is(4)));

            WhitelistUserRequest createReq = WhitelistUserRequest.builder()
                    .email("sec.watcher.it@rng.com")
                    .userName("Security Watcher IT")
                    .provider(AuthProvider.EMAIL)
                    .designations(List.of("Security Ops IT"))
                    .roles(List.of("Security Ops IT:Security Watcher"))
                    .build();

            mockMvc.perform(post("/api/v1/whitelist/staff")
                            .header(SecurityConstants.AUTHORIZATION_HEADER, "Bearer " + customToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(createReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.email", is("sec.watcher.it@rng.com")))
                    .andExpect(jsonPath("$.data.rankWeight", is(2)));
        } finally {
            rolePermissionsRepository.deleteById("des_sec_it:Security Lead");
            rolePermissionsRepository.deleteById("des_sec_it:Security Watcher");
            designationRoleRepository.delete(leadRole);
            designationRoleRepository.delete(watcherRole);
            matrixDesignationRepository.delete(secDes);
            var permsCache = cacheManager.getCache("personnel:role_perms");
            if (permsCache != null) {
                permsCache.evict("des_sec_it:Security Lead");
                permsCache.evict("des_sec_it:Security Watcher");
            }
            var rolesCache = cacheManager.getCache("personnel:hierarchy:designation-roles");
            if (rolesCache != null) {
                rolesCache.clear();
            }
        }
    }
}
