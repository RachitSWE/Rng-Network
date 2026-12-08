// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.whitelist.perms.service;

import com.rednecksgaming.server.domain.Server;
import com.rednecksgaming.server.repository.ServerRepository;
import com.rednecksgaming.whitelist.perms.domain.PermissionTemplate;
import com.rednecksgaming.whitelist.perms.domain.RolePermissions;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateRequest;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateResultDto;
import com.rednecksgaming.whitelist.perms.dto.ApplyTemplateTargetRoleDto;
import com.rednecksgaming.whitelist.perms.dto.CreatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.dto.PermissionTemplateDto;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateMetadataRequest;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.event.RolePermissionsUpdatedEvent;
import com.rednecksgaming.whitelist.perms.exception.DuplicatePermissionTemplateException;
import com.rednecksgaming.whitelist.perms.mapper.PermissionTemplateMapper;
import com.rednecksgaming.whitelist.perms.repository.PermissionTemplateRepository;
import com.rednecksgaming.whitelist.perms.repository.RolePermissionsRepository;
import com.rednecksgaming.whitelist.roles.domain.MatrixDesignation;
import com.rednecksgaming.whitelist.roles.domain.MatrixRank;
import com.rednecksgaming.whitelist.roles.repository.MatrixDesignationRepository;
import com.rednecksgaming.whitelist.roles.repository.MatrixRankRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionTemplateServiceTest {

    @Mock
    private PermissionTemplateRepository templateRepository;
    @Mock
    private RolePermissionsRepository rolePermissionsRepository;
    @Mock
    private MatrixDesignationRepository designationRepository;
    @Mock
    private ServerRepository serverRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PermsSchemaNormalizer schemaNormalizer;
    private PermissionTemplateService service;

    @BeforeEach
    void setUp() {
        schemaNormalizer = new PermsSchemaNormalizer();
        PermissionTemplateMapper mapper = new PermissionTemplateMapper(new PermsTextFormatter());
        service = new PermissionTemplateService(
                templateRepository,
                rolePermissionsRepository,
                designationRepository,
                serverRepository,
                schemaNormalizer,
                mapper,
                eventPublisher
        );
    }

    @Test
    @DisplayName("Should resolve Minister targets (R5) while excluding des_supreme and des_chancellory")
    void shouldExcludeSupremeAndChancelloryForMinisterTemplate() {
        PermissionTemplate ministerTemplate = new PermissionTemplate(
                "tpl_minister", "Minister Profile", "minister_profile.json", "R5",
                5, 5, "des_supreme,des_chancellory", 2, Map.of(), "SYSTEM_SEED"
        );
        when(templateRepository.findById("tpl_minister")).thenReturn(Optional.of(ministerTemplate));
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                designation("des_supreme", "Supreme", 1),
                designation("des_chancellory", "Chancellory", 2),
                designation("des_tech", "Ministry of Tech", 3),
                designation("des_finances", "Ministry of Finances", 4)
        ));
        when(rolePermissionsRepository.findByRankWeightBetweenOrderByRankWeightDescRoleIdAsc(5, 5))
                .thenReturn(List.of(
                        role("des_chancellory:Chancellor of Roughnuts", "des_chancellory", "Chancellor of Roughnuts", 5),
                        role("des_tech:Minister", "des_tech", "Minister", 5),
                        role("des_finances:Minister", "des_finances", "Minister", 5)
                ));

        List<ApplyTemplateTargetRoleDto> targets = service.getApplyTargets("tpl_minister");

        assertThat(targets)
                .extracting(ApplyTemplateTargetRoleDto::roleId)
                .containsExactly("des_tech:Minister", "des_finances:Minister");
    }

    @Test
    @DisplayName("Should include all designations for Staff (R0-R3) and Executive Director (R6)")
    void shouldIncludeAllDesignationsForStaffAndExecutiveDirectorTemplates() {
        PermissionTemplate staffTemplate = new PermissionTemplate(
                "tpl_staff", "Staff Profile", "staff_profile.json", "R0-R3",
                0, 3, "", 4, Map.of(), "SYSTEM_SEED"
        );
        PermissionTemplate execDirTemplate = new PermissionTemplate(
                "tpl_executive_director", "Executive Director Profile", "executive_director_profile.json", "R6",
                6, 6, "", 1, Map.of(), "SYSTEM_SEED"
        );
        when(templateRepository.findById("tpl_staff")).thenReturn(Optional.of(staffTemplate));
        when(templateRepository.findById("tpl_executive_director")).thenReturn(Optional.of(execDirTemplate));
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                designation("des_supreme", "Supreme", 1),
                designation("des_tech", "Ministry of Tech", 2)
        ));
        when(rolePermissionsRepository.findByRankWeightBetweenOrderByRankWeightDescRoleIdAsc(0, 3))
                .thenReturn(List.of(
                        role("des_tech:Senior Dev", "des_tech", "Senior Dev", 2),
                        role("des_tech:Junior Dev", "des_tech", "Junior Dev", 1)
                ));
        when(rolePermissionsRepository.findByRankWeightBetweenOrderByRankWeightDescRoleIdAsc(6, 6))
                .thenReturn(List.of(
                        role("des_supreme:Executive Director", "des_supreme", "Executive Director", 6),
                        role("des_tech:Executive Director", "des_tech", "Executive Director", 6)
                ));

        assertThat(service.getApplyTargets("tpl_staff"))
                .extracting(ApplyTemplateTargetRoleDto::roleId)
                .containsExactly("des_tech:Senior Dev", "des_tech:Junior Dev");
        assertThat(service.getApplyTargets("tpl_executive_director"))
                .extracting(ApplyTemplateTargetRoleDto::roleId)
                .containsExactly("des_supreme:Executive Director", "des_tech:Executive Director");
    }

    @Test
    @DisplayName("Should reject ineligible or Chancellory role IDs during bulk apply")
    void shouldRejectIneligibleRoleIdsOnApply() {
        PermissionTemplate ministerTemplate = new PermissionTemplate(
                "tpl_minister", "Minister Profile", "minister_profile.json", "R5",
                5, 5, "des_supreme,des_chancellory", 2, Map.of(), "SYSTEM_SEED"
        );
        when(templateRepository.findById("tpl_minister")).thenReturn(Optional.of(ministerTemplate));
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                designation("des_chancellory", "Chancellory", 2),
                designation("des_tech", "Ministry of Tech", 3)
        ));
        when(rolePermissionsRepository.findByRankWeightBetweenOrderByRankWeightDescRoleIdAsc(5, 5))
                .thenReturn(List.of(
                        role("des_chancellory:Chancellor of Roughnuts", "des_chancellory", "Chancellor of Roughnuts", 5),
                        role("des_tech:Minister", "des_tech", "Minister", 5)
                ));

        ApplyTemplateRequest invalidReq = new ApplyTemplateRequest(
                List.of("des_tech:Minister", "des_chancellory:Chancellor of Roughnuts")
        );

        assertThatThrownBy(() -> service.applyTemplate("tpl_minister", invalidReq, "chief@rng.gg"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not eligible");
    }

    @Test
    @DisplayName("Should sanitize disabled ancestors and overwrite confirmed roles transactionally")
    void shouldNormalizeSanitizeAndOverwriteConfirmedRoles() {
        Map<String, Object> templateTree = new LinkedHashMap<>();
        templateTree.put("dashboard", Map.of("enabled", true));
        templateTree.put("dashboard.embeds", Map.of("enabled", true));
        templateTree.put("dashboard.whitelist", Map.of(
                "enabled", false,
                "staff", Map.of("enabled", true, "fullAccess", true),
                "roles", Map.of("enabled", true),
                "perms", Map.of("enabled", false)
        ));

        PermissionTemplate ministerTemplate = new PermissionTemplate(
                "tpl_minister", "Minister Profile", "minister_profile.json", "R5",
                5, 5, "des_supreme,des_chancellory", 2, templateTree, "chief@rng.gg"
        );
        RolePermissions techMinister = role("des_tech:Minister", "des_tech", "Minister", 5);
        RolePermissions finMinister = role("des_finances:Minister", "des_finances", "Minister", 5);

        when(templateRepository.findById("tpl_minister")).thenReturn(Optional.of(ministerTemplate));
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                designation("des_tech", "Ministry of Tech", 3),
                designation("des_finances", "Ministry of Finances", 4)
        ));
        when(rolePermissionsRepository.findByRankWeightBetweenOrderByRankWeightDescRoleIdAsc(5, 5))
                .thenReturn(List.of(techMinister, finMinister));
        when(serverRepository.findAll()).thenReturn(List.of(server("1", "rednecks-gaming", "Rednecks Gaming")));
        when(rolePermissionsRepository.saveAllAndFlush(anyList())).thenAnswer(inv -> inv.getArgument(0));

        ApplyTemplateResultDto result = service.applyTemplate(
                "tpl_minister",
                new ApplyTemplateRequest(List.of("des_tech:Minister", "des_finances:Minister", "des_tech:Minister")),
                "chief@rng.gg"
        );

        assertThat(result.updatedCount()).isEqualTo(2);
        assertThat(result.updatedRoleIds()).containsExactly("des_tech:Minister", "des_finances:Minister");

        assertThat(techMinister.getPermissions().get("dashboard.whitelist")).isInstanceOf(Map.class);
        Map<?, ?> appliedWl = (Map<?, ?>) techMinister.getPermissions().get("dashboard.whitelist");
        assertThat(appliedWl.get("enabled")).isEqualTo(false);
        assertThat(appliedWl.get("staff")).isInstanceOf(Map.class);
        Map<?, ?> appliedStaff = (Map<?, ?>) appliedWl.get("staff");
        assertThat(appliedStaff.get("enabled")).isEqualTo(false);
        assertThat(appliedStaff.get("fullAccess")).isEqualTo(false);
        assertThat(appliedWl.get("roles")).isInstanceOf(Map.class);
        Map<?, ?> appliedRoles = (Map<?, ?>) appliedWl.get("roles");
        assertThat(appliedRoles.get("enabled")).isEqualTo(false);
        assertThat(techMinister.getUpdatedBy()).isEqualTo("chief@rng.gg");

        ArgumentCaptor<RolePermissionsUpdatedEvent> eventCaptor =
                ArgumentCaptor.forClass(RolePermissionsUpdatedEvent.class);
        verify(eventPublisher, times(2)).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getAllValues())
                .extracting(RolePermissionsUpdatedEvent::roleId)
                .containsExactly("des_tech:Minister", "des_finances:Minister");
    }

    @Test
    @DisplayName("Should enforce optimistic locking and ancestor sanitization when updating a template")
    void shouldEnforceVersionAndSanitizeOnUpdateTemplate() {
        PermissionTemplate template = new PermissionTemplate(
                "tpl_staff", "Staff Profile", "staff_profile.json", "R0-R3",
                0, 3, "", 4, Map.of(), "SYSTEM_SEED"
        );
        template.setVersion(2L);
        when(templateRepository.findById("tpl_staff")).thenReturn(Optional.of(template));

        assertThatThrownBy(() -> service.updateTemplate(
                "tpl_staff",
                new UpdatePermissionTemplateRequest(Map.of("dashboard", Map.of("enabled", true)), 1L),
                "chief@rng.gg"
        )).isInstanceOf(OptimisticLockingFailureException.class);

        when(serverRepository.findAll()).thenReturn(List.of());
        when(templateRepository.saveAndFlush(any(PermissionTemplate.class))).thenAnswer(inv -> inv.getArgument(0));

        PermissionTemplateDto updated = service.updateTemplate(
                "tpl_staff",
                new UpdatePermissionTemplateRequest(
                        Map.of(
                                "dashboard", Map.of("enabled", false),
                                "dashboard.embeds", Map.of("enabled", true)
                        ),
                        2L
                ),
                "chief@rng.gg"
        );

        assertThat(updated.templateId()).isEqualTo("tpl_staff");
        assertThat(updated.permissions().get("dashboard.embeds"))
                .isEqualTo(Map.of("enabled", false));
    }

    @Test
    @DisplayName("Should throw NoSuchElementException for unknown template ID")
    void shouldThrowWhenTemplateNotFound() {
        when(templateRepository.findById("tpl_missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getTemplate("tpl_missing"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("tpl_missing");
    }

    @Test
    @DisplayName("Should create template with all-off permissions, verified DB readback, and derived metadata")
    void shouldCreateTemplateWithAllOffPermissionsAndVerifyPersistence() {
        MatrixRankRepository rankRepository = org.mockito.Mockito.mock(MatrixRankRepository.class);
        PermissionTemplateService serviceWithRanks = new PermissionTemplateService(
                templateRepository,
                rolePermissionsRepository,
                designationRepository,
                serverRepository,
                schemaNormalizer,
                new PermissionTemplateMapper(new PermsTextFormatter()),
                eventPublisher,
                rankRepository
        );

        when(rankRepository.findById(2)).thenReturn(Optional.of(new MatrixRank(2, "R2")));
        when(rankRepository.findById(4)).thenReturn(Optional.of(new MatrixRank(4, "R4")));
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                designation("des_supreme", "Supreme", 1),
                designation("des_tech", "Ministry of Tech", 2)
        ));
        when(templateRepository.existsByTemplateIdIgnoreCase("tpl_events_lead")).thenReturn(false);
        when(templateRepository.existsByNameIgnoreCase("Events Lead")).thenReturn(false);
        when(templateRepository.existsByFileNameIgnoreCase("Events Lead.json")).thenReturn(false);
        when(templateRepository.findMaxDisplayOrder()).thenReturn(4);
        when(serverRepository.findAll()).thenReturn(List.of(server("111", "rng-main", "RNG Main")));
        when(templateRepository.saveAndFlush(any(PermissionTemplate.class))).thenAnswer(inv -> {
            PermissionTemplate entity = inv.getArgument(0);
            entity.setVersion(0L);
            return entity;
        });
        when(templateRepository.findById("tpl_events_lead")).thenAnswer(inv -> {
            ArgumentCaptor<PermissionTemplate> captor = ArgumentCaptor.forClass(PermissionTemplate.class);
            verify(templateRepository).saveAndFlush(captor.capture());
            return Optional.of(captor.getValue());
        });

        CreatePermissionTemplateRequest request = new CreatePermissionTemplateRequest(
                "  TPL_Events_Lead ",
                "  Events Lead  ",
                "  Events Lead.json  ",
                2,
                4,
                List.of("des_supreme", " des_supreme ")
        );

        PermissionTemplateDto created = serviceWithRanks.createTemplate(request, "chief@rng.gg");

        assertThat(created.templateId()).isEqualTo("tpl_events_lead");
        assertThat(created.name()).isEqualTo("Events Lead");
        assertThat(created.fileName()).isEqualTo("Events Lead.json");
        assertThat(created.rankCode()).isEqualTo("R2-R4");
        assertThat(created.minRankWeight()).isEqualTo(2);
        assertThat(created.maxRankWeight()).isEqualTo(4);
        assertThat(created.excludedDesignations()).containsExactly("des_supreme");
        assertThat(created.version()).isZero();
        assertThat(created.permissions().get("dashboard")).isEqualTo(Map.of("enabled", false));
        Map<?, ?> serversSection = (Map<?, ?>) created.permissions().get("dashboard.servers");
        assertThat(serversSection.get("enabled")).isEqualTo(false);
        Map<?, ?> serversMap = (Map<?, ?>) serversSection.get("dashboard.servers.[serverId]");
        assertThat(serversMap).isNotNull();
        assertThat(serversMap.containsKey("rng-main")).isTrue();
        assertThat(((Map<?, ?>) serversMap.get("rng-main")).get("enabled")).isEqualTo(false);
    }

    @Test
    @DisplayName("Should reject invalid rank bounds, unknown ranks/designations, blank stems, and duplicate keys")
    void shouldRejectInvalidCreateTemplateInputs() {
        MatrixRankRepository rankRepository = org.mockito.Mockito.mock(MatrixRankRepository.class);
        PermissionTemplateService serviceWithRanks = new PermissionTemplateService(
                templateRepository,
                rolePermissionsRepository,
                designationRepository,
                serverRepository,
                schemaNormalizer,
                new PermissionTemplateMapper(new PermsTextFormatter()),
                eventPublisher,
                rankRepository
        );

        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("__templates__", "Reserved", "a.json", 1, 1, List.of()),
                "chief@rng.gg"
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("reserved");

        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("tpl_bad_stem", "Bad Stem", "   .json", 1, 1, List.of()),
                "chief@rng.gg"
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("before .json");

        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("tpl_bad_range", "Bad Range", "bad_range.json", 5, 2, List.of()),
                "chief@rng.gg"
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cannot exceed");

        when(rankRepository.findById(99)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("tpl_no_rank", "Missing Rank", "missing_rank.json", 99, 99, List.of()),
                "chief@rng.gg"
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Unknown minimum rank");

        when(rankRepository.findById(3)).thenReturn(Optional.of(new MatrixRank(3, "R3")));
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                designation("des_tech", "Ministry of Tech", 1)
        ));
        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("tpl_bad_des", "Bad Des", "bad_des.json", 3, 3, List.of("des_unknown")),
                "chief@rng.gg"
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Unknown designation");

        when(templateRepository.existsByTemplateIdIgnoreCase("tpl_dup")).thenReturn(true);
        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("tpl_dup", "Dup Name", "dup.json", 3, 3, List.of()),
                "chief@rng.gg"
        )).isInstanceOf(DuplicatePermissionTemplateException.class).hasMessageContaining("Template ID");

        when(templateRepository.existsByTemplateIdIgnoreCase("tpl_dup_name")).thenReturn(false);
        when(templateRepository.existsByNameIgnoreCase("Dup Name")).thenReturn(true);
        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("tpl_dup_name", "Dup Name", "dup_name.json", 3, 3, List.of()),
                "chief@rng.gg"
        )).isInstanceOf(DuplicatePermissionTemplateException.class).hasMessageContaining("name");

        when(templateRepository.existsByTemplateIdIgnoreCase("tpl_dup_file")).thenReturn(false);
        when(templateRepository.existsByNameIgnoreCase("Unique Name")).thenReturn(false);
        when(templateRepository.existsByFileNameIgnoreCase("dup.json")).thenReturn(true);
        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("tpl_dup_file", "Unique Name", "dup.json", 3, 3, List.of()),
                "chief@rng.gg"
        )).isInstanceOf(DuplicatePermissionTemplateException.class).hasMessageContaining("file name");

        when(rankRepository.findById(4)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("tpl_missing_max", "Missing Max", "missing_max.json", 3, 4, List.of()),
                "chief@rng.gg"
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Unknown maximum rank");

        when(templateRepository.existsByTemplateIdIgnoreCase("tpl_bad_readback")).thenReturn(false);
        when(templateRepository.existsByNameIgnoreCase("Readback Fail")).thenReturn(false);
        when(templateRepository.existsByFileNameIgnoreCase("readback_fail.json")).thenReturn(false);
        when(serverRepository.findAll()).thenReturn(List.of());
        when(templateRepository.findMaxDisplayOrder()).thenReturn(1);
        when(templateRepository.saveAndFlush(any(PermissionTemplate.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(templateRepository.findById("tpl_bad_readback")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> serviceWithRanks.createTemplate(
                new CreatePermissionTemplateRequest("tpl_bad_readback", "Readback Fail", "readback_fail.json", 3, 3, List.of()),
                "chief@rng.gg"
        )).isInstanceOf(IllegalStateException.class).hasMessageContaining("could not be verified");
    }

    @Test
    @DisplayName("Should update template metadata with optimistic lock, self-excluding uniqueness, and preserved toggles")
    void shouldUpdateTemplateMetadataAndEnforceOptimisticLock() {
        MatrixRankRepository rankRepository = org.mockito.Mockito.mock(MatrixRankRepository.class);
        PermissionTemplateService serviceWithRanks = new PermissionTemplateService(
                templateRepository,
                rolePermissionsRepository,
                designationRepository,
                serverRepository,
                schemaNormalizer,
                new PermissionTemplateMapper(new PermsTextFormatter()),
                eventPublisher,
                rankRepository
        );

        Map<String, Object> existingPerms = new LinkedHashMap<>();
        existingPerms.put("dashboard", Map.of("enabled", true));
        existingPerms.put("dashboard.embeds", Map.of("enabled", true));
        PermissionTemplate existing = new PermissionTemplate(
                "tpl_events", "Events Lead", "EventsLead.json", "R2-R3",
                2, 3, "des_supreme", 4, existingPerms, "old@rng.gg"
        );
        existing.setVersion(1L);
        when(templateRepository.findById("tpl_events")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> serviceWithRanks.updateTemplateMetadata(
                "tpl_events",
                new UpdatePermissionTemplateMetadataRequest("Renamed", "Renamed.json", 2, 3, List.of(), 0L),
                "chief@rng.gg"
        )).isInstanceOf(OptimisticLockingFailureException.class);

        when(rankRepository.findById(1)).thenReturn(Optional.of(new MatrixRank(1, "R1")));
        when(rankRepository.findById(5)).thenReturn(Optional.of(new MatrixRank(5, "R5")));
        when(designationRepository.findAllByOrderByPositionAsc()).thenReturn(List.of(
                designation("des_supreme", "Supreme", 1),
                designation("des_chancellory", "Chancellory", 2)
        ));
        when(templateRepository.existsByNameIgnoreCaseAndTemplateIdNotIgnoreCase("Clash Name", "tpl_events"))
                .thenReturn(true);

        assertThatThrownBy(() -> serviceWithRanks.updateTemplateMetadata(
                "tpl_events",
                new UpdatePermissionTemplateMetadataRequest("Clash Name", "EventsLead.json", 1, 5, List.of(), 1L),
                "chief@rng.gg"
        )).isInstanceOf(DuplicatePermissionTemplateException.class).hasMessageContaining("name");

        when(templateRepository.existsByNameIgnoreCaseAndTemplateIdNotIgnoreCase("Events Command", "tpl_events"))
                .thenReturn(false);
        when(templateRepository.existsByFileNameIgnoreCaseAndTemplateIdNotIgnoreCase("clash.json", "tpl_events"))
                .thenReturn(true);

        assertThatThrownBy(() -> serviceWithRanks.updateTemplateMetadata(
                "tpl_events",
                new UpdatePermissionTemplateMetadataRequest("Events Command", "clash.json", 1, 5, List.of(), 1L),
                "chief@rng.gg"
        )).isInstanceOf(DuplicatePermissionTemplateException.class).hasMessageContaining("file name");

        when(templateRepository.existsByFileNameIgnoreCaseAndTemplateIdNotIgnoreCase("EventsCommand.json", "tpl_events"))
                .thenReturn(false);
        when(serverRepository.findAll()).thenReturn(List.of(server("111", "rng-main", "RNG Main")));
        when(templateRepository.saveAndFlush(any(PermissionTemplate.class))).thenAnswer(inv -> {
            PermissionTemplate saved = inv.getArgument(0);
            saved.setVersion(2L);
            return saved;
        });

        PermissionTemplateDto updated = serviceWithRanks.updateTemplateMetadata(
                "  tpl_events ",
                new UpdatePermissionTemplateMetadataRequest(
                        "  Events Command  ",
                        "  EventsCommand.json ",
                        1,
                        5,
                        List.of("des_chancellory"),
                        1L
                ),
                "chief@rng.gg"
        );

        assertThat(updated.templateId()).isEqualTo("tpl_events");
        assertThat(updated.name()).isEqualTo("Events Command");
        assertThat(updated.fileName()).isEqualTo("EventsCommand.json");
        assertThat(updated.rankCode()).isEqualTo("R1-R5");
        assertThat(updated.minRankWeight()).isEqualTo(1);
        assertThat(updated.maxRankWeight()).isEqualTo(5);
        assertThat(updated.excludedDesignations()).containsExactly("des_chancellory");
        assertThat(updated.version()).isEqualTo(2L);
        assertThat(updated.permissions().get("dashboard.embeds")).isEqualTo(Map.of("enabled", true));
    }

    @Test
    @DisplayName("Should enforce optimistic locking and deletion readback on deleteTemplate")
    void shouldDeleteTemplateWithOptimisticLockAndVerification() {
        assertThatThrownBy(() -> service.deleteTemplate("tpl_staff", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Version");

        when(templateRepository.findById("tpl_missing")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.deleteTemplate("tpl_missing", 0L))
                .isInstanceOf(NoSuchElementException.class);

        PermissionTemplate existing = new PermissionTemplate(
                "tpl_custom", "Custom", "Custom.json", "R2", 2, 2, "", 5, Map.of(), "chief@rng.gg"
        );
        existing.setVersion(3L);
        when(templateRepository.findById("tpl_custom")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.deleteTemplate("tpl_custom", 2L))
                .isInstanceOf(OptimisticLockingFailureException.class);
        verify(templateRepository, org.mockito.Mockito.never()).delete(any(PermissionTemplate.class));

        when(templateRepository.findById("tpl_custom"))
                .thenReturn(Optional.of(existing))
                .thenReturn(Optional.empty());
        when(templateRepository.existsByTemplateIdIgnoreCase("tpl_custom")).thenReturn(false);

        service.deleteTemplate("tpl_custom", 3L);
        verify(templateRepository).delete(existing);
        verify(templateRepository).flush();

        when(templateRepository.findById("tpl_custom"))
                .thenReturn(Optional.of(existing))
                .thenReturn(Optional.empty());
        when(templateRepository.existsByTemplateIdIgnoreCase("tpl_custom")).thenReturn(true);
        assertThatThrownBy(() -> service.deleteTemplate("tpl_custom", 3L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("still present");

        when(templateRepository.findById("tpl_custom")).thenReturn(Optional.of(existing));
        assertThatThrownBy(() -> service.deleteTemplate("tpl_custom", 3L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("still present");
    }

    private MatrixDesignation designation(String id, String name, int pos) {
        MatrixDesignation md = new MatrixDesignation();
        md.setId(id);
        md.setName(name);
        md.setPosition(pos);
        return md;
    }

    private RolePermissions role(String roleId, String desId, String roleName, int weight) {
        return new RolePermissions(roleId, desId, roleName, weight, new LinkedHashMap<>(), "SYSTEM_SEED");
    }

    private Server server(String id, String slug, String name) {
        Server s = new Server();
        s.setId(id);
        s.setSlug(slug);
        s.setName(name);
        return s;
    }
}
