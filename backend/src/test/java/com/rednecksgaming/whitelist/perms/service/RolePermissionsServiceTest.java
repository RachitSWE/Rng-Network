// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.service;

import com.rednecksgaming.identity.domain.User;
import com.rednecksgaming.whitelist.perms.domain.RolePermissions;
import com.rednecksgaming.whitelist.perms.dto.EffectivePermissionsDto;
import com.rednecksgaming.whitelist.perms.dto.PermsExplorerResponseDto;
import com.rednecksgaming.whitelist.perms.dto.PreviewRoleOptionDto;
import com.rednecksgaming.whitelist.perms.dto.RolePermissionsDto;
import com.rednecksgaming.whitelist.perms.dto.UpdateRolePermissionsRequest;
import com.rednecksgaming.whitelist.perms.event.RolePermissionsUpdatedEvent;
import com.rednecksgaming.whitelist.perms.mapper.RolePermissionsMapper;
import com.rednecksgaming.whitelist.perms.repository.RolePermissionsRepository;
import com.rednecksgaming.whitelist.roles.domain.MatrixDesignation;
import com.rednecksgaming.whitelist.roles.repository.MatrixDesignationRepository;
import com.rednecksgaming.server.domain.Server;
import com.rednecksgaming.server.repository.ServerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RolePermissionsServiceTest {

    @Mock
    private RolePermissionsRepository rolePermissionsRepository;

    @Mock
    private MatrixDesignationRepository designationRepository;

    @Mock
    private ServerRepository serverRepository;

    @Mock
    private UserRoleResolutionService roleResolutionService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private RolePermissionsService service;

    @BeforeEach
    void setUp() {
        PermsTextFormatter formatter = new PermsTextFormatter();
        PermsSchemaNormalizer normalizer = new PermsSchemaNormalizer();
        RolePermissionsMapper mapper = new RolePermissionsMapper(formatter);
        AdditiveUnionResolver unionResolver = new AdditiveUnionResolver();

        service = new RolePermissionsService(
                rolePermissionsRepository,
                designationRepository,
                serverRepository,
                mapper,
                normalizer,
                formatter,
                unionResolver,
                roleResolutionService,
                new ConcurrentMapCacheManager("personnel:role_perms"),
                eventPublisher
        );
    }

    @Test
    @DisplayName("Builds explorer tree with normalized server entries and backend-formatted labels")
    void shouldBuildExplorerWithServersAndLabels() {
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                new MatrixDesignation("des_supreme", "Supreme", 0)
        ));
        Server server = Server.builder().id("111").slug("rednecks-gaming").name("Rednecks Gaming").iconHash("abc").build();
        when(serverRepository.findAll()).thenReturn(List.of(server));
        RolePermissions r9 = new RolePermissions(
                "des_supreme:Chief High Command", "des_supreme", "Chief High Command", 9,
                Map.of("dashboard", Map.of("enabled", true)), "SEED"
        );
        r9.setVersion(0L);
        when(rolePermissionsRepository.findAll()).thenReturn(List.of(r9));

        PermsExplorerResponseDto explorer = service.getExplorer();

        assertThat(explorer.folders()).hasSize(1);
        assertThat(explorer.folders().getFirst().files()).hasSize(1);
        assertThat(explorer.servers()).hasSize(1);
        assertThat(explorer.servers().getFirst().iconUrl()).isEqualTo("https://cdn.discordapp.com/icons/111/abc.png");
        assertThat(explorer.labels()).containsEntry("rednecks-gaming", "Rednecks Gaming");
    }

    @Test
    @DisplayName("Allows unrestricted R9-R0 updates, enforces optimistic locking, and publishes eviction event")
    void shouldUpdateAndEnforceOptimisticLock() {
        RolePermissions r9 = new RolePermissions(
                "des_supreme:Chief High Command", "des_supreme", "Chief High Command", 9,
                Map.of("dashboard", Map.of("enabled", true)), "SEED"
        );
        r9.setVersion(2L);
        when(rolePermissionsRepository.findById("des_supreme:Chief High Command")).thenReturn(Optional.of(r9));
        when(rolePermissionsRepository.saveAndFlush(any(RolePermissions.class))).thenAnswer(inv -> inv.getArgument(0));
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of());
        when(serverRepository.findAll()).thenReturn(List.of());

        assertThatThrownBy(() -> service.updateRolePermissions(
                "des_supreme:Chief High Command",
                new UpdateRolePermissionsRequest(Map.of("dashboard", Map.of("enabled", false)), 1L),
                "operator@rng.gg"
        )).isInstanceOf(OptimisticLockingFailureException.class);

        RolePermissionsDto updated = service.updateRolePermissions(
                "des_supreme:Chief High Command",
                new UpdateRolePermissionsRequest(Map.of("dashboard", Map.of("enabled", true)), 2L),
                "operator@rng.gg"
        );
        assertThat(updated.updatedBy()).isEqualTo("operator@rng.gg");
        verify(eventPublisher).publishEvent(any(RolePermissionsUpdatedEvent.class));
    }

    @Test
    @DisplayName("Resets R9/R8 to all true and R7-R0 to all false")
    void shouldResetRoleToRankDefault() {
        RolePermissions r2 = new RolePermissions(
                "des_tech:Senior Dev", "des_tech", "Senior Dev", 2,
                Map.of("dashboard", Map.of("enabled", true)), "op@rng.gg"
        );
        when(rolePermissionsRepository.findById("des_tech:Senior Dev")).thenReturn(Optional.of(r2));
        when(rolePermissionsRepository.saveAndFlush(any(RolePermissions.class))).thenAnswer(inv -> inv.getArgument(0));
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of());
        when(serverRepository.findAll()).thenReturn(List.of());

        RolePermissionsDto reset = service.resetToDefault("des_tech:Senior Dev", "op@rng.gg");
        assertThat(reset.permissions().get("dashboard")).isEqualTo(Map.of("enabled", false));
        assertThat(reset.permissions()).doesNotContainKey("dashboard.personnel");
        assertThat(reset.permissions().get("dashboard.whitelist")).isEqualTo(Map.of(
                "enabled", false,
                "staff", Map.of("enabled", false, "fullAccess", false),
                "roles", Map.of("enabled", false),
                "perms", Map.of("enabled", false)
        ));
    }

    @Test
    @DisplayName("Self-heals legacy dashboard.personnel and flat fullAccess payloads during normalization")
    void shouldUpgradeLegacyPersonnelPayloadDuringNormalization() {
        PermsSchemaNormalizer normalizer = new PermsSchemaNormalizer();
        Map<String, Object> legacy = new java.util.LinkedHashMap<>();
        legacy.put("dashboard", Map.of("enabled", true));
        legacy.put("dashboard.servers", Map.of(
                "enabled", true,
                "dashboard.servers.[serverId]", Map.of("srv-1", Map.of("enabled", true))
        ));
        legacy.put("dashboard.personnel", Map.of(
                "enabled", true,
                "dashboard.personnel.roles", Map.of("enabled", true),
                "dashboard.personnel.perms", Map.of("enabled", false)
        ));
        legacy.put("dashboard.whitelist", Map.of("enabled", false, "fullAccess", true));

        Map<String, Object> normalized = normalizer.normalize(legacy, List.of("srv-1"), 4);
        assertThat(normalized).doesNotContainKey("dashboard.personnel");
        assertThat(normalized.get("dashboard.whitelist")).isEqualTo(Map.of(
                "enabled", true,
                "staff", Map.of("enabled", false, "fullAccess", true),
                "roles", Map.of("enabled", true),
                "perms", Map.of("enabled", false)
        ));

        Map<String, Object> flatWithoutStaffOrPersonnel = Map.of(
                "dashboard", Map.of("enabled", true),
                "dashboard.whitelist", Map.of("enabled", true)
        );
        Map<String, Object> normalizedFlat = normalizer.normalize(flatWithoutStaffOrPersonnel, List.of(), 4);
        assertThat(normalizedFlat.get("dashboard.whitelist")).isEqualTo(Map.of(
                "enabled", true,
                "staff", Map.of("enabled", true, "fullAccess", false),
                "roles", Map.of("enabled", false),
                "perms", Map.of("enabled", false)
        ));
    }

    @Test
    @DisplayName("Normalizes mixed legacy and post-V10 roles prior to additive union without dropping legacy flags")
    void shouldPreserveLegacyFlagsInMixedAdditiveUnion() {
        User mixedUser = new User();
        mixedUser.setId(77L);
        mixedUser.setRole("ROLE_USER");

        RolePermissions legacyRole = new RolePermissions(
                "des_tech:Legacy Lead", "des_tech", "Legacy Lead", 4,
                Map.of(
                        "dashboard", Map.of("enabled", true),
                        "dashboard.personnel", Map.of(
                                "enabled", true,
                                "dashboard.personnel.roles", Map.of("enabled", true),
                                "dashboard.personnel.perms", Map.of("enabled", false)
                        ),
                        "dashboard.whitelist", Map.of("enabled", false, "fullAccess", true)
                ),
                "SEED"
        );
        RolePermissions nestedRole = new RolePermissions(
                "des_finances:Nested Ops", "des_finances", "Nested Ops", 4,
                Map.of(
                        "dashboard", Map.of("enabled", true),
                        "dashboard.whitelist", Map.of(
                                "enabled", true,
                                "staff", Map.of("enabled", false, "fullAccess", false),
                                "roles", Map.of("enabled", false),
                                "perms", Map.of("enabled", true)
                        )
                ),
                "SEED"
        );

        when(serverRepository.findAll()).thenReturn(List.of());
        when(roleResolutionService.resolveRoleIds(mixedUser)).thenReturn(Set.of(legacyRole.getRoleId(), nestedRole.getRoleId()));
        when(rolePermissionsRepository.findAllByRoleIdIn(Set.of(legacyRole.getRoleId(), nestedRole.getRoleId())))
                .thenReturn(List.of(legacyRole, nestedRole));
        when(roleResolutionService.resolveMaxRankWeight(mixedUser, List.of(legacyRole, nestedRole))).thenReturn(4);

        EffectivePermissionsDto effective = service.computeEffectivePermissions(mixedUser, null);
        assertThat(effective.permissions()).doesNotContainKey("dashboard.personnel");
        assertThat(effective.permissions().get("dashboard.whitelist")).isEqualTo(Map.of(
                "enabled", true,
                "staff", Map.of("enabled", false, "fullAccess", true),
                "roles", Map.of("enabled", true),
                "perms", Map.of("enabled", true)
        ));
    }

    @Test
    @DisplayName("Enforces R9/R8 preview authorization and computes additive union in non-preview mode")
    void shouldEvaluateUnionAndPreviewMode() {
        User r8User = new User();
        r8User.setId(10L);
        r8User.setRole("ROLE_HIGH_COMMAND");

        RolePermissions r8 = new RolePermissions(
                "des_supreme:High Command", "des_supreme", "High Command", 8,
                Map.of("dashboard", Map.of("enabled", true)), "SEED"
        );
        RolePermissions r1 = new RolePermissions(
                "des_tech:Junior Dev", "des_tech", "Junior Dev", 1,
                Map.of("dashboard", Map.of("enabled", false)), "SEED"
        );

        when(serverRepository.findAll()).thenReturn(List.of());
        when(roleResolutionService.resolveRoleIds(r8User)).thenReturn(Set.of("des_supreme:High Command"));
        when(rolePermissionsRepository.findAllByRoleIdIn(Set.of("des_supreme:High Command"))).thenReturn(List.of(r8));
        when(roleResolutionService.resolveMaxRankWeight(r8User, List.of(r8))).thenReturn(8);
        when(rolePermissionsRepository.findById("des_tech:Junior Dev")).thenReturn(Optional.of(r1));
        when(rolePermissionsRepository.findById("missing:Role")).thenReturn(Optional.empty());

        EffectivePermissionsDto preview = service.computeEffectivePermissions(r8User, "des_tech:Junior Dev");
        assertThat(preview.isPreviewMode()).isTrue();
        assertThat(preview.previewRoleId()).isEqualTo("des_tech:Junior Dev");
        assertThat(preview.callerMaxRankWeight()).isEqualTo(8);

        assertThatThrownBy(() -> service.computeEffectivePermissions(r8User, "missing:Role"))
                .isInstanceOf(NoSuchElementException.class);

        User r4User = new User();
        r4User.setId(20L);
        r4User.setRole("ROLE_USER");
        when(roleResolutionService.resolveRoleIds(r4User)).thenReturn(Set.of());
        when(roleResolutionService.resolveMaxRankWeight(r4User, List.of())).thenReturn(4);

        assertThatThrownBy(() -> service.computeEffectivePermissions(r4User, "des_tech:Junior Dev"))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.getPreviewRoleOptions(r4User))
                .isInstanceOf(AccessDeniedException.class);

        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of());
        when(rolePermissionsRepository.findAll()).thenReturn(List.of(r8, r1));
        List<PreviewRoleOptionDto> options = service.getPreviewRoleOptions(r8User);
        assertThat(options).hasSize(2);
        assertThat(options.getFirst().roleId()).isEqualTo("des_supreme:High Command");
    }

    @Test
    @DisplayName("Resolves user rank weight, hierarchy rank weights map, and role token weights dynamically")
    void shouldResolveDynamicUserAndHierarchyWeights() {
        User customUser = new User();
        customUser.setId(99L);
        customUser.setRole("ROLE_USER");
        customUser.setDesignations("Security Ops");
        customUser.setRoles("Security Ops:Custom Lead");

        RolePermissions customRp = new RolePermissions(
                "des_security:Custom Lead", "des_security", "Custom Lead", 7, Map.of(), "ADMIN"
        );
        RolePermissions internRp = new RolePermissions(
                "des_security:Custom Intern", "des_security", "Custom Intern", 0, Map.of(), "ADMIN"
        );

        when(roleResolutionService.resolveRoleIds(customUser)).thenReturn(Set.of("des_security:Custom Lead"));
        when(rolePermissionsRepository.findAllByRoleIdIn(Set.of("des_security:Custom Lead"))).thenReturn(List.of(customRp));
        when(roleResolutionService.resolveMaxRankWeight(customUser, List.of(customRp))).thenReturn(7);

        assertThat(service.resolveUserRankWeight(customUser)).isEqualTo(7);

        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                new MatrixDesignation("des_security", "Security Ops", 1)
        ));
        when(rolePermissionsRepository.findAll()).thenReturn(List.of(customRp, internRp));

        Map<String, Integer> weights = service.getHierarchyRankWeights();
        assertThat(weights)
                .containsEntry("Security Ops:Custom Lead", 7)
                .containsEntry("Security Ops:Custom Intern", 0);

        assertThat(service.resolveRoleTokensMaxRankWeight(List.of("Security Ops:Custom Lead"))).isEqualTo(7);
        assertThat(service.resolveRoleTokensMaxRankWeight(List.of("Security Ops:Custom Intern"))).isEqualTo(0);
    }

    @Test
    @DisplayName("Prefers MatrixCell rank weights even when RolePermissions rows are missing")
    void shouldResolveWeightsFromMatrixCellsWhenRolePermissionsMissing() {
        com.rednecksgaming.whitelist.roles.repository.MatrixCellRepository matrixCellRepository =
                org.mockito.Mockito.mock(com.rednecksgaming.whitelist.roles.repository.MatrixCellRepository.class);
        RolePermissionsService matrixAwareService = new RolePermissionsService(
                rolePermissionsRepository,
                designationRepository,
                serverRepository,
                new RolePermissionsMapper(new PermsTextFormatter()),
                new PermsSchemaNormalizer(),
                new PermsTextFormatter(),
                new AdditiveUnionResolver(),
                roleResolutionService,
                new org.springframework.cache.concurrent.ConcurrentMapCacheManager("personnel:role_perms"),
                eventPublisher,
                matrixCellRepository
        );

        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                new MatrixDesignation("des_security", "Security Ops", 1)
        ));
        when(matrixCellRepository.findAll()).thenReturn(List.of(
                new com.rednecksgaming.whitelist.roles.domain.MatrixCell(7, "des_security", "Ops Commander"),
                new com.rednecksgaming.whitelist.roles.domain.MatrixCell(6, "des_security", "Ops Executive")
        ));
        when(rolePermissionsRepository.findAll()).thenReturn(List.of());

        assertThat(matrixAwareService.getHierarchyRankWeights())
                .containsEntry("Security Ops:Ops Commander", 7)
                .containsEntry("Security Ops:Ops Executive", 6);
        assertThat(matrixAwareService.resolveRoleTokensMaxRankWeight(List.of("Security Ops:Ops Commander")))
                .isEqualTo(7);
    }
}
