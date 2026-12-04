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
import com.rednecksgaming.whitelist.roles.domain.MatrixRank;
import com.rednecksgaming.whitelist.roles.repository.MatrixCellRepository;
import com.rednecksgaming.whitelist.roles.repository.MatrixDesignationRepository;
import com.rednecksgaming.whitelist.roles.repository.MatrixRankRepository;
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
import static org.mockito.Mockito.times;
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
        assertThat(explorer.ranks()).isEmpty();
    }

    @Test
    @DisplayName("Includes ordered MatrixRank options in explorer response when MatrixRankRepository is provided")
    void shouldIncludeOrderedRanksInExplorer() {
        PermsTextFormatter formatter = new PermsTextFormatter();
        MatrixRankRepository mockRankRepo = org.mockito.Mockito.mock(MatrixRankRepository.class);
        RolePermissionsService serviceWithRanks = new RolePermissionsService(
                rolePermissionsRepository,
                designationRepository,
                serverRepository,
                new RolePermissionsMapper(formatter),
                new PermsSchemaNormalizer(),
                formatter,
                new AdditiveUnionResolver(),
                roleResolutionService,
                new ConcurrentMapCacheManager("personnel:role_perms"),
                eventPublisher,
                org.mockito.Mockito.mock(MatrixCellRepository.class),
                mockRankRepo
        );
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of());
        when(serverRepository.findAll()).thenReturn(List.of());
        when(rolePermissionsRepository.findAll()).thenReturn(List.of());
        when(mockRankRepo.findAllByOrderByWeightDesc()).thenReturn(List.of(
                new MatrixRank(9, "R9"),
                new MatrixRank(6, "R6"),
                new MatrixRank(0, "R0")
        ));

        PermsExplorerResponseDto explorer = serviceWithRanks.getExplorer();

        assertThat(explorer.ranks())
                .extracting(r -> r.weight() + ":" + r.code())
                .containsExactly("9:R9", "6:R6", "0:R0");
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
        verify(serverRepository, times(1)).findAll();
    }

    @Test
    @DisplayName("Sanitizes disabled-ancestor children in updateRolePermissions, getRolePermissions, and getAllRolePermissions")
    void shouldSanitizeOnReadAndWriteEndpoints() {
        Map<String, Object> dirtyPayload = new java.util.LinkedHashMap<>();
        dirtyPayload.put("dashboard", Map.of("enabled", true));
        dirtyPayload.put("dashboard.whitelist", Map.of(
                "enabled", false,
                "staff", Map.of("enabled", true, "fullAccess", true),
                "roles", Map.of("enabled", true),
                "perms", Map.of("enabled", true)
        ));

        RolePermissions dirtyEntity = new RolePermissions(
                "des_tech:Minister", "des_tech", "Minister", 5, dirtyPayload, "SEED"
        );
        dirtyEntity.setVersion(1L);

        Server srv = Server.builder().id("s1").slug("srv-1").name("Server 1").build();
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of());
        when(serverRepository.findAll()).thenReturn(List.of(srv));
        when(rolePermissionsRepository.findById("des_tech:Minister")).thenReturn(Optional.of(dirtyEntity));
        when(rolePermissionsRepository.findAll(org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Direction.ASC, "roleId"
        ))).thenReturn(List.of(dirtyEntity));
        when(rolePermissionsRepository.saveAndFlush(any(RolePermissions.class))).thenAnswer(inv -> inv.getArgument(0));

        RolePermissionsDto singleRead = service.getRolePermissions("des_tech:Minister");
        assertThat(singleRead.permissions().get("dashboard.whitelist")).isInstanceOfSatisfying(Map.class, wl -> {
            assertThat(wl.get("enabled")).isEqualTo(false);
            assertThat(wl.get("staff")).isEqualTo(Map.of("enabled", false, "fullAccess", false));
            assertThat(wl.get("roles")).isEqualTo(Map.of("enabled", false));
            assertThat(wl.get("perms")).isEqualTo(Map.of("enabled", false));
        });

        List<RolePermissionsDto> listRead = service.getAllRolePermissions();
        assertThat(listRead).hasSize(1);
        assertThat(listRead.getFirst().permissions().get("dashboard.whitelist")).isInstanceOfSatisfying(Map.class, wl ->
                assertThat(wl.get("roles")).isEqualTo(Map.of("enabled", false)));

        org.mockito.Mockito.reset(serverRepository);
        when(serverRepository.findAll()).thenReturn(List.of(srv));

        RolePermissionsDto updated = service.updateRolePermissions(
                "des_tech:Minister",
                new UpdateRolePermissionsRequest(dirtyPayload, 1L),
                "chief@rng.gg"
        );
        verify(serverRepository, times(1)).findAll();
        assertThat(updated.permissions().get("dashboard.whitelist")).isInstanceOfSatisfying(Map.class, wl -> {
            assertThat(wl.get("enabled")).isEqualTo(false);
            assertThat(wl.get("staff")).isEqualTo(Map.of("enabled", false, "fullAccess", false));
            assertThat(wl.get("roles")).isEqualTo(Map.of("enabled", false));
            assertThat(wl.get("perms")).isEqualTo(Map.of("enabled", false));
        });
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
                "staff", Map.of("enabled", false, "fullAccess", false),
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
                "staff", Map.of("enabled", false, "fullAccess", false),
                "roles", Map.of("enabled", true),
                "perms", Map.of("enabled", true)
        ));
    }

    @Test
    @DisplayName("CVE-2026-29-11-001: Blocks dormant true children beneath disabled ancestors across multi-role union and writes")
    void shouldBlockDormantChildrenInMultiRoleUnionAndWrite() {
        User multiUser = new User();
        multiUser.setId(88L);
        multiUser.setRole("ROLE_USER");

        RolePermissions roleA = new RolePermissions(
                "des_tech:Role A", "des_tech", "Role A", 4,
                Map.of(
                        "dashboard", Map.of("enabled", true),
                        "dashboard.whitelist", Map.of(
                                "enabled", true,
                                "staff", Map.of("enabled", true, "fullAccess", false),
                                "roles", Map.of("enabled", false),
                                "perms", Map.of("enabled", false)
                        ),
                        "dashboard.servers", Map.of(
                                "enabled", true,
                                "dashboard.servers.[serverId]", Map.of(
                                        "srv-1", Map.of(
                                                "enabled", true,
                                                "settings", Map.of("enabled", false),
                                                "embeds", false
                                        ),
                                        "srv-2", Map.of("enabled", false)
                                )
                        )
                ),
                "SEED"
        );
        RolePermissions roleB = new RolePermissions(
                "des_finances:Role B", "des_finances", "Role B", 3,
                Map.of(
                        "dashboard", Map.of("enabled", true),
                        "dashboard.whitelist", Map.of(
                                "enabled", false,
                                "staff", Map.of("enabled", true, "fullAccess", true),
                                "roles", Map.of("enabled", true),
                                "perms", Map.of("enabled", true)
                        ),
                        "dashboard.servers", Map.of(
                                "enabled", false,
                                "dashboard.servers.[serverId]", Map.of(
                                        "srv-1", Map.of(
                                                "enabled", true,
                                                "settings", Map.of("enabled", true),
                                                "embeds", true
                                        ),
                                        "srv-2", Map.of("enabled", true)
                                )
                        )
                ),
                "SEED"
        );
        RolePermissions roleC = new RolePermissions(
                "des_ops:Role C", "des_ops", "Role C", 2,
                Map.of(
                        "dashboard", Map.of("enabled", false),
                        "dashboard.whitelist", Map.of(
                                "enabled", true,
                                "staff", Map.of("enabled", true, "fullAccess", true),
                                "roles", Map.of("enabled", true),
                                "perms", Map.of("enabled", true)
                        )
                ),
                "SEED"
        );

        when(serverRepository.findAll()).thenReturn(List.of());
        when(roleResolutionService.resolveRoleIds(multiUser))
                .thenReturn(Set.of(roleA.getRoleId(), roleB.getRoleId(), roleC.getRoleId()));
        when(rolePermissionsRepository.findAllByRoleIdIn(Set.of(roleA.getRoleId(), roleB.getRoleId(), roleC.getRoleId())))
                .thenReturn(List.of(roleA, roleB, roleC));
        when(roleResolutionService.resolveMaxRankWeight(multiUser, List.of(roleA, roleB, roleC))).thenReturn(4);

        EffectivePermissionsDto effective = service.computeEffectivePermissions(multiUser, null);
        assertThat(effective.permissions().get("dashboard.whitelist")).isInstanceOfSatisfying(Map.class, whitelist -> {
            assertThat(whitelist.get("enabled")).isEqualTo(true);
            assertThat(whitelist.get("staff")).isEqualTo(Map.of("enabled", true, "fullAccess", false));
            assertThat(whitelist.get("roles")).isEqualTo(Map.of("enabled", false));
            assertThat(whitelist.get("perms")).isEqualTo(Map.of("enabled", false));
        });

        assertThat(effective.permissions().get("dashboard.servers")).isInstanceOfSatisfying(Map.class, servers -> {
            assertThat(servers.get("dashboard.servers.[serverId]")).isInstanceOfSatisfying(Map.class, serverMap -> {
                assertThat(serverMap.get("srv-2")).isEqualTo(Map.of("enabled", false));
                assertThat(serverMap.get("srv-1")).isInstanceOfSatisfying(Map.class, srv1 -> {
                    assertThat(srv1.get("settings")).isEqualTo(Map.of("enabled", false));
                    assertThat(srv1.get("embeds")).isEqualTo(false);
                });
            });
        });

        Map<String, Object> nullSlugPerms = new java.util.LinkedHashMap<>();
        nullSlugPerms.put("dashboard", Map.of("enabled", true));
        Map<String, Object> srv1Null = new java.util.LinkedHashMap<>();
        srv1Null.put("enabled", null);
        srv1Null.put("settings", Map.of("enabled", true));
        srv1Null.put("embeds", true);
        nullSlugPerms.put("dashboard.servers", Map.of(
                "enabled", true,
                "dashboard.servers.[serverId]", Map.of("srv-1", srv1Null)
        ));
        RolePermissions nullSlugRole = new RolePermissions(
                "des_ops:Null Slug", "des_ops", "Null Slug", 8, nullSlugPerms, "SEED"
        );
        nullSlugRole.setVersion(0L);
        Server srv1Entity = Server.builder().id("1").slug("srv-1").name("Server 1").build();
        when(serverRepository.findAll()).thenReturn(List.of(srv1Entity));
        when(roleResolutionService.resolveRoleIds(multiUser)).thenReturn(Set.of("des_ops:Null Slug"));
        when(rolePermissionsRepository.findAllByRoleIdIn(Set.of("des_ops:Null Slug"))).thenReturn(List.of(nullSlugRole));
        when(roleResolutionService.resolveMaxRankWeight(multiUser, List.of(nullSlugRole))).thenReturn(8);

        EffectivePermissionsDto nullSlugEffective = service.computeEffectivePermissions(multiUser, null);
        assertThat(nullSlugEffective.permissions().get("dashboard.servers")).isInstanceOfSatisfying(Map.class, servers ->
                assertThat(servers.get("dashboard.servers.[serverId]")).isInstanceOfSatisfying(Map.class, serverMap ->
                        assertThat(serverMap.get("srv-1")).isInstanceOfSatisfying(Map.class, srv1 -> {
                            assertThat(srv1.get("enabled")).isEqualTo(false);
                            assertThat(srv1.get("settings")).isEqualTo(Map.of("enabled", false));
                            assertThat(srv1.get("embeds")).isEqualTo(Map.of("enabled", false));
                        })));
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
