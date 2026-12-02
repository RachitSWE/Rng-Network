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
import com.rednecksgaming.whitelist.perms.dto.PermissionTemplateDto;
import com.rednecksgaming.whitelist.perms.dto.UpdatePermissionTemplateRequest;
import com.rednecksgaming.whitelist.perms.event.RolePermissionsUpdatedEvent;
import com.rednecksgaming.whitelist.perms.mapper.PermissionTemplateMapper;
import com.rednecksgaming.whitelist.perms.repository.PermissionTemplateRepository;
import com.rednecksgaming.whitelist.perms.repository.RolePermissionsRepository;
import com.rednecksgaming.whitelist.roles.domain.MatrixDesignation;
import com.rednecksgaming.whitelist.roles.repository.MatrixDesignationRepository;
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
